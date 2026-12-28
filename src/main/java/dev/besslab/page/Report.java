package dev.besslab.page;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import dev.besslab.check.Check;
import dev.besslab.check.Commissioning;
import dev.besslab.check.Finding;
import dev.besslab.check.SignalTest;
import dev.besslab.plan.Plant;
import dev.besslab.plan.Signal;
import dev.besslab.plan.Words;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;

/** The report of one commissioning, as a PDF. First the answer, then the problems, and the full lists at the end. */
public final class Report {

    private static final String STYLE = """
            @page { size: A4; margin: 18mm 16mm; @bottom-left { content: "BESS-Lab, simulare. Nu este un document oficial."; font: 8pt Text; color: #666 }
                    @bottom-right { content: counter(page) " / " counter(pages); font: 8pt Text; color: #666 } }
            body { font: 9.5pt/1.4 Text, sans-serif; color: #191919 }
            h1 { font: 20pt Text, sans-serif; margin: 0 0 2mm } h2 { font: 13pt Text, sans-serif; margin: 7mm 0 2mm; page-break-after: avoid }
            p { margin: 0 0 2mm } .quiet { color: #666 }
            .answer { border-left: 4pt solid #1a7f37; padding: 2mm 4mm; margin: 5mm 0; font-size: 13pt } .answer.bad { border-color: #c62828 }
            table { width: 100%; border-collapse: collapse; -fs-table-paginate: paginate } tr { page-break-inside: avoid }
            th { font-weight: normal; color: #666; text-align: left; border-bottom: 1pt solid #999 }
            th, td { padding: 1.2mm 4mm 1.2mm 0; vertical-align: top } td { border-bottom: 0.5pt solid #ddd }
            .number { text-align: right; white-space: nowrap } .bad { color: #c62828 }
            """;

    private Report() {}

    static byte[] pdf(Commissioning.Report report, LocalDate day) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new PdfRendererBuilder().useFastMode().withHtmlContent(html(report, day), null)
                .useFont(() -> PDDocument.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf"), "Text")
                .toStream(out).run();
        return out.toByteArray();
    }

    static String html(Commissioning.Report report, LocalDate day) {
        return html(report, day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Words.ROMANIAN)));
    }

    static String html(Commissioning.Report report, String day) {
        List<Commissioning.Problem> problems = report.problems();
        long notTested = report.checks().stream().filter(one -> one.status() == Check.Status.NOT_TESTED).count()
                + report.signals().findings().stream().filter(one -> one.kind() == Finding.Kind.NOT_TESTED).count();
        StringBuilder text = new StringBuilder("<html lang=\"ro\"><head><title>Raport de probe BESS-Lab</title><style>").append(STYLE).append("</style></head><body>");
        text.append("<h1>Raport de probe</h1><p class=\"quiet\">Baterie simulată de %.0f kW / %.0f kWh · %s</p>".formatted(Plant.POWER_KW, Plant.usableKwh(), day));
        boolean good = problems.isEmpty() && notTested == 0;
        text.append("<div class=\"answer%s\">%s</div>".formatted(good ? "" : " bad",
                good ? "Trece: nicio problemă găsită." : problems.isEmpty() ? "Nu se poate spune: unele verificări nu s-au putut face." : "Nu trece: de reparat înainte de punerea în funcțiune."));

        if (!problems.isEmpty()) {
            text.append("<h2>Ce este de reparat</h2><table><thead><tr><th>Unde</th><th>Problema</th></tr></thead><tbody>");
            problems.forEach(one -> text.append(row(one.where(), describe(one))));
            text.append("</tbody></table>");
        }
        if (!report.signals().notes().isEmpty()) {
            text.append("<h2>Observații</h2>");
            report.signals().notes().stream().distinct().forEach(note -> text.append("<p>").append(safe(note)).append("</p>"));
        }

        text.append("<h2>Testele de funcționare</h2><table><thead><tr><th>Test</th><th>Ce trebuie</th><th>Ce am măsurat</th><th>Rezultat</th></tr></thead><tbody>");
        for (Check one : report.checks()) {
            text.append("<tr><td>%s %s</td><td>%s</td><td>%s</td><td%s>%s</td></tr>".formatted(one.id(), safe(one.name()), safe(one.expected()), safe(one.measured()),
                    one.status() == Check.Status.PASSED ? "" : " class=\"bad\"", one.status().romanian));
        }
        text.append("</tbody></table><h2>Semnalele</h2><p class=\"quiet\">Valorile sunt din momentul în care diferența a fost cea mai mare.</p>"
                + "<table><thead><tr><th>Semnal</th><th>Ce este</th><th class=\"number\">Măsurat</th><th class=\"number\">Arătat</th><th>Rezultat</th></tr></thead><tbody>");
        for (Finding one : report.signals().findings()) {
            text.append("<tr><td>%s</td><td>%s</td><td class=\"number\">%s</td><td class=\"number\">%s</td><td%s>%s</td></tr>".formatted(one.signal(),
                    safe(Signal.byId(one.signal()).meaning() + (SignalTest.onlyChange(one.signal()) ? " (schimbarea de la început)" : "")), number(one, one.measured()), number(one, one.shown()),
                    one.wrong() || one.kind() == Finding.Kind.NOT_TESTED ? " class=\"bad\"" : "", one.kind() == Finding.Kind.LATER ? "comandă, vezi T01–T10" : one.kind().romanian));
        }
        return text.append("</tbody></table><h2>Ce nu a fost testat</h2><p>Izolația, legarea la pământ, protecțiile, scurtcircuitul, cerințele rețelei și a doua linie de apărare a bateriei. "
                + "Toleranțele sunt alese pentru simulare; pe un proiect real vin din contract și din fișele aparatelor.</p></body></html>").toString();
    }

    /** A problem in words, also for somebody who does not know the numbers of the signals. */
    static String describe(Commissioning.Problem problem) {
        return problem.kind().isEmpty() ? problem.text() : Signal.byId(problem.where()).meaning() + ": " + problem.text();
    }

    private static String row(String... cells) {
        StringBuilder row = new StringBuilder("<tr>");
        for (String cell : cells) {
            row.append("<td>").append(safe(cell)).append("</td>");
        }
        return row.append("</tr>").toString();
    }

    private static String safe(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String number(Finding finding, double value) {
        if (Double.isNaN(value)) {
            return "–";
        }
        String unit = Signal.byId(finding.signal()).unit();
        double size = Math.abs(value);
        String format = unit.isEmpty() || size >= 1000 ? "%,.0f" : size < 10 ? "%.2f" : "%.1f";
        return String.format(Words.ROMANIAN, format, value).replace('.', ' ').replaceAll("^-(0(,0+)?)$", "$1") + (unit.isEmpty() ? "" : " " + unit);
    }
}
