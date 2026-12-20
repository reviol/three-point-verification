package example.operations.messaging;

/** Broker-neutral port: the Kafka and JMS adapters implement the same three channels. */
public interface OperationChannels {

    String MESSAGE_TYPE = "messageType";
    String OPERATION_ID = "operationId";
    String CORRELATION_ID = "correlationId";
    String ERROR_REASON = "errorReason";

    void publishRequested(String operationId, String correlationId, String accountId, String body);

    void publishPosted(String operationId, String correlationId, String accountId, String body);

    void publishDeadLetter(String operationId, String correlationId, String body, String reason);
}
