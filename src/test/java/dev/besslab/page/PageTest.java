package dev.besslab.page;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.besslab.modbus.Ports;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PageTest {

    private final HttpClient client = HttpClient.newHttpClient();
    private int port;
    private PageApp page;

    @BeforeEach
    void open() throws Exception {
        port = Ports.free();
        page = new PageApp(port);
    }

    @AfterEach
    void close() {
        page.close();
    }

    @Test
    void oneCommissioningFromTheButtonToThePdf() throws Exception {
        assertThat(post("/start?D01", true).statusCode()).isEqualTo(200);
        assertThat(post("/start?D02", true).statusCode()).as("one at a time").isEqualTo(409);
        assertThat(get("/raport.pdf").statusCode()).as("not ready").isEqualTo(404);
        post("/arata", true);

        JsonNode state = new ObjectMapper().readTree(get("/stare").body());
        for (int i = 0; i < 600 && !state.get("finished").asBoolean(); i++) {
            assertThat(state.has("secret")).as("the answer stays hidden while the test works").isFalse();
            Thread.sleep(200);
            state = new ObjectMapper().readTree(get("/stare").body());
        }
        assertThat(state.get("finished").asBoolean()).isTrue();
        assertThat(state.has("secret")).as("and also after it, until somebody asks").isFalse();
        assertThat(state.get("problems").findValuesAsText("where")).contains("M01");
        assertThat(state.get("checks")).hasSize(16);
        assertThat(state.get("points").size()).isGreaterThan(300);

        JsonNode secret = new ObjectMapper().readTree(post("/arata", true).body()).get("secret");
        assertThat(secret.get("name").asText()).isEqualTo("Contorul măsoară invers");
        assertThat(secret.get("mark").asText()).isEqualTo("FOUND");

        HttpResponse<byte[]> pdf = get("/raport.pdf");
        assertThat(pdf.headers().firstValue("Content-Type")).contains("application/pdf");
        try (PDDocument document = Loader.loadPDF(pdf.body())) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Raport de probe").contains("Nu trece").contains("arată plus în loc de minus").contains("funcționare");
            assertThat(text).as("the report says what was found, not what was hidden").doesNotContain("Contorul măsoară invers");
        }
    }

    @Test
    void onlyThePageItselfCanStartSomething() throws Exception {
        assertThat(post("/start?D01", false).statusCode()).isEqualTo(403);
        assertThat(post("/start?D99", true).statusCode()).isEqualTo(400);
        assertThat(new String(get("/stare").body(), "UTF-8")).isEqualTo("{}");
        assertThat(get("/answers/key.csv").statusCode()).isEqualTo(404);
        assertThat(new String(get("/").body(), "UTF-8")).contains("Proba unei baterii simulate");
    }

    private HttpResponse<byte[]> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpResponse<byte[]> post(String path, boolean fromThePage) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).POST(HttpRequest.BodyPublishers.noBody());
        return client.send((fromThePage ? request.header("X-Bess-Lab", "1") : request).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
