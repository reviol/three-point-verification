package example.tpv.protocol;

import java.time.Duration;

/**
 * Bounded waiting: the processing time the system is expected to need, the limit after which
 * the operation counts as not processed, and the interval between two observations.
 */
public record WaitPolicy(Duration expectedProcessing, Duration timeout, Duration interval) {

    /** Example settings for the demonstration service, not a recommendation for other systems. */
    public static final WaitPolicy EXAMPLE =
            new WaitPolicy(Duration.ofSeconds(5), Duration.ofSeconds(10), Duration.ofMillis(250));
}
