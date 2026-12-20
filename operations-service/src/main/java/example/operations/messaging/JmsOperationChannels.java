package example.operations.messaging;

import example.operations.processing.PostingProcessor;
import jakarta.jms.JMSException;
import jakarta.jms.TextMessage;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("jms")
public class JmsOperationChannels implements OperationChannels {

    static final String REQUESTED = "OPERATIONS.REQUESTED";
    static final String POSTED = "OPERATIONS.POSTED";
    static final String DEAD_LETTER = "OPERATIONS.DEAD.LETTER";
    static final String SCREENED = "OPERATIONS.SCREENED";

    private final JmsTemplate jms;
    private final BoundedPublisher bounded;
    private final PostingProcessor processor;

    public JmsOperationChannels(JmsTemplate jms, BoundedPublisher bounded, @Lazy PostingProcessor processor) {
        this.jms = jms;
        this.bounded = bounded;
        this.processor = processor;
    }

    @Override
    public void publishRequested(String operationId, String correlationId, String accountId, String body) {
        send(REQUESTED, body, "OperationRequested", operationId, correlationId, null);
    }

    @Override
    public void publishPosted(String operationId, String correlationId, String accountId, String body) {
        send(POSTED, body, "OperationPosted", operationId, correlationId, null);
    }

    @Override
    public void publishDeadLetter(String operationId, String correlationId, String body, String reason) {
        send(DEAD_LETTER, body, "OperationRejected", operationId, correlationId, reason);
    }

    @JmsListener(destination = REQUESTED)
    void onRequested(TextMessage message) throws JMSException {
        processor.process(message.getStringProperty(OPERATION_ID),
                message.getStringProperty(CORRELATION_ID), message.getText());
    }

    @JmsListener(destination = SCREENED)
    void onScreened(TextMessage message) throws JMSException {
        processor.decide(message.getStringProperty(OPERATION_ID), message.getText());
    }

    private void send(String queue, String body, String type,
                      String operationId, String correlationId, String reason) {
        bounded.publish(queue, () -> jms.send(queue, session -> {
            TextMessage message = session.createTextMessage(body);
            message.setStringProperty(MESSAGE_TYPE, type);
            message.setStringProperty(OPERATION_ID, operationId);
            message.setStringProperty(CORRELATION_ID, correlationId);
            message.setJMSCorrelationID(correlationId);
            if (reason != null) {
                message.setStringProperty(ERROR_REASON, reason);
            }
            return message;
        }));
    }
}
