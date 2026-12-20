package example.tpv.components;

import javax.sql.DataSource;

import org.citrusframework.http.client.HttpClient;
import org.citrusframework.http.client.HttpClientBuilder;
import org.citrusframework.http.server.HttpServer;
import org.citrusframework.http.server.HttpServerBuilder;
import org.citrusframework.ws.client.WebServiceClient;
import org.citrusframework.ws.client.WebServiceClientBuilder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ws.soap.saaj.SaajSoapMessageFactory;

/** Connection logic lives here once; tests and steps never open a connection themselves. */
@Configuration
public class InteractionComponents {

    @Bean
    public HttpClient operationsApi() {
        return new HttpClientBuilder()
                .requestUrl("http://localhost:8080")
                .timeout(10_000L)
                .build();
    }

    @Bean
    public SaajSoapMessageFactory messageFactory() {
        return new SaajSoapMessageFactory();
    }

    @Bean
    public WebServiceClient operationsSoap(SaajSoapMessageFactory messageFactory) {
        return new WebServiceClientBuilder()
                .defaultUri("http://localhost:8080/services")
                .messageFactory(messageFactory)
                .timeout(10_000L)
                .build();
    }

    /** Plays the screening service that the system under test calls; reachable on the loopback interface only. */
    @Bean
    public HttpServer screeningStub() {
        Server jetty = new Server();
        ServerConnector loopback = new ServerConnector(jetty);
        loopback.setHost("127.0.0.1");
        loopback.setPort(8090);
        return new HttpServerBuilder().connector(loopback).timeout(10_000L).autoStart(true).build();
    }

    @Bean
    public DataSource operationsDb() {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setURL("jdbc:postgresql://localhost:5432/operations");
        dataSource.setUser("operations");
        dataSource.setPassword("operations");
        dataSource.setConnectTimeout(5);    // seconds
        dataSource.setSocketTimeout(15);    // seconds: bounds every query
        return dataSource;
    }

    /** -Dtpv.broker=jms swaps the broker component; scenarios and steps stay as they are. */
    @Bean
    public BrokerComponent broker() {
        return "jms".equals(System.getProperty("tpv.broker", "kafka"))
                ? new JmsBrokerComponent("tcp://localhost:61616", "artemis", "artemis")
                : new KafkaBrokerComponent("localhost:9092");
    }

    @Bean
    public Interactions interactions(HttpClient operationsApi, WebServiceClient operationsSoap,
                                     HttpServer screeningStub, BrokerComponent broker, DataSource operationsDb) {
        return new Interactions(operationsApi, operationsSoap, screeningStub, broker, operationsDb);
    }
}
