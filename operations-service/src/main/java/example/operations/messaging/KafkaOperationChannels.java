package example.operations.messaging;

import java.nio.charset.StandardCharsets;

import example.operations.processing.PostingProcessor;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;

@Configuration
@Profile("kafka")
public class KafkaOperationChannels implements OperationChannels {

    static final String REQUESTED = "operations.requested";
    static final String POSTED = "operations.posted";
    static final String DEAD_LETTER = "operations.dead-letter";
    static final String SCREENED = "operations.screened";

    private final KafkaTemplate<String, String> kafka;
    private final BoundedPublisher bounded;
    private final PostingProcessor processor;

    public KafkaOperationChannels(KafkaTemplate<String, String> kafka, BoundedPublisher bounded,
                                  @Lazy PostingProcessor processor) {
        this.kafka = kafka;
        this.bounded = bounded;
        this.processor = processor;
    }

    @Bean NewTopic requestedTopic() { return TopicBuilder.name(REQUESTED).partitions(1).replicas(1).build(); }

    @Bean NewTopic postedTopic() { return TopicBuilder.name(POSTED).partitions(1).replicas(1).build(); }

    @Bean NewTopic deadLetterTopic() { return TopicBuilder.name(DEAD_LETTER).partitions(1).replicas(1).build(); }

    @Bean NewTopic screenedTopic() { return TopicBuilder.name(SCREENED).partitions(1).replicas(1).build(); }

    @Override
    public void publishRequested(String operationId, String correlationId, String accountId, String body) {
        send(REQUESTED, accountId, body, "OperationRequested", operationId, correlationId, null);
    }

    @Override
    public void publishPosted(String operationId, String correlationId, String accountId, String body) {
        send(POSTED, accountId, body, "OperationPosted", operationId, correlationId, null);
    }

    @Override
    public void publishDeadLetter(String operationId, String correlationId, String body, String reason) {
        send(DEAD_LETTER, operationId, body, "OperationRejected", operationId, correlationId, reason);
    }

    @KafkaListener(topics = REQUESTED, groupId = "posting-processor")
    void onRequested(ConsumerRecord<String, String> record) {
        processor.process(header(record, OPERATION_ID), header(record, CORRELATION_ID), record.value());
    }

    @KafkaListener(topics = SCREENED, groupId = "posting-processor")
    void onScreened(ConsumerRecord<String, String> record) {
        processor.decide(header(record, OPERATION_ID), record.value());
    }

    private void send(String topic, String key, String body, String type,
                      String operationId, String correlationId, String reason) {
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, body);
        record.headers().add(MESSAGE_TYPE, bytes(type));
        record.headers().add(OPERATION_ID, bytes(operationId));
        record.headers().add(CORRELATION_ID, bytes(correlationId));
        if (reason != null) {
            record.headers().add(ERROR_REASON, bytes(reason));
        }
        bounded.publish(topic, () -> kafka.send(record).join());
    }

    private static byte[] bytes(String value) {
        return value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
