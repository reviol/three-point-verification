package example.tpv.scenarios;

import example.tpv.behaviors.AcceptedCredit;
import example.tpv.data.TestOperation;
import example.tpv.protocol.Outcome;
import example.tpv.protocol.WaitPolicy;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestCaseRunner;
import org.citrusframework.annotations.CitrusResource;
import org.citrusframework.annotations.CitrusTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The test plays the downstream screening service, which answers at once and decides later. */
class ScreeningIT extends ThreePointTest {

    @Test
    @CitrusTest
    void screenedOperationIsPostedAfterTheDecision(@CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit("SCREENED-", "100.00", "60.00");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        runner.$(apply(new AcceptedCredit(op, interactions)));
        steps.acknowledgeScreening(op);         // stub answers at once over HTTP
        steps.decideLater(op, "APPROVED");      // stub answers later over the broker
        steps.awaitOutcome(op, WaitPolicy.EXAMPLE);  // polls through PENDING
        steps.assertPersistedState(op);
        steps.assertOutcomeMessage(op);
    }

    @Test
    @CitrusTest
    void operationWithoutDecisionIsNotTakenForCompleted(@CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit("SCREENED-", "100.00", "60.00");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        runner.$(apply(new AcceptedCredit(op, interactions)));
        steps.acknowledgeScreening(op);
        assertEquals(Outcome.PROCESSED_INCORRECTLY,
                steps.classifyOutcome(op, WaitPolicy.EXAMPLE));
    }
}
