package example.tpv.components;

import java.util.Optional;

import example.tpv.data.TestOperation;
import org.citrusframework.TestActionBuilder;

/**
 * The broker as the scenarios see it. Kafka and JMS implement the same operations, so a
 * scenario does not change when the broker does.
 */
public interface BrokerComponent {

    /** Publishes an operation message into the processing channel, in place of the intake service. */
    TestActionBuilder<?> publishRequested(TestOperation op, String body);

    /** Reads the request message in transit; empty where a read would take it from the service. */
    Optional<TestActionBuilder<?>> observeRequested(TestOperation op, String expectedBody);

    /** Receives this operation's outcome message, in place of the downstream consumer. */
    TestActionBuilder<?> receivePosted(TestOperation op, String expectedBody);

    /** Receives this operation's message from the dead-letter channel. */
    TestActionBuilder<?> receiveDeadLetter(TestOperation op, String expectedReason);

    /** Publishes a screening decision, in place of the downstream screening service. */
    TestActionBuilder<?> publishDecision(TestOperation op, String body);

    /** Removes the messages this operation left in the channels. */
    TestActionBuilder<?> discard(TestOperation op);
}
