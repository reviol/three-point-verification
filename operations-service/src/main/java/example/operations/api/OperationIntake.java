package example.operations.api;

import java.util.UUID;

import example.operations.messaging.OperationChannels;
import example.operations.processing.OperationRequested;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/** Shared by the REST and SOAP entry points: validates, publishes, answers "accepted". */
@Service
public class OperationIntake {

    private final OperationChannels channels;
    private final JsonMapper json = JsonMapper.builder().build();

    public OperationIntake(OperationChannels channels) {
        this.channels = channels;
    }

    public OperationRequested accept(OperationRequest request, String correlationId) {
        if (request.operationId() == null || request.operationId().isBlank()
                || request.accountId() == null || request.accountId().isBlank()) {
            throw new InvalidOperationException("operationId and accountId are required");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new InvalidOperationException("amount must be positive");
        }
        if (request.currency() == null || request.currency().length() != 3) {
            throw new InvalidOperationException("currency must be a three-letter code");
        }
        String correlation = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString() : correlationId;
        OperationRequested event = new OperationRequested(request.operationId(), correlation,
                request.accountId(), request.amount(), request.currency());
        channels.publishRequested(event.operationId(), correlation, event.accountId(), json.writeValueAsString(event));
        return event;
    }

    public static class InvalidOperationException extends RuntimeException {
        InvalidOperationException(String message) { super(message); }
    }
}
