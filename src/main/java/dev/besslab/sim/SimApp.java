package dev.besslab.sim;

import dev.besslab.plan.Plant;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** Discharges and charges the battery once, prints the result and draws it into docs/ciclu.svg. */
public final class SimApp {

    private record Moment(double hours, double kw, double soc, double weakestCell, double hottest) {}

    /** One small chart. {@code labels} are the hours at which the value is written next to the line. */
    private record Panel(String title, String unit, double low, double high, double middle, ToDoubleFunction<Moment> value, String format, double[] labels) {}

    private static final int LEFT = 70;
    private static final int WIDTH = 860;
    private static final int HEIGHT = 120;
    private static final int GAP = 62;

    private SimApp() {}

    public static void main(String[] args) throws IOException {
        List<Moment> moments = new ArrayList<>();
        Cabinet cabinet = new Cabinet(new Battery(Plant.SOC_MAX, 25), 25);
        phase(cabinet, 0, 600, moments);
        double emptyAfter = phase(cabinet, Plant.POWER_KW, 4 * 3600, moments);
        double hot = cabinet.battery().hottest();
        phase(cabinet, 0, 1800, moments);
        double fullAfter = phase(cabinet, -Plant.POWER_KW, 4 * 3600, moments);
        phase(cabinet, 0, 1800, moments);

        System.out.printf(Locale.ROOT, "Descarcare: %.1f kWh in %.2f ore, cel mai cald modul %.1f grade C%nIncarcare:  %.1f kWh in %.2f ore%nRandament la invertor: %.1f%%%n",
                cabinet.outKwh(), emptyAfter, hot, cabinet.inKwh(), fullAfter, 100 * cabinet.outKwh() / cabinet.inKwh());
        double end = cabinet.hours();
        double chargeStart = 600 / 3600.0 + emptyAfter + 0.5;
        Path file = Path.of("docs/ciclu.svg");
        Files.writeString(file, draw(moments, end, List.of(
                new Panel("Puterea la invertor", "kW", -100, 100, 0, Moment::kw, "%.0f", new double[] {1, chargeStart + 1}),
                new Panel("Cât de plină este", "%", 0, 100, 50, Moment::soc, "%.0f", new double[] {0.05, chargeStart - 0.2, end - 0.05}),
                new Panel("Cea mai slabă celulă", "V", 2.8, 3.6, 3.2, Moment::weakestCell, "%.2f", new double[] {1, chargeStart - 0.52, chargeStart + 1}),
                new Panel("Cel mai cald modul", "°C", 24, 30, 27, Moment::hottest, "%.1f", new double[] {0.05, chargeStart - 0.5, end - 0.6}))));
        System.out.println("Desen: " + file);
    }

    /** Runs until the time is over or the guard says stop. Gives back the hours. */
    private static double phase(Cabinet cabinet, double kw, int seconds, List<Moment> moments) {
        double start = cabinet.hours();
        for (int second = 0; second < seconds; second++) {
            cabinet.step(kw, 1);
            if (kw != 0 && cabinet.gridKw() == 0) {
                break;
            }
            if (second % 30 == 0) {
                Battery battery = cabinet.battery();
                moments.add(new Moment(cabinet.hours(), cabinet.gridKw(), battery.soc(), battery.cellVoltMin(), battery.hottest()));
            }
        }
        return cabinet.hours() - start;
    }

    private static String draw(List<Moment> moments, double end, List<Panel> panels) {
        int height = 80 + panels.size() * (HEIGHT + GAP);
        StringBuilder svg = new StringBuilder("""
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1000 %d" font-family="Segoe UI, Arial, sans-serif" font-size="14" fill="#191919">
                <title>O descărcare și o încărcare completă, simulate</title>
                <rect width="1000" height="%d" fill="#ffffff"/>
                <text x="20" y="32" font-size="19" font-weight="600">O descărcare și o încărcare completă, la 100 kW (simulare)</text>
                """.formatted(height, height));
        int top = 78;
        for (Panel panel : panels) {
            svg.append("<text x=\"%d\" y=\"%d\" font-weight=\"600\">%s, %s</text>\n".formatted(20, top - 12, panel.title(), panel.unit()));
            for (double mark : new double[] {panel.high(), panel.middle(), panel.low()}) {
                double y = y(panel, mark, top);
                svg.append(String.format(Locale.ROOT, "<line x1=\"%d\" x2=\"%d\" y1=\"%.1f\" y2=\"%.1f\" stroke=\"#e7e7e7\"/><text x=\"%d\" y=\"%.1f\" text-anchor=\"end\" fill=\"#666666\" font-size=\"12\">%s</text>%n",
                        LEFT, LEFT + WIDTH, y, y, LEFT - 8, y + 4, number(mark == Math.rint(mark) ? "%.0f" : "%.1f", mark)));
            }
            StringBuilder line = new StringBuilder();
            moments.forEach(one -> line.append(String.format(Locale.ROOT, "%.1f,%.1f ", x(one.hours(), end), y(panel, panel.value().applyAsDouble(one), 0))));
            svg.append("<polyline transform=\"translate(0 ").append(top).append(")\" points=\"").append(line.toString().strip())
                    .append("\" fill=\"none\" stroke=\"#257de0\" stroke-width=\"2\" stroke-linejoin=\"round\"/>\n");
            for (double hours : panel.labels()) {
                Moment near = moments.stream().min((a, b) -> Double.compare(Math.abs(a.hours() - hours), Math.abs(b.hours() - hours))).orElseThrow();
                double value = panel.value().applyAsDouble(near);
                double y = y(panel, value, top);
                boolean below = (value - panel.low()) / (panel.high() - panel.low()) > 0.25;
                svg.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"4\" fill=\"#257de0\" stroke=\"#ffffff\" stroke-width=\"2\"/><text x=\"%.1f\" y=\"%.1f\" text-anchor=\"middle\">%s</text>%n",
                        x(near.hours(), end), y, x(near.hours(), end), below ? y + 21 : y - 11, number(panel.format(), value)));
            }
            top += HEIGHT + GAP;
        }
        for (int hour = 0; hour <= end; hour++) {
            svg.append(String.format(Locale.ROOT, "<text x=\"%.1f\" y=\"%d\" text-anchor=\"middle\" fill=\"#666666\" font-size=\"12\">%s</text>%n", x(hour, end), top - GAP + 24,
                    hour == 1 ? "1 oră" : hour + " ore"));
        }
        return svg.append("</svg>\n").toString().replace("\r\n", "\n");
    }

    private static double x(double hours, double end) {
        return LEFT + hours / end * WIDTH;
    }

    private static double y(Panel panel, double value, int top) {
        return top + (panel.high() - value) / (panel.high() - panel.low()) * HEIGHT;
    }

    private static String number(String format, double value) {
        return String.format(Locale.ROOT, format, value).replace('.', ',').replace("-", "−");
    }
}
