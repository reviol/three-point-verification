package example.operations.processing;

import java.math.BigDecimal;

import example.operations.messaging.OperationChannels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consumes requested operations, posts them to the account and announces the outcome.
 * Deduplication follows the idempotent consumer pattern: one processed_operations row per operation.
 */
@Service
public class PostingProcessor {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final OperationChannels channels;
    private final FaultSettings faults;
    private final ScreeningClient screening;
    private final JsonMapper json = JsonMapper.builder().build();

    public PostingProcessor(JdbcTemplate jdbc, TransactionTemplate tx,
                            OperationChannels channels, FaultSettings faults, ScreeningClient screening) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.channels = channels;
        this.faults = faults;
        this.screening = screening;
    }

    public void process(String operationId, String correlationId, String body) {
        OperationRequested operation;
        try {
            operation = json.readValue(body, OperationRequested.class);
            validate(operation);
        } catch (JacksonException | IllegalArgumentException e) {
            channels.publishDeadLetter(operationId, correlationId, body, e.getMessage());
            return;
        }
        if (faults.dropped(operation.accountId())) {
            return;
        }
        if (faults.delayed(operation.accountId())) {
            pause();
        }
        if (faults.screened(operation.accountId())) {
            if (Boolean.TRUE.equals(tx.execute(status -> registerPending(operation)))) {
                screening.request(operation);
            }
            return;
        }
        OperationPosted posted = tx.execute(status -> post(operation));
        if (posted != null) {
            channels.publishPosted(operation.operationId(), operation.correlationId(),
                    operation.accountId(), json.writeValueAsString(posted));
        }
    }

    /** The decision of the screening service finalises an operation that waits as PENDING. */
    public void decide(String operationId, String body) {
        boolean approved = "APPROVED".equals(json.readTree(body).path("decision").asString());
        OperationPosted posted = tx.execute(status -> finalise(operationId, approved));
        if (posted != null) {
            channels.publishPosted(operationId, posted.correlationId(), posted.accountId(),
                    json.writeValueAsString(posted));
        }
    }

    private boolean registerPending(OperationRequested op) {
        int firstDelivery = jdbc.update(
                "INSERT INTO processed_operations (operation_id) VALUES (?) ON CONFLICT DO NOTHING",
                op.operationId());
        if (firstDelivery == 0) {
            jdbc.update("UPDATE processed_operations SET duplicate_deliveries = duplicate_deliveries + 1"
                    + " WHERE operation_id = ?", op.operationId());
            return false;
        }
        jdbc.update("INSERT INTO postings (operation_id, correlation_id, account_id, amount, currency, status)"
                + " VALUES (?, ?, ?, ?, ?, 'PENDING')",
                op.operationId(), op.correlationId(), op.accountId(), op.amount(), op.currency());
        return true;
    }

    private OperationPosted finalise(String operationId, boolean approved) {
        return jdbc.query("SELECT correlation_id, account_id, amount, currency FROM postings"
                + " WHERE operation_id = ? AND status = 'PENDING' FOR UPDATE", row -> {
                    if (!row.next()) {
                        return null;
                    }
                    String account = row.getString("account_id");
                    BigDecimal amount = row.getBigDecimal("amount");
                    String outcome = approved ? "POSTED" : "REJECTED";
                    if (approved) {
                        jdbc.update("UPDATE accounts SET balance = balance + ? WHERE account_id = ?", amount, account);
                    }
                    jdbc.update("UPDATE postings SET status = ? WHERE operation_id = ?", outcome, operationId);
                    BigDecimal balance = jdbc.queryForObject(
                            "SELECT balance FROM accounts WHERE account_id = ?", BigDecimal.class, account);
                    return new OperationPosted(operationId, row.getString("correlation_id"), account, amount,
                            row.getString("currency"), outcome, balance);
                }, operationId);
    }

    private OperationPosted post(OperationRequested op) {
        int firstDelivery = jdbc.update(
                "INSERT INTO processed_operations (operation_id) VALUES (?) ON CONFLICT DO NOTHING",
                op.operationId());
        if (firstDelivery == 0) {
            jdbc.update("UPDATE processed_operations SET duplicate_deliveries = duplicate_deliveries + 1"
                    + " WHERE operation_id = ?", op.operationId());
            if (!faults.nonIdempotent(op.accountId())) {
                return null;
            }
        }
        BigDecimal amount = faults.misapplied(op.accountId()) ? op.amount().movePointRight(1) : op.amount();
        int credited = jdbc.update("UPDATE accounts SET balance = balance + ? WHERE account_id = ? AND currency = ?",
                amount, op.accountId(), op.currency());
        String status = credited == 1 ? "POSTED" : "REJECTED";
        jdbc.update("INSERT INTO postings (operation_id, correlation_id, account_id, amount, currency, status)"
                + " VALUES (?, ?, ?, ?, ?, ?)",
                op.operationId(), op.correlationId(), op.accountId(), amount, op.currency(), status);
        BigDecimal balance = credited == 1
                ? jdbc.queryForObject("SELECT balance FROM accounts WHERE account_id = ?", BigDecimal.class, op.accountId())
                : null;
        return new OperationPosted(op.operationId(), op.correlationId(), op.accountId(),
                amount, op.currency(), status, balance);
    }

    private static void validate(OperationRequested op) {
        if (op.operationId() == null || op.accountId() == null || op.currency() == null) {
            throw new IllegalArgumentException("operationId, accountId and currency are required");
        }
        if (op.amount() == null || op.amount().signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    private void pause() {
        try {
            Thread.sleep(faults.delay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
