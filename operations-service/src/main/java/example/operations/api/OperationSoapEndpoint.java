package example.operations.api;

import java.math.BigDecimal;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import example.operations.processing.OperationRequested;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** SOAP entry point of the same intake: CreateOperationRequest in, CreateOperationResponse out. */
@Endpoint
public class OperationSoapEndpoint {

    static final String NS = "urn:example:operations";

    private final OperationIntake intake;

    public OperationSoapEndpoint(OperationIntake intake) {
        this.intake = intake;
    }

    @PayloadRoot(namespace = NS, localPart = "CreateOperationRequest")
    @ResponsePayload
    public Element create(@RequestPayload Element request) throws ParserConfigurationException {
        OperationRequest operation = new OperationRequest(text(request, "operationId"), text(request, "accountId"),
                new BigDecimal(text(request, "amount")), text(request, "currency"));
        OperationRequested accepted = intake.accept(operation, text(request, "correlationId"));

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document document = factory.newDocumentBuilder().newDocument();
        Element response = document.createElementNS(NS, "CreateOperationResponse");
        append(document, response, "operationId", accepted.operationId());
        append(document, response, "correlationId", accepted.correlationId());
        append(document, response, "status", "ACCEPTED");
        return response;
    }

    private static String text(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS(NS, name);
        return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
    }

    private static void append(Document document, Element parent, String name, String value) {
        Element child = document.createElementNS(NS, name);
        child.setTextContent(value);
        parent.appendChild(child);
    }
}
