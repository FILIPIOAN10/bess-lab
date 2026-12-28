package dev.besslab.page;

import dev.besslab.check.Commissioning;
import dev.besslab.check.Finding;
import dev.besslab.plan.Json;
import dev.besslab.score.HiddenCase;
import dev.besslab.score.Marker;
import dev.besslab.sim.Site;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** One commissioning that somebody watches on the page. What is hidden stays hidden until they ask. */
final class Run {

    /** One point of the drawing, every half a minute of simulated time. */
    record Point(double hours, double kw, double soc) implements Json.Fields {
        @Override
        public Map<String, Object> fields() {
            return Map.of("hours", hours, "kw", kw, "soc", soc);
        }
    }

    /** What the test program began to do, and when. */
    record Step(String text, double hours) implements Json.Fields {
        @Override
        public Map<String, Object> fields() {
            return Map.of("text", text, "hours", hours);
        }
    }

    /** Lets the test program work, over the network or without it. */
    interface Examiner {
        Commissioning.Report examine(Consumer<Site> watch, Consumer<String> progress) throws Exception;
    }

    private static final int SECONDS_BETWEEN_POINTS = 30;

    private final HiddenCase secret;
    private final List<Point> points = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private Map<String, Object> now = Map.of();
    private int seconds;
    private Commissioning.Report report;
    private String failure;
    private boolean revealed;

    Run(HiddenCase secret) {
        this.secret = secret;
    }

    void start() {
        Thread.ofPlatform().daemon().name("commissioning").start(() -> work(secret::examine));
    }

    /** Comes back when the test program has finished. */
    void work(Examiner examiner) {
        try {
            Commissioning.Report done = examiner.examine(this::watch, this::step);
            synchronized (this) {
                report = done;
            }
        } catch (Exception e) {
            synchronized (this) {
                failure = "Testul s-a oprit: " + e.getClass().getSimpleName();
            }
        }
    }

    private synchronized void watch(Site site) {
        double kw = site.cabinet().gridKw();
        double soc = site.cabinet().battery().soc();
        now = look(site, seconds);
        if (seconds++ % SECONDS_BETWEEN_POINTS == 0) {
            points.add(new Point(Math.round(seconds / 3.6) / 1000.0, Math.round(kw * 10) / 10.0, Math.round(soc * 10) / 10.0));
        }
    }

    /** What the diagram shows. */
    static Map<String, Object> look(Site site, int seconds) {
        return Map.of("inverterKw", site.cabinet().gridKw(), "meterKw", site.meterKw(), "soc", site.cabinet().battery().soc(), "inverter", site.inverter().state().name(),
                "closed", site.cabinet().bms().closed(), "gridVolt", site.gridVolt(), "batteryVolt", site.cabinet().battery().volt(),
                "celsius", site.cabinet().battery().hottest(), "hours", seconds / 3600.0);
    }

    static List<Map<String, String>> problems(List<Commissioning.Problem> problems) {
        return problems.stream().map(one -> Map.of("where", one.where(), "kind", one.kind(), "text", Report.describe(one))).toList();
    }

    private synchronized void step(String what) {
        steps.add(new Step(what, seconds / 3600.0));
    }

    synchronized boolean finished() {
        return report != null || failure != null;
    }

    synchronized Commissioning.Report report() {
        return report;
    }

    /** Opens the answer, but only when the test program has finished. */
    synchronized void reveal() {
        revealed = finished();
    }

    /** What the page may know now. */
    synchronized Map<String, Object> state(Map<String, Choice> choices) {
        Map<String, Object> state = new TreeMap<>(Map.of("now", now, "points", List.copyOf(points), "steps", List.copyOf(steps), "finished", finished()));
        if (failure != null) {
            state.put("failure", failure);
        }
        if (report != null) {
            state.put("problems", problems(report.problems()));
            state.put("checks", report.checks().stream().map(one -> Map.of("id", one.id(), "name", one.name(), "status", one.status().name(), "expected", one.expected(), "measured", one.measured())).toList());
            state.put("signals", report.signals().findings().stream().collect(Collectors.groupingBy(one -> one.kind() == Finding.Kind.OK ? "OK"
                    : one.wrong() ? "WRONG" : "OTHER", Collectors.counting())));
        }
        if (revealed) {
            Choice hidden = choices.get(secret.id());
            state.put("secret", Map.of("id", secret.id(), "name", hidden.name(), "cause", hidden.cause(), "mark", report == null ? "" : Marker.mark(secret.id(), report.problems()).mark().name()));
        }
        return state;
    }
}
