package example.tpv.data;

/** Message templates: what the test sends and what it expects at each observation point. */
public final class OperationMessages {

    private OperationMessages() {
    }

    public static String restRequest(TestOperation op) {
        return """
                { "operationId": "%s", "accountId": "%s", "amount": %s, "currency": "%s" }
                """.formatted(op.operationId(), op.accountId(), op.amount().toPlainString(), op.currency());
    }

    public static String restAccepted(TestOperation op) {
        return """
                { "operationId": "%s", "status": "ACCEPTED" }
                """.formatted(op.operationId());
    }

    public static String soapRequest(TestOperation op) {
        return """
                <ops:CreateOperationRequest xmlns:ops="urn:example:operations">
                  <ops:operationId>%s</ops:operationId>
                  <ops:correlationId>%s</ops:correlationId>
                  <ops:accountId>%s</ops:accountId>
                  <ops:amount>%s</ops:amount>
                  <ops:currency>%s</ops:currency>
                </ops:CreateOperationRequest>
                """.formatted(op.operationId(), op.correlationId(), op.accountId(),
                op.amount().toPlainString(), op.currency());
    }

    public static String soapAccepted(TestOperation op) {
        return """
                <CreateOperationResponse xmlns="urn:example:operations">
                  <operationId>%s</operationId>
                  <correlationId>%s</correlationId>
                  <status>ACCEPTED</status>
                </CreateOperationResponse>
                """.formatted(op.operationId(), op.correlationId());
    }

    /** The message the intake service publishes; the test publishes it itself to test the consumer. */
    public static String requested(TestOperation op) {
        return """
                { "operationId": "%s", "correlationId": "%s", "accountId": "%s", "amount": %s, "currency": "%s" }
                """.formatted(op.operationId(), op.correlationId(), op.accountId(),
                op.amount().toPlainString(), op.currency());
    }

    /** The call the service makes to the screening service. */
    public static String screeningCall(TestOperation op) {
        return """
                { "operationId": "%s", "accountId": "%s", "amount": %s }
                """.formatted(op.operationId(), op.accountId(), op.amount().toPlainString());
    }

    /** The decision the screening service sends back over the broker. */
    public static String decision(TestOperation op, String decision) {
        return """
                { "operationId": "%s", "decision": "%s" }
                """.formatted(op.operationId(), decision);
    }

    /** Expected outcome message: identifiers, business data and the balance after posting. */
    public static String posted(TestOperation op) {
        return """
                { "operationId": "%s", "correlationId": "%s", "accountId": "%s", "amount": %s,
                  "currency": "%s", "status": "POSTED", "balanceAfter": %s }
                """.formatted(op.operationId(), op.correlationId(), op.accountId(),
                op.amount().toPlainString(), op.currency(), op.expectedBalance().toPlainString());
    }
}
