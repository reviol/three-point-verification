package example.tpv.scenarios;

import example.tpv.data.TestOperation;
import example.tpv.protocol.WaitPolicy;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestCaseRunner;
import org.citrusframework.annotations.CitrusResource;
import org.citrusframework.annotations.CitrusTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RedeliveryIT extends ThreePointTest {

    @Test
    @CitrusTest
    void redeliveredOperationHasSingleBusinessEffect(@CitrusResource TestCaseRunner runner) {
        deliverTwice(runner, TestOperation.credit("100.00", "10.00"));
    }

    /** Expected to FAIL: the service posts NONIDEMPOTENT- accounts without deduplication. */
    @Test
    @Tag("fault-demo")
    @CitrusTest
    void missingDeduplicationIsDetected(@CitrusResource TestCaseRunner runner) {
        deliverTwice(runner, TestOperation.credit("NONIDEMPOTENT-", "100.00", "10.00"));
    }

    private void deliverTwice(TestCaseRunner runner, TestOperation op) {
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        steps.prepare(op);
        steps.publishRequested(op);             // first delivery
        steps.awaitOutcome(op, WaitPolicy.EXAMPLE);
        steps.publishRequested(op);             // same operation identifier again
        steps.awaitDuplicateRegistered(op, WaitPolicy.EXAMPLE);
        steps.assertPersistedState(op);         // still one posting, balance changed once
        steps.assertOutcomeMessage(op);         // takes the outcome message from the queue
    }
}
