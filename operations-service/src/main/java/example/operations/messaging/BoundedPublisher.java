package example.operations.messaging;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Runs a blocking publish with a time limit. A client that waits for broker credit without end
 * is interrupted after the limit, so a blocked broker turns into a fast, visible failure.
 */
@Component
public class BoundedPublisher {

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Duration timeout;

    public BoundedPublisher(@Value("${app.messaging.publish-timeout}") Duration timeout) {
        this.timeout = timeout;
    }

    public void publish(String destination, Runnable send) {
        Future<?> result = executor.submit(send);
        try {
            result.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            result.cancel(true);
            throw new PublishTimeoutException(destination, e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Publish to " + destination + " failed", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublishTimeoutException(destination, e);
        }
    }
}
