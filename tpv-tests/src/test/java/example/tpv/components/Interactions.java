package example.tpv.components;

import javax.sql.DataSource;

import org.citrusframework.http.client.HttpClient;
import org.citrusframework.http.server.HttpServer;
import org.citrusframework.ws.client.WebServiceClient;

/** The interaction components a scenario uses: one per channel of the system under test. */
public record Interactions(HttpClient api, WebServiceClient soap, HttpServer screening,
                           BrokerComponent broker, DataSource db) {
}
