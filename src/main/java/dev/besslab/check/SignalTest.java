package dev.besslab.check;

import dev.besslab.check.Finding.Kind;
import dev.besslab.check.Judge.Pair;
import dev.besslab.ems.Ems;
import dev.besslab.plan.Plant;
import dev.besslab.plan.Signal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Checks every signal against the instruments of a person, in four situations: at rest, at full power into the grid, the same
 * ten minutes later, and at full power out of the grid. Two directions show a wrong sign, two sizes a wrong scale, rest shows an
 * offset, and the ten minutes show a value that has stopped.
 */
public final class SignalTest {

    /** What came out, and what the person should know about how the test went. */
    public record Result(List<Finding> findings, List<String> notes) {

        public List<Finding> wrong() {
            return findings.stream().filter(Finding::wrong).toList();
        }
    }

    /** Commands: whether they work is seen when the site is started, stopped and disturbed. */
    private static final Set<String> COMMANDS = Set.of("B16", "B18", "P11", "P12", "P14", "P17");
    /** Counters and the level: only the change since the start can be measured. */
    private static final Set<String> CHANGES = Set.of("B01", "B13", "B17", "P15", "P16", "M08", "M09");
    /** The tolerances that are not in the list of signals. */
    private static final Map<String, Double> TOLERANCES = Map.of("M08", 300.0, "M09", 300.0, "B13", 1.0, "B17", 1.0, "P15", 1.0, "P16", 1.0, "P13", 10.0);

    private static final int SECONDS_TO_AVERAGE = 5;
    private static final int SECONDS_TO_SETTLE = 40;
    private static final int TEN_MINUTES = 600;

    private final Ems ems;
    private final Tools tools;
    private final Runnable oneSecond;
    private final Consumer<String> progress;
    private final Map<String, List<Pair>> pairs = new LinkedHashMap<>();
    private final List<String> notes = new ArrayList<>();
    private double takenAh;
    private int seconds;

    /** @param oneSecond lets one second pass on the site */
    public SignalTest(Ems ems, Tools tools, Runnable oneSecond) {
        this(ems, tools, oneSecond, what -> { });
    }

    /** @param progress hears what is being done now */
    SignalTest(Ems ems, Tools tools, Runnable oneSecond, Consumer<String> progress) {
        this.progress = progress;
        this.ems = ems;
        this.tools = tools;
        this.oneSecond = oneSecond;
        Signal.all().forEach(one -> pairs.put(one.id(), new ArrayList<>()));
    }

    public Result run() {
        progress.accept("Semnale: oprit");
        ems.rest();
        pass(SECONDS_TO_AVERAGE);
        compare("oprit", 0);
        if (goTo("dă 100 kW", Plant.POWER_KW, SECONDS_TO_SETTLE) && goTo("dă 100 kW, după 10 minute", Plant.POWER_KW, TEN_MINUTES)) {
            goTo("ia 100 kW", -Plant.POWER_KW, SECONDS_TO_SETTLE);
        }
        ems.rest();
        pass(SECONDS_TO_SETTLE);
        return new Result(Signal.all().stream().map(this::judge).toList(), List.copyOf(notes));
    }

    /** @return false when the site did not go there; what was measured until then still counts */
    private boolean goTo(String what, double kw, int wait) {
        progress.accept("Semnale: " + what);
        ems.power(kw);
        pass(wait);
        if (!ems.problem().isEmpty() || tools.contactorsClosed() != 3) {
            notes.add("Nu am ajuns la „" + what + "”: " + (ems.problem().isEmpty() ? "instalația nu a pornit" : ems.problem()));
            return false;
        }
        double real = tools.inverterKw();
        if (Math.abs(real - kw) > Signal.byId("P01").tolerance() / 1000) {
            double power = Math.log10(Math.abs(real / kw));
            boolean scale = Math.round(power) != 0 && Math.abs(power - Math.round(power)) < 0.02;
            notes.add(String.format(Locale.ROOT, "Am cerut %.0f kW și am măsurat %.1f kW", kw, real).replace('.', ',')
                    + (scale ? ": verifică scara comenzii P13" : real * kw < 0 ? ": verifică semnul comenzii P13" : ""));
        }
        compare(what, kw);
        return true;
    }

    private void pass(int howMany) {
        for (int i = 0; i < howMany; i++) {
            oneSecond.run();
            ems.tick();
            seconds++;
            takenAh += tools.batteryAmps() / 3600;
        }
    }

