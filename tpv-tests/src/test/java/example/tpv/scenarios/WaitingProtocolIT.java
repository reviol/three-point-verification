package example.tpv.scenarios;

import example.tpv.behaviors.AcceptedCredit;
import example.tpv.data.TestOperation;
import example.tpv.protocol.Outcome;
import example.tpv.protocol.WaitPolicy;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestCaseRunner;
import org.citrusframework.annotations.CitrusResource;
import org.citrusframework.annotations.CitrusTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the decision table of the waiting protocol against the service's injected faults. */
class WaitingProtocolIT extends ThreePointTest {

    @ParameterizedTest(name = "{0} account -> {1}")
    @CsvSource({
            "ACC-,        COMPLETED_ON_TIME",
            "SLOW-,       COMPLETED_LATE",
            "LOST-,       NOT_PROCESSED",
            "MISAPPLIED-, PROCESSED_INCORRECTLY"
    })
    @CitrusTest
    void outcomeIsClassified(String accountPrefix, Outcome expected, @CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit(accountPrefix, "100.00", "5.00");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);

        runner.$(apply(new AcceptedCredit(op, interactions)));
        assertEquals(expected, steps.classifyOutcome(op, WaitPolicy.EXAMPLE));
    }
}
