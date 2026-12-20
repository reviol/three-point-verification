package example.tpv.components;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import example.tpv.data.TestOperation;
import example.tpv.protocol.Bounded;
import org.citrusframework.TestActionBuilder;
import org.citrusframework.dsl.TestActionSupport;
import org.citrusframework.kafka.endpoint.KafkaEndpoint;
import org.citrusframework.kafka.message.KafkaMessageHeaders;
import org.citrusframework.message.MessageType;

import static org.citrusframework.kafka.endpoint.KafkaMessageFilter.kafkaMessageFilter;
import static org.citrusframework.kafka.endpoint.selector.KafkaMessageByHeaderSelector.kafkaHeaderEquals;

public final class KafkaBrokerComponent implements BrokerComponent, TestActionSupport {

    private static final Duration SEND_LIMIT = Duration.ofSeconds(10);

    private static final Duration LOOKBACK = Duration.ofMinutes(5);

    private final KafkaEndpoint requested;
    private final KafkaEndpoint posted;
    private final KafkaEndpoint deadLetter;
    private final KafkaEndpoint screened;

    public KafkaBrokerComponent(String bootstrapServers) {
        requested = topic(bootstrapServers, "operations.requested");
        posted = topic(bootstrapServers, "operations.posted");
        deadLetter = topic(bootstrapServers, "operations.dead-letter");
        screened = topic(bootstrapServers, "operations.screened");
    }

    private static KafkaEndpoint topic(String bootstrapServers, String name) {
        return KafkaEndpoint.builder()
                .server(bootstrapServers)
                .topic(name)
                .randomConsumerGroup(true)   // never competes with the service's consumer group
                .useThreadSafeConsumer()
                .timeout(10_000L)
                .build();
    }

    @Override
    public TestActionBuilder<?> publishRequested(TestOperation op, String body) {
        return publish(requested, "OperationRequested", op, body);
    }

    @Override
    public TestActionBuilder<?> publishDecision(TestOperation op, String body) {
        return publish(screened, "OperationScreened", op, body);
    }

    private TestActionBuilder<?> publish(KafkaEndpoint topic, String type, TestOperation op, String body) {
        return Bounded.within(SEND_LIMIT, send().endpoint(topic)
                .message()
                .header(KafkaMessageHeaders.MESSAGE_KEY, op.accountId())
                .header("messageType", type)
                .header("operationId", op.operationId())
                .header("correlationId", op.correlationId())
                .body(body));
    }

    /** A log keeps its records, so a consumer group of the test's own takes nothing from the service. */
    @Override
    public Optional<TestActionBuilder<?>> observeRequested(TestOperation op, String expectedBody) {
        return Optional.of(receive(requested, "OperationRequested", op, expectedBody));
    }

    @Override
    public TestActionBuilder<?> receivePosted(TestOperation op, String expectedBody) {
        return receive(posted, "OperationPosted", op, expectedBody);
    }

    private TestActionBuilder<?> receive(KafkaEndpoint topic, String type, TestOperation op, String expectedBody) {
        return receive().endpoint(topic)
                .selector(byOperation(op))
                .message()
                .type(MessageType.JSON)
                .header(KafkaMessageHeaders.MESSAGE_KEY, op.accountId())
                .header("messageType", type)
                .header("correlationId", op.correlationId())
                .body(expectedBody);
    }

    @Override
    public TestActionBuilder<?> receiveDeadLetter(TestOperation op, String expectedReason) {
        return receive().endpoint(deadLetter)
                .selector(byOperation(op))
                .message()
                .header("messageType", "OperationRejected")
                .header("errorReason", expectedReason);
    }

    /** Nothing to remove: records stay for the retention period and are told apart by identifier. */
    @Override
    public TestActionBuilder<?> discard(TestOperation op) {
        return echo("Records of " + op.operationId() + " remain until retention removes them");
    }

    /** Locates the operation's record in a shared topic by its identifier header. */
    private static Map<String, String> byOperation(TestOperation op) {
        return kafkaMessageFilter()
                .eventLookbackWindow(LOOKBACK)
                .kafkaMessageSelector(kafkaHeaderEquals("operationId", op.operationId()))
                .build();
    }
}
