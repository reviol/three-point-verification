package example.tpv.steps;

import java.time.Duration;

import example.tpv.components.Interactions;
import example.tpv.data.OperationMessages;
import example.tpv.data.TestOperation;
import example.tpv.protocol.AwaitOutcome;
import example.tpv.protocol.Outcome;
import example.tpv.protocol.WaitPolicy;
import io.qameta.allure.Allure;
import io.qameta.allure.model.Status;
import org.citrusframework.TestActionRunner;
import org.citrusframework.dsl.TestActionSupport;
import org.citrusframework.message.MessageType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Step layer: each method is one step of a three-point test and one step of the report.
 * Steps know what to assert at a point; the interaction components know how to reach it.
 */
public final class ThreePointSteps implements TestActionSupport {

    private final TestActionRunner runner;
    private final Interactions with;

    public ThreePointSteps(TestActionRunner runner, Interactions with) {
        this.runner = runner;
        this.with = with;
    }

    /** Test data: an account owned by this test only; queue leftovers and records go when the test ends. */
    public void prepare(TestOperation op) {
        step("Test data: own account " + op.accountId(), () -> {
            runner.$(createVariable("operationId", op.operationId()));
            runner.$(createVariable("accountId", op.accountId()));
            runner.$(sql().dataSource(with.db())
                    .statement("INSERT INTO accounts (account_id, currency, balance) VALUES ('${accountId}', '%s', %s)"
                            .formatted(op.currency(), op.openingBalance().toPlainString())));
            runner.$(doFinally().actions(
                    with.broker().discard(op),
                    sql().dataSource(with.db())
                            .statement("DELETE FROM postings WHERE account_id = '${accountId}'")
                            .statement("DELETE FROM processed_operations WHERE operation_id = '${operationId}'")
                            .statement("DELETE FROM accounts WHERE account_id = '${accountId}'")));
        });
    }

    /** Point 1 over REST: accepted, same operation identifier, correlation identifier echoed. */
    public void submitViaRest(TestOperation op) {
        markSubmission();
        step("Point 1: request and response (REST)", () -> {
            runner.$(http().client(with.api())
                    .send()
                    .post("/operations")
                    .message()
                    .contentType(MediaType.APPLICATION_JSON_VALUE)
                    .header("X-Correlation-Id", op.correlationId())
                    .body(OperationMessages.restRequest(op)));
            runner.$(http().client(with.api())
                    .receive()
                    .response(HttpStatus.ACCEPTED)
                    .message()
                    .type(MessageType.JSON)
                    .header("X-Correlation-Id", op.correlationId())
                    .body(OperationMessages.restAccepted(op)));
        });
    }

    /** Point 1 over SOAP: the same assertions on a different entry point. */
    public void submitViaSoap(TestOperation op) {
        markSubmission();
        step("Point 1: request and response (SOAP)", () -> {
            runner.$(soap().client(with.soap())
                    .send()
                    .message()
                    .body(OperationMessages.soapRequest(op)));
            runner.$(soap().client(with.soap())
                    .receive()
                    .message()
                    .body(OperationMessages.soapAccepted(op)));
        });
    }

    /** Point 2: the message the request produced, read in transit before the wait starts. */
    public void assertRequestMessage(TestOperation op) {
        with.broker().observeRequested(op, OperationMessages.requested(op)).ifPresentOrElse(
                observation -> step("Point 2: request message in transit", () -> runner.$(observation)),
                () -> Allure.step("Point 2: not readable in transit, checked at the exit of the chain", Status.SKIPPED));
    }

    /** Input side of Point 2: the test publishes the operation message, in place of the intake service. */
    public void publishRequested(TestOperation op) {
        markSubmission();
        step("Point 2 (input): operation message published by the test",
                () -> runner.$(with.broker().publishRequested(op, OperationMessages.requested(op))));
    }

    /** Publishes a message the consumer must reject. */
    public void publishMalformed(TestOperation op, String body) {
        step("Point 2 (input): malformed operation message",
                () -> runner.$(with.broker().publishRequested(op, body)));
    }

