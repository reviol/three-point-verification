package example.operations.processing;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Asks the screening service to look at an operation; the decision comes later over the broker. */
@Component
public class ScreeningClient {

    private final RestClient client;

    public ScreeningClient(@Value("${app.screening.url}") String url, @Value("${app.screening.timeout}") Duration timeout) {
        // HTTP/1.1: no h2c upgrade header on a plain connection
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout).build());
        factory.setReadTimeout(timeout);
        client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    void request(OperationRequested op) {
        client.post().uri("/screenings").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("operationId", op.operationId(), "accountId", op.accountId(),
                        "amount", (BigDecimal) op.amount()))
                .retrieve().toBodilessEntity();
    }
}
