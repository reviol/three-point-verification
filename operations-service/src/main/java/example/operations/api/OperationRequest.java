package example.operations.api;

import java.math.BigDecimal;

/** Credit operation submitted by a caller; operationId is the caller's idempotency key. */
public record OperationRequest(String operationId, String accountId, BigDecimal amount, String currency) {
}