    /** Bounded wait on the persisted state; fails with evidence if the operation is lost or wrong. */
    public void awaitOutcome(TestOperation op, WaitPolicy policy) {
        step("Waiting protocol", () -> runner.$(new AwaitOutcome(with.db(), op, policy, true)));
    }

    /** Runs the waiting protocol without failing and returns its classification. */
    public Outcome classifyOutcome(TestOperation op, WaitPolicy policy) {
        AwaitOutcome await = new AwaitOutcome(with.db(), op, policy, false);
        step("Waiting protocol (classification)", () -> runner.$(await));
        return await.outcome();
    }

    /** Point 2 at the exit of the chain: the outcome message, received in place of the downstream consumer. */
    public void assertOutcomeMessage(TestOperation op) {
        step("Point 2: outcome message at the exit of the chain",
                () -> runner.$(with.broker().receivePosted(op, OperationMessages.posted(op))));
    }

    /** Point 3: exactly one posting with the expected values, and the balance changed once. */
    public void assertPersistedState(TestOperation op) {
        step("Point 3: persisted state", () -> runner.$(sql().dataSource(with.db())
                .query()
                .statement("SELECT COUNT(*) AS postings, MAX(status) AS status, MAX(amount) AS amount"
                        + " FROM postings WHERE operation_id = '${operationId}'")
                .statement("SELECT balance FROM accounts WHERE account_id = '${accountId}'")
                .validate("POSTINGS", "1")
                .validate("STATUS", "POSTED")
                .validate("AMOUNT", op.amount().toPlainString())
                .validate("BALANCE", op.expectedBalance().toPlainString())));
    }

    /** Proof that a redelivered message reached the consumer: without it, "no second effect" proves nothing. */
    public void awaitDuplicateRegistered(TestOperation op, WaitPolicy policy) {
        long attempts = policy.timeout().toMillis() / policy.interval().toMillis();
        step("Redelivery reached the consumer", () -> runner.$(repeatOnError()
                .until("i > " + attempts)
                .autoSleep(Duration.ofMillis(policy.interval().toMillis()))
                .actions(sql().dataSource(with.db())
                        .query()
                        .statement("SELECT duplicate_deliveries FROM processed_operations"
                                + " WHERE operation_id = '${operationId}'")
                        .validate("DUPLICATE_DELIVERIES", "1"))));
    }

    /** Stub of the screening service, synchronous part: the call arrives and is answered at once. */
    public void acknowledgeScreening(TestOperation op) {
        step("Stub: screening call answered with 202", () -> {
            runner.$(http().server(with.screening())
                    .receive()
                    .post("/screenings")
                    .message()
                    .type(MessageType.JSON)
                    .body(OperationMessages.screeningCall(op)));
            runner.$(http().server(with.screening())
                    .send()
                    .response(HttpStatus.ACCEPTED));
        });
    }

    /** Stub of the screening service, asynchronous part: the decision follows while the test already polls. */
    public void decideLater(TestOperation op, String decision) {
        step("Stub: decision " + decision + " published later", () -> runner.$(async().actions(
                sleep().milliseconds(1_000L),
                with.broker().publishDecision(op, OperationMessages.decision(op, decision)))));
    }

    /** Error path: the rejected message reached the dead-letter channel with a reason. */
    public void assertDeadLettered(TestOperation op, String reasonMatcher) {
        step("Point 2: message in the dead-letter channel",
                () -> runner.$(with.broker().receiveDeadLetter(op, reasonMatcher)));
    }

    /** Point 3 for a rejected operation: no posting and an unchanged balance. */
    public void assertNoBusinessEffect(TestOperation op) {
        step("Point 3: no persisted effect", () -> runner.$(sql().dataSource(with.db())
                .query()
                .statement("SELECT COUNT(*) AS postings FROM postings WHERE operation_id = '${operationId}'")
                .statement("SELECT balance FROM accounts WHERE account_id = '${accountId}'")
                .validate("POSTINGS", "0")
                .validate("BALANCE", op.openingBalance().toPlainString())));
    }

    /** The waiting protocol counts the elapsed time from here. */
    private void markSubmission() {
        runner.$(createVariable("submitted", Long.toString(System.nanoTime())));
    }

    private static void step(String name, Runnable body) {
        Allure.step(name, body::run);
    }
}
