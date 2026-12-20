package example.operations.messaging;

/** The broker did not accept a message within the publish timeout (for example, a blocked address). */
public class PublishTimeoutException extends RuntimeException {

    public PublishTimeoutException(String destination, Throwable cause) {
        super("Broker did not accept the message for " + destination + " within the publish timeout", cause);
    }
}
