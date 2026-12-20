package example.operations.processing;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Fault injection of the demonstration service, keyed by account identifier prefix. */
@ConfigurationProperties("app.faults")
public record FaultSettings(String delayedPrefix, Duration delay, String droppedPrefix,
                            String misappliedPrefix, String nonIdempotentPrefix, String screenedPrefix) {

    boolean delayed(String accountId) { return accountId.startsWith(delayedPrefix); }

    boolean dropped(String accountId) { return accountId.startsWith(droppedPrefix); }

    boolean misapplied(String accountId) { return accountId.startsWith(misappliedPrefix); }

    boolean screened(String accountId) { return accountId.startsWith(screenedPrefix); }

    boolean nonIdempotent(String accountId) { return accountId.startsWith(nonIdempotentPrefix); }
}
