package example.tpv.scenarios;

import example.tpv.data.TestOperation;
import example.tpv.protocol.WaitPolicy;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestCaseRunner;
import org.citrusframework.annotations.CitrusResource;
import org.citrusframework.annotations.CitrusTest;
import org.junit.jupiter.api.Test;

class CreditOperationIT extends ThreePointTest {

    @Test
    @CitrusTest
    void creditSubmittedOverRestIsPostedOnce(@CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit("100.00", "25.50");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        steps.prepare(op);
        steps.submitViaRest(op);              // Point 1
        steps.assertRequestMessage(op);       // Point 2, in transit
        steps.awaitOutcome(op, WaitPolicy.EXAMPLE);  // bounded wait, classified outcome
        steps.assertPersistedState(op);       // Point 3
        steps.assertOutcomeMessage(op);       // Point 2, at the exit of the chain
    }

    @Test
    @CitrusTest
    void creditSubmittedOverSoapIsPostedOnce(@CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit("100.00", "40.00");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        steps.prepare(op);
        steps.submitViaSoap(op);
        steps.assertRequestMessage(op);
        steps.awaitOutcome(op, WaitPolicy.EXAMPLE);
        steps.assertPersistedState(op);
        steps.assertOutcomeMessage(op);
    }
}
