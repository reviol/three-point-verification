package example.tpv.protocol;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.citrusframework.TestAction;
import org.citrusframework.TestActionBuilder;
import org.citrusframework.context.TestContext;
import org.citrusframework.exceptions.CitrusRuntimeException;

/**
 * Gives a time limit to an action that has none of its own, such as a send that waits for broker
 * credit. After the limit the action is interrupted and the step fails with a named cause.
 */
public final class Bounded implements TestAction {

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    private final Duration limit;
    private final TestActionBuilder<?> action;

    private Bounded(Duration limit, TestActionBuilder<?> action) {
        this.limit = limit;
        this.action = action;
    }

    public static TestActionBuilder<TestAction> within(Duration limit, TestActionBuilder<?> action) {
        return () -> new Bounded(limit, action);
    }

    @Override
    public void execute(TestContext context) {
        Future<?> result = EXECUTOR.submit(() -> action.build().execute(context));
        try {
            result.get(limit.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            result.cancel(true);
            throw new CitrusRuntimeException("Not completed within " + limit.toMillis()
                    + " ms: the broker did not accept the message (blocked address or full broker disk?)");
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException runtime ? runtime : new CitrusRuntimeException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CitrusRuntimeException("Interrupted while sending", e);
        }
    }
}