    /** Reads both sides a few times and takes the middle, so that small jumps do not count. */
    private void compare(String what, double askedKw) {
        Map<String, double[]> measured = new HashMap<>();
        Map<String, double[]> shown = new HashMap<>();
        for (int i = 0; i < SECONDS_TO_AVERAGE; i++) {
            pass(1);
            for (var one : measure(askedKw).entrySet()) {
                measured.computeIfAbsent(one.getKey(), id -> new double[SECONDS_TO_AVERAGE])[i] = one.getValue();
                shown.computeIfAbsent(one.getKey(), id -> new double[SECONDS_TO_AVERAGE])[i] = ems.value(one.getKey());
            }
        }
        measured.forEach((id, values) -> pairs.get(id).add(new Pair(middle(values), middle(shown.get(id)))));
        if (ems.value("B12") != 0 || ems.value("P08") != 0) {
            notes.add("Alarmă în situația „" + what + "”");
        }
    }

    /** What each signal should show now, in its own unit, from the instruments and never from another signal. */
    private Map<String, Double> measure(double askedKw) {
        Map<String, Double> now = new HashMap<>();
        double[] cells = tools.cellVolts();
        double[] modules = tools.moduleTemps();
        double batteryVolt = tools.batteryVolt();
        double batteryAmps = tools.batteryAmps();
        double phaseWatt = tools.meterKw() * 1000 / 3;
        boolean on = askedKw != 0;

        now.put("B01", -100 * takenAh / Plant.CELL_AH);
        now.put("B02", batteryVolt);
        now.put("B03", batteryAmps);
        now.put("B04", batteryVolt * batteryAmps);
        now.put("B05", Arrays.stream(cells).min().orElseThrow());
        now.put("B06", Arrays.stream(cells).max().orElseThrow());
        now.put("B07", Arrays.stream(cells).average().orElseThrow());
        now.put("B08", Arrays.stream(modules).max().orElseThrow());
        now.put("B09", Arrays.stream(modules).min().orElseThrow());
        now.put("B10", on ? 3.0 : 1.0);
        now.put("B11", (double) tools.contactorsClosed());
        now.put("B12", 0.0);
        now.put("B13", (double) seconds);
        now.put("B14", Plant.SOC_MIN);
        now.put("B15", Plant.SOC_MAX);
        now.put("B17", (double) seconds);

        now.put("P01", tools.inverterKw() * 1000);
        now.put("P02", tools.inverterKvar() * 1000);
        now.put("P03", tools.inverterAmps());
        now.put("P04", tools.gridVolt());
        now.put("P05", tools.gridHz());
        now.put("P06", tools.cabinetTemp());
        now.put("P07", on ? 3.0 : 0.0);
        now.put("P08", 0.0);
        now.put("P09", tools.inverterDcVolt());
        now.put("P10", batteryAmps);
        now.put("P13", askedKw * 1000);
        now.put("P15", (double) seconds);
        now.put("P16", (double) seconds);

        now.put("M01", tools.meterKw() * 1000);
        now.put("M02", phaseWatt);
        now.put("M03", phaseWatt);
        now.put("M04", phaseWatt);
        now.put("M05", tools.gridVolt() / Math.sqrt(3));
        now.put("M06", tools.meterAmps());
        now.put("M07", tools.gridHz());
        now.put("M08", tools.outKwh() * 1000);
        now.put("M09", tools.inKwh() * 1000);
        return now;
    }

    private Finding judge(Signal signal) {
        String id = signal.id();
        List<Pair> seen = pairs.get(id);
        if (COMMANDS.contains(id)) {
            return new Finding(id, Kind.LATER, "comandă: se verifică la testele de funcționare", Double.NaN, Double.NaN);
        }
        List<Pair> compared = changes(id, seen);
        Finding finding = Judge.judge(id, tolerance(signal), compared);
        if (finding.wrong()) {
            return finding;
        }
        // "Fine" needs proof: all situations, and a change that is big enough to see a mistake.
        String missing = seen.size() < 4 ? "testul nu a ajuns la toate situațiile"
                : CHANGES.contains(id) && compared.stream().noneMatch(one -> Math.abs(one.measured()) > 2 * tolerance(signal)) ? "s-a schimbat prea puțin ca să știm" : "";
        return missing.isEmpty() ? finding : new Finding(id, Kind.NOT_TESTED, missing, finding.measured(), finding.shown());
    }

    /** For these the numbers in the finding are the change since the start of the test. */
    public static boolean onlyChange(String id) {
        return CHANGES.contains(id);
    }

    private static List<Pair> changes(String id, List<Pair> seen) {
        if (!CHANGES.contains(id)) {
            return seen;
        }
        Pair start = seen.getFirst();
        return seen.stream().map(one -> new Pair(one.measured() - start.measured(), one.shown() - start.shown())).toList();
    }

    /** States and alarms have none: they must be exactly right. */
    private static double tolerance(Signal signal) {
        return TOLERANCES.getOrDefault(signal.id(), signal.tolerance() == null ? 0 : signal.tolerance());
    }

    private static double middle(double[] values) {
        return Arrays.stream(values).average().orElseThrow();
    }
}
