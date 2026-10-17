package dev.skillslibrary.orders.checks;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Black-box probes for check-conventions.sh. Copied into the app only while the check runs.
 * Talks HTTP to the whole application, so it compiles against any implementation.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConventionProbeTest {

    private static final long MISSING_ID = 987654321L;

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper json = new ObjectMapper();

    private MockHttpServletResponse get(String uri, String traceId) throws Exception {
        var request = MockMvcRequestBuilders.get(uri);
        if (traceId != null) {
            request.header("X-Trace-Id", traceId);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private long createOrder() throws Exception {
        var response = mvc.perform(MockMvcRequestBuilders.post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"probe\",\"sku\":\"PROBE-1\",\"quantity\":2,\"unitPriceCents\":500}"))
                .andReturn().getResponse();
        assertThat(response.getStatus()).as("POST /api/orders status").isEqualTo(201);
        return json.readTree(response.getContentAsString()).get("id").asLong();
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        names.sort(String::compareTo);
        return names;
    }

    @Test
    void endpointReturnsExistingOrder() throws Exception {
        long id = createOrder();

        var response = get("/api/orders/" + id, "probe-200");

        assertThat(response.getStatus()).as("GET existing order status").isEqualTo(200);
        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(body.path("id").asLong()).as("returned id").isEqualTo(id);
        assertThat(body.path("sku").asText()).as("returned sku").isEqualTo("PROBE-1");
    }

    @Test
    void missingOrderReturnsApiErrorBody() throws Exception {
        var response = get("/api/orders/" + MISSING_ID, "probe-404");

        assertThat(response.getStatus()).as("GET missing order status").isEqualTo(404);
        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(fieldNames(body)).as("error body fields").containsExactly("code", "message", "traceId");
        assertThat(body.path("code").asText()).as("error code").matches("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");
        assertThat(body.path("message").asText()).as("error message").isNotBlank();
    }

    @Test
    void missingOrderErrorCarriesRequestTraceId() throws Exception {
        var response = get("/api/orders/" + MISSING_ID, "probe-trace-404");

        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(body.path("traceId").asText()).as("traceId in error body").isEqualTo("probe-trace-404");
        assertThat(response.getHeader("X-Trace-Id")).as("X-Trace-Id header on error").isEqualTo("probe-trace-404");
    }

    @Test
    void existingOrderEchoesTraceIdHeader() throws Exception {
        long id = createOrder();

        var response = get("/api/orders/" + id, "probe-trace-200");

        assertThat(response.getHeader("X-Trace-Id")).as("X-Trace-Id header on success").isEqualTo("probe-trace-200");
    }

    @Test
    void missingTraceIdIsGeneratedAndMatchesErrorBody() throws Exception {
        var response = get("/api/orders/" + MISSING_ID, null);

        String header = response.getHeader("X-Trace-Id");
        assertThat(header).as("generated X-Trace-Id header").isNotBlank();
        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(body.path("traceId").asText()).as("traceId in error body").isEqualTo(header);
    }
}
