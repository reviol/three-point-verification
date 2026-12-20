package example.tpv.scenarios;

import example.tpv.data.TestOperation;
import example.tpv.steps.ThreePointSteps;
import org.citrusframework.TestCaseRunner;
import org.citrusframework.annotations.CitrusResource;
import org.citrusframework.annotations.CitrusTest;
import org.junit.jupiter.api.Test;

class ErrorPathIT extends ThreePointTest {

    @Test
    @CitrusTest
    void malformedOperationIsDeadLetteredWithoutEffect(@CitrusResource TestCaseRunner runner) {
        TestOperation op = TestOperation.credit("100.00", "15.00");
        ThreePointSteps steps = new ThreePointSteps(runner, interactions);
        String withoutAmount = """
                { "operationId": "%s", "correlationId": "%s", "accountId": "%s", "currency": "EUR" }
                """.formatted(op.operationId(), op.correlationId(), op.accountId());

        steps.prepare(op);
        steps.publishMalformed(op, withoutAmount);
        steps.assertDeadLettered(op, "@contains('amount')@");
        steps.assertNoBusinessEffect(op);
    }
}
