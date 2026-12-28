package dev.besslab.page;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.besslab.modbus.Ports;
import dev.besslab.score.HiddenCase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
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
        for (int i = 0; i < 1500 && !state.get("finished").asBoolean(); i++) {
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

    @Test
    void somebodyDrivesTheBatteryAndPressesTheRedButton() throws Exception {
        assertThat(post("/condu/putere?50", true).statusCode()).as("nothing to drive yet").isEqualTo(404);
        assertThat(post("/condu/start?D01", true).statusCode()).isEqualTo(200);
        assertThat(post("/condu/putere?500", true).statusCode()).as("more than the site can").isEqualTo(400);
        assertThat(post("/condu/putere?NaN", true).statusCode()).isEqualTo(400);
        assertThat(post("/condu/putere?50", false).statusCode()).isEqualTo(403);

        assertThat(post("/condu/putere?50", true).statusCode()).isEqualTo(200);
        JsonNode state = drive(one -> one.at("/now/meterKw").asDouble() > 40);
        assertThat(state.at("/shown/meterKw/shown").asDouble()).as("the meter that counts backwards").isLessThan(-40);
        assertThat(state.has("secret")).isFalse();

        post("/condu/buton", true);
        state = drive(one -> one.get("pressed").asBoolean() && !one.at("/now/closed").asBoolean());
        assertThat(state.at("/now/inverterKw").asDouble()).isZero();
        assertThat(state.at("/now/gridVolt").asDouble()).isZero();

        post("/condu/rearmeaza", true);
        post("/condu/putere?-50", true);
        drive(one -> one.at("/now/meterKw").asDouble() < -40);

        post("/condu/calculator", true);
        drive(one -> !one.get("computer").asBoolean() && one.at("/now/inverterKw").asDouble() == 0);

        post("/condu/arata", true);
        assertThat(drive(one -> one.has("secret")).at("/secret/id").asText()).isEqualTo("D01");
    }

    @Test
    void theExamOpensTheAnswersOnlyAtTheEnd() throws Exception {
        Map<String, Choice> choices = Map.of("D01", new Choice("", "Fault", ""), "S01", new Choice("", "Healthy", ""));
        ExamRun exam = new ExamRun(List.of(new HiddenCase("D01", Double.NaN, 1), new HiddenCase("S01", Double.NaN, 2)));
        exam.start();
        for (int i = 0; i < 1500 && !exam.finished(); i++) {
            Map<String, Object> state = exam.state(choices);
            if (state.get("finished").equals(false)) {
                assertThat(state.toString()).as("nobody hears what is hidden").doesNotContain("D01", "Fault", "mark");
            }
            Thread.sleep(200);
        }
        assertThat(exam.state(choices).toString()).contains("mark=FOUND").contains("mark=CLEAN");
    }

    /** Looks at the site that is driven until it is as wished. */
    private JsonNode drive(Predicate<JsonNode> wished) throws Exception {
        JsonNode state = null;
        for (int i = 0; i < 300; i++) {
            state = new ObjectMapper().readTree(get("/condu").body());
            if (state.has("pressed") && state.at("/now/inverter").isTextual() && wished.test(state)) {
                return state;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("It never came: " + state.get("now") + state.get("note"));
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
