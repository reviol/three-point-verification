package example.operations.processing;

import java.math.BigDecimal;

/** Message published by the intake API and consumed by the posting processor. */
public record OperationRequested(String operationId, String correlationId, String accountId,
                                 BigDecimal amount, String currency) {
}
