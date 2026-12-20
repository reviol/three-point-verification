package example.operations.api;

import java.util.Map;

import example.operations.messaging.PublishTimeoutException;
import example.operations.processing.OperationRequested;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/operations")
public class OperationController {

    static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final OperationIntake intake;

    public OperationController(OperationIntake intake) {
        this.intake = intake;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> create(@RequestBody OperationRequest request,
            @RequestHeader(value = CORRELATION_HEADER, required = false) String correlationId) {
        OperationRequested accepted = intake.accept(request, correlationId);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header(CORRELATION_HEADER, accepted.correlationId())
                .body(Map.of("operationId", accepted.operationId(), "status", "ACCEPTED"));
    }

    /** Error responses carry the caller's correlation identifier too, so a failure stays traceable. */
    @ExceptionHandler(PublishTimeoutException.class)
    public ResponseEntity<Map<String, String>> unavailable(PublishTimeoutException e, HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), request);
    }

    @ExceptionHandler(OperationIntake.InvalidOperationException.class)
    public ResponseEntity<Map<String, String>> invalid(OperationIntake.InvalidOperationException e,
                                                       HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message,
                                                             HttpServletRequest request) {
        String correlationId = request.getHeader(CORRELATION_HEADER);
        return ResponseEntity.status(status)
                .header(CORRELATION_HEADER, correlationId == null ? "" : correlationId)
                .body(Map.of("error", message));
    }
}
