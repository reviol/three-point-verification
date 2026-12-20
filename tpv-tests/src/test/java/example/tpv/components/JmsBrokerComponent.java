package example.tpv.components;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import example.tpv.data.TestOperation;
import example.tpv.protocol.Bounded;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSConsumer;
import jakarta.jms.JMSContext;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;
import org.citrusframework.TestAction;
import org.citrusframework.TestActionBuilder;
import org.citrusframework.dsl.TestActionSupport;
import org.citrusframework.jms.endpoint.JmsEndpoint;
import org.citrusframework.jms.endpoint.JmsEndpointBuilder;
import org.citrusframework.message.MessageType;

public final class JmsBrokerComponent implements BrokerComponent, TestActionSupport {

    private static final Duration SEND_LIMIT = Duration.ofSeconds(10);

    private static final List<String> QUEUES = List.of("OPERATIONS.REQUESTED", "OPERATIONS.POSTED",
            "OPERATIONS.DEAD.LETTER", "OPERATIONS.SCREENED");

    private final ConnectionFactory connectionFactory;

    public JmsBrokerComponent(String brokerUrl, String user, String password) {
        connectionFactory = new ActiveMQConnectionFactory(brokerUrl, user, password);
    }

    private JmsEndpoint queue(String name) {
        return new JmsEndpointBuilder()
                .connectionFactory(connectionFactory)
                .destination(name)
                .timeout(10_000L)
                .build();
    }

    @Override
    public TestActionBuilder<?> publishRequested(TestOperation op, String body) {
        return publish("OPERATIONS.REQUESTED", "OperationRequested", op, body);
    }

    @Override
    public TestActionBuilder<?> publishDecision(TestOperation op, String body) {
        return publish("OPERATIONS.SCREENED", "OperationScreened", op, body);
    }

    private TestActionBuilder<?> publish(String queue, String type, TestOperation op, String body) {
        return Bounded.within(SEND_LIMIT, send().endpoint(queue(queue))
                .message()
                .header("messageType", type)
                .header("operationId", op.operationId())
                .header("correlationId", op.correlationId())
                .body(body));
    }

    /** A received message leaves the queue, so the request message is not read in transit. */
    @Override
    public Optional<TestActionBuilder<?>> observeRequested(TestOperation op, String expectedBody) {
        return Optional.empty();
    }

    @Override
    public TestActionBuilder<?> receivePosted(TestOperation op, String expectedBody) {
        return receive().endpoint(queue("OPERATIONS.POSTED"))
                .selector(byOperation(op))
                .message()
                .type(MessageType.JSON)
                .header("messageType", "OperationPosted")
                .header("correlationId", op.correlationId())
                .body(expectedBody);
    }

    @Override
    public TestActionBuilder<?> receiveDeadLetter(TestOperation op, String expectedReason) {
        return receive().endpoint(queue("OPERATIONS.DEAD.LETTER"))
                .selector(byOperation(op))
                .message()
                .header("messageType", "OperationRejected")
                .header("errorReason", expectedReason);
    }

    /** Takes this operation's leftovers off every queue, so that an aborted test does not feed the next run. */
    @Override
    public TestActionBuilder<?> discard(TestOperation op) {
        return () -> (TestAction) context -> {
            try (JMSContext jms = connectionFactory.createContext()) {
                for (String queue : QUEUES) {
                    JMSConsumer consumer = jms.createConsumer(jms.createQueue(queue), byOperation(op));
                    while (consumer.receiveNoWait() != null) {
                        // discarded
                    }
                }
            }
        };
    }

    /** JMS message selector on the identifier property: the queue keeps other tests' messages. */
    private static String byOperation(TestOperation op) {
        return "operationId = '%s'".formatted(op.operationId());
    }
}
