package example.tpv.data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One operation under test. Every identifier is generated per test, so the operation can be
 * located in a shared topic, queue or table and never collides with another test's data.
 */
public record TestOperation(String operationId, String correlationId, String accountId,
                            BigDecimal openingBalance, BigDecimal amount, String currency) {

    public static TestOperation credit(String openingBalance, String amount) {
        return credit("ACC-", openingBalance, amount);
    }

    public static TestOperation credit(String accountPrefix, String openingBalance, String amount) {
        String unique = UUID.randomUUID().toString();
        return new TestOperation("OP-" + unique, "CORR-" + unique, accountPrefix + unique,
                new BigDecimal(openingBalance), new BigDecimal(amount), "EUR");
    }

    public BigDecimal expectedBalance() {
        return openingBalance.add(amount);
    }
}
