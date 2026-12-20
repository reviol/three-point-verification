package example.tpv.behaviors;

import example.tpv.components.Interactions;
import example.tpv.data.TestOperation;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestActionRunner;
import org.citrusframework.TestBehavior;

/** Reusable beginning of a scenario: own data, a credit accepted over REST and its message seen in transit. */
public record AcceptedCredit(TestOperation op, Interactions with) implements TestBehavior {

    @Override
    public void apply(TestActionRunner runner) {
        ThreePointSteps steps = new ThreePointSteps(runner, with);
        steps.prepare(op);
        steps.submitViaRest(op);
        steps.assertRequestMessage(op);
    }
}
