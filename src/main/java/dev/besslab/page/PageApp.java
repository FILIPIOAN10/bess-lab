package dev.besslab.page;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.besslab.plan.Table;
import dev.besslab.score.Exam;
import dev.besslab.score.HiddenCase;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;

/** The page: choose what is hidden, watch the commissioning, read the result. Only for this computer. */
public final class PageApp implements AutoCloseable {

    public static final int PORT = 8096;
    private static final String SURPRISE = "surpriza";
    private static final String HEALTHY = "S00";

    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, Choice> choices = new LinkedHashMap<>();
    private final HttpServer server;
    private final Random random = new Random();
    private Run run;
    private Drive drive;
    private ExamRun exam;

    PageApp(int port) throws IOException {
        choices.put(HEALTHY, new Choice("", "Nimic: instalația este sănătoasă", ""));
        Table.read("answers/healthy.csv").forEach(row -> choices.put(row.get("id"), new Choice("Sănătoase", row.get("name"), row.get("why"))));
        Table.read("answers/defects.csv").forEach(row -> choices.put(row.get("id"), new Choice(row.get("group"), row.get("name"), row.get("cause"))));
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::answer);
        server.start();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? PORT : Integer.parseInt(args[0]);
        new PageApp(port);
        System.out.println("Deschide http://localhost:" + port + "  (oprire: Ctrl+C)");
    }

    private void answer(HttpExchange exchange) throws IOException {
        try (exchange) {
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (host == null || !host.matches("(localhost|127\\.0\\.0\\.1)(:\\d+)?")) {
                send(exchange, 403, "text/plain", "Only for this computer");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            if (exchange.getRequestMethod().equals("POST")) {
                // Another web page cannot send this header without asking first, and nobody answers yes.
                if (exchange.getRequestHeaders().getFirst("X-Bess-Lab") == null) {
                    send(exchange, 403, "text/plain", "Only from the page itself");
                } else if (path.equals("/start")) {
                    start(exchange);
                } else if (path.equals("/arata") && current() != null) {
                    current().reveal();
                    state(exchange);
                } else if (path.equals("/examen/start")) {
                    startExam(exchange);
                } else if (path.equals("/condu/start")) {
                    startDrive(exchange);
                } else if (path.startsWith("/condu/") && driving() != null) {
                    if (driving().order(path.substring(7), exchange.getRequestURI().getQuery())) {
                        send(exchange, 200, "application/json", "{}");
                    } else {
                        send(exchange, 400, "text/plain", "No such order");
                    }
                } else {
                    send(exchange, 404, "text/plain", "Nothing here");
                }
                return;
            }
            switch (path) {
                case "/" -> page(exchange);
                case "/alegeri" -> send(exchange, 200, "application/json", json.writeValueAsString(choices));
                case "/stare" -> state(exchange);
                case "/condu" -> send(exchange, 200, "application/json", json.writeValueAsString(driving() == null ? Map.of() : driving().state(choices)));
                case "/examen" -> send(exchange, 200, "application/json", json.writeValueAsString(exam() == null ? Map.of() : exam().state(choices)));
                case "/raport.pdf" -> report(exchange);
                default -> send(exchange, 404, "text/plain", "Nothing here");
            }
        }
    }

    private void start(HttpExchange exchange) throws IOException {
        HiddenCase secret = chosen(exchange);
        if (secret != null && free(exchange)) {
            synchronized (this) {
                run = new Run(secret);
                run.start();
            }
            send(exchange, 200, "application/json", "{}");
        }
    }

    private void startDrive(HttpExchange exchange) throws IOException {
        HiddenCase secret = chosen(exchange);
        if (secret != null && free(exchange)) {
            synchronized (this) {
                drive = new Drive(secret);
                drive.start();
            }
            send(exchange, 200, "application/json", "{}");
        }
    }

    private void startExam(HttpExchange exchange) throws IOException {
        if (free(exchange)) {
            synchronized (this) {
                exam = new ExamRun(Exam.cases());
                exam.start();
            }
            send(exchange, 200, "application/json", "{}");
        }
    }

    /** What somebody wants to hide, or nothing after a wrong wish. */
    private HiddenCase chosen(HttpExchange exchange) throws IOException {
        String wish = String.valueOf(exchange.getRequestURI().getQuery());
        List<String> ids = choices.keySet().stream().filter(id -> id.startsWith("D") || id.equals(HEALTHY)).toList();
        String id = wish.equals(SURPRISE) ? ids.get(random.nextInt(ids.size())) : wish;
        if (!ids.contains(id)) {
            send(exchange, 400, "text/plain", "No such choice");
            return null;
        }
        return new HiddenCase(id, Double.NaN, random.nextInt(1_000_000));
    }

    /** A test is not disturbed. A site that somebody drives by hand makes room. */
    private boolean free(HttpExchange exchange) throws IOException {
        synchronized (this) {
            if ((run == null || run.finished()) && (exam == null || exam.finished())) {
                if (drive != null) {
                    drive.close();
                }
                return true;
            }
        }
        send(exchange, 409, "text/plain", "One is still running");
        return false;
    }

    private void state(HttpExchange exchange) throws IOException {
        send(exchange, 200, "application/json", json.writeValueAsString(current() == null ? Map.of() : current().state(choices)));
    }

    private void report(HttpExchange exchange) throws IOException {
        if (current() == null || current().report() == null) {
            send(exchange, 404, "text/plain", "No report yet");
            return;
        }
        exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"raport-de-probe.pdf\"");
        send(exchange, 200, "application/pdf", Report.pdf(current().report(), LocalDate.now()));
    }

    private void page(HttpExchange exchange) throws IOException {
        try (InputStream page = PageApp.class.getResourceAsStream("/page.html")) {
            exchange.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; img-src data:; frame-ancestors 'none'");
            send(exchange, 200, "text/html", page.readAllBytes());
        }
    }

    private synchronized Drive driving() {
        return drive == null || drive.closed() ? null : drive;
    }

    private synchronized ExamRun exam() {
        return exam;
    }

    private synchronized Run current() {
        return run;
    }

    private static void send(HttpExchange exchange, int status, String type, String text) throws IOException {
        send(exchange, status, type, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type.equals("application/pdf") ? type : type + "; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    @Override
    public void close() {
        server.stop(0);
        if (driving() != null) {
            driving().close();
        }
    }
}
