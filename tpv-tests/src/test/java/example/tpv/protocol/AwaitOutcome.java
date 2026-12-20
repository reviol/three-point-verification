package example.tpv.protocol;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import example.tpv.data.TestOperation;
import io.qameta.allure.Allure;
import org.citrusframework.TestAction;
import org.citrusframework.context.TestContext;
import org.citrusframework.exceptions.ValidationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Waiting protocol at the persisted state: polls the business record and the dependent balance of one
 * operation until both have settled or the timeout ends, and classifies the outcome.
 */
public final class AwaitOutcome implements TestAction {

    /** Statuses the service does not change any more; in any other status the wait goes on. */
    private static final Set<String> FINAL = Set.of("POSTED", "REJECTED");

    private final JdbcTemplate jdbc;
    private final TestOperation operation;
    private final WaitPolicy policy;
    private final boolean failOnDefect;
    private List<Map<String, Object>> postings;
    private List<BigDecimal> balance;
    private Outcome outcome;

    public AwaitOutcome(DataSource db, TestOperation operation, WaitPolicy policy, boolean failOnDefect) {
        this.jdbc = new JdbcTemplate(db);
        this.operation = operation;
        this.policy = policy;
        this.failOnDefect = failOnDefect;
    }

    @Override
    public void execute(TestContext context) {
        // counted from the submission, so the observations made before the wait are included
        long submitted = Long.parseLong(context.getVariable("submitted"));
        Duration elapsed;
        do {
            postings = jdbc.queryForList(
                    "SELECT amount, currency, status FROM postings WHERE operation_id = ?", operation.operationId());
            balance = jdbc.queryForList(
                    "SELECT balance FROM accounts WHERE account_id = ?", BigDecimal.class, operation.accountId());
            elapsed = Duration.ofNanos(System.nanoTime() - submitted);
            if (settled() || elapsed.compareTo(policy.timeout()) >= 0) {
                break;
            }
            pause(policy.interval());
        } while (true);

        outcome = classify(elapsed);
        String evidence = evidence(elapsed);
        Allure.attachment("Waiting protocol: " + outcome, evidence);
        context.setVariable("outcome", outcome.name());

        boolean defect = outcome == Outcome.NOT_PROCESSED || outcome == Outcome.PROCESSED_INCORRECTLY;
        if (failOnDefect && defect) {
            throw new ValidationException(outcome + " for operation " + operation.operationId() + "\n" + evidence);
        }
    }

    public Outcome outcome() {
        return outcome;
    }

    /** Settled: every record is final, and either the record is wrong or the balance has followed it. */
    private boolean settled() {
        return !postings.isEmpty()
                && postings.stream().allMatch(posting -> FINAL.contains(posting.get("status")))
                && (!recordCorrect() || balanceCorrect());
    }

    private Outcome classify(Duration elapsed) {
        if (postings.isEmpty()) {
            return Outcome.NOT_PROCESSED;
        }
        if (!recordCorrect() || !balanceCorrect()) {
            return Outcome.PROCESSED_INCORRECTLY;   // includes an operation left in an intermediate status
        }
        return elapsed.compareTo(policy.expectedProcessing()) <= 0
                ? Outcome.COMPLETED_ON_TIME : Outcome.COMPLETED_LATE;
    }

    private boolean recordCorrect() {
        return postings.size() == 1
                && "POSTED".equals(postings.get(0).get("status"))
                && operation.amount().compareTo((BigDecimal) postings.get(0).get("amount")) == 0
                && operation.currency().equals(postings.get(0).get("currency"));
    }

    private boolean balanceCorrect() {
        return balance.size() == 1 && operation.expectedBalance().compareTo(balance.get(0)) == 0;
    }

    /** What a triage needs when the wait ends: the record, the consumer's trace and the account. */
    private String evidence(Duration elapsed) {
        List<Map<String, Object>> consumed = jdbc.queryForList(
                "SELECT first_seen_at, duplicate_deliveries FROM processed_operations WHERE operation_id = ?",
                operation.operationId());
        return """
                operationId:   %s
                correlationId: %s
                elapsed:       %d ms since submission (expected %d ms, timeout %d ms)
                postings:      %s
                consumed:      %s
                balance:       %s (expected %s)
                """.formatted(operation.operationId(), operation.correlationId(), elapsed.toMillis(),
                policy.expectedProcessing().toMillis(), policy.timeout().toMillis(), postings,
                consumed.isEmpty() ? "no trace of consumption" : consumed, balance, operation.expectedBalance());
    }

    private static void pause(Duration interval) {
        try {
            Thread.sleep(interval);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the outcome", e);
        }
    }
}
