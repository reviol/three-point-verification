package example.operations.processing;

import java.math.BigDecimal;

/** Message published by the posting processor for downstream consumers once the outcome is persisted. */
public record OperationPosted(String operationId, String correlationId, String accountId,
                              BigDecimal amount, String currency, String status, BigDecimal balanceAfter) {
}
