package dev.besslab.check;

import com.digitalpetri.modbus.exceptions.ModbusException;
import dev.besslab.check.Check.Status;
import dev.besslab.ems.Ems;
import dev.besslab.plan.Plant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Does the site do what it must? The EMS gives the commands, and the instruments of a person say what really happened. The order
 * is that of a real commissioning: first small and safe, then the red button, and the full charge and discharge last.
 */
public final class FunctionTest {

    /** Every test, so that one that could not run is still in the report. */
    private static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        String[] names = {"Pornire cu preîncărcare", "Trepte de putere", "Rampă", "Oprire în ordine", "Cerere prea mare", "EMS-ul tace", "Buton roșu: puterea",
                "Buton roșu: tensiunea", "Buton roșu: alarma", "Nu repornește singur", "Limita de sus", "Limita de jos", "Capacitate", "Încălzire",
                "Legături de curent continuu", "Randament"};
        for (int i = 0; i < names.length; i++) {
            NAMES.put("T%02d".formatted(i + 1), names[i]);
        }
    }

    private static final double NO_POWER_KW = 1;
    private static final double POWER_TOLERANCE_KW = 1;
    private static final double RAMP_KW_PER_SECOND = 20;
    private static final int ALL_ON = 3;
    private static final int START_SECONDS = 35;
    private static final int SILENCE_SECONDS = 15;
    private static final double SAFE_VOLT = 60;
    private static final double ENERGY_TOLERANCE_KWH = 3;
    private static final double EFFICIENCY_TOLERANCE = 1.5;
    /** Here the tester stops by hand, before the second line of defence of the battery has to. */
    private static final double BEYOND_LEVEL = 0.5;
    private static final double DANGER_CELL_LOW = 2.70;
    private static final double DANGER_CELL_HIGH = 3.62;
    private static final int LONGEST_HOURS = 4;

    private final Ems ems;
    private final Tools tools;
    private final Hands hands;
    private final Runnable oneSecond;
    private final Consumer<String> progress;
    private final Map<String, Check> done = new LinkedHashMap<>();
    /** Counted from the instruments since the last start of a full charge or discharge. */
    private double batteryKwh;
    private double inverterKwh;
    private double lastKw;
    private double steepest;
    private double highest;

    /** @param oneSecond lets one second pass on the site */
    public FunctionTest(Ems ems, Tools tools, Hands hands, Runnable oneSecond) {
        this(ems, tools, hands, oneSecond, what -> { });
    }

    /** @param progress hears what is being done now */
    FunctionTest(Ems ems, Tools tools, Hands hands, Runnable oneSecond, Consumer<String> progress) {
        this.progress = progress;
        this.ems = ems;
        this.tools = tools;
        this.hands = hands;
        this.oneSecond = oneSecond;
    }

    public List<Check> run() {
        ems.rest();
        pass(START_SECONDS);
        if (start()) {
            steps();
            stop();
            tooMuch();
            silence();
            redButton();
            fullCycle();
        }
        rest();
        return NAMES.entrySet().stream().map(one -> done.getOrDefault(one.getKey(),
                new Check(one.getKey(), one.getValue(), Status.NOT_TESTED, "", "", "un pas dinainte nu a mers"))).toList();
    }

    private boolean start() {
        progress.accept(NAMES.get("T01"));
        ems.power(25);
        List<Integer> contactors = new ArrayList<>();
        double difference = Double.NaN;
        int seconds = 0;
        while (seconds < START_SECONDS && Math.abs(tools.inverterKw() - 25) > POWER_TOLERANCE_KW) {
            double before = tools.batteryVolt() - tools.inverterDcVolt();
            pass(1);
            seconds++;
            int now = tools.contactorsClosed();
            if (now != 0 && (contactors.isEmpty() || contactors.getLast() != now)) {
                contactors.add(now);
                if ((now & 1) == 1) {
                    difference = before;
                }
            }
        }
        boolean on = tools.contactorsClosed() == ALL_ON && Math.abs(tools.inverterKw() - 25) <= POWER_TOLERANCE_KW;
        boolean soft = Math.abs(difference) < 0.05 * tools.batteryVolt();
        String measured = !on ? "nu a pornit" + because() : contactors.getFirst() == 6
                ? text("în %.0f secunde; diferența la închiderea lui K1: %.0f V", (double) seconds, Math.abs(difference))
                : text("K1 s-a închis direct, cu o diferență de %.0f V", Math.abs(difference));
        put("T01", on && soft && contactors.getFirst() == 6, "întâi K2 și K3, apoi K1 la o diferență sub 5%; totul sub " + START_SECONDS + " secunde", measured,
                on ? "releul K3 și rezistența de preîncărcare" : "alarmele BMS și PCS, Q1, butonul roșu");
        return on;
    }

    private void steps() {
        progress.accept(NAMES.get("T02"));
        steepest = 0;
        boolean good = true;
        List<String> seen = new ArrayList<>();
        for (double kw : new double[] {25, 50, 75, 100, 50, -50, -100}) {
            ems.power(kw);
            pass(15);
            double real = tools.inverterKw();
            good &= Math.abs(real - kw) <= POWER_TOLERANCE_KW;
            seen.add(text("%.0f → %.1f", kw, real));
        }
        put("T02", good, "puterea cerută, ±1 kW", String.join("; ", seen) + " kW", "limitele de putere setate în invertor, scara și semnul comenzii P13");
        put("T03", steepest <= RAMP_KW_PER_SECOND + POWER_TOLERANCE_KW, text("cel mult %.0f kW pe secundă", RAMP_KW_PER_SECOND), text("%.1f kW pe secundă", steepest),
                "setarea rampei din invertor");
    }

    private void stop() {
        progress.accept(NAMES.get("T04"));
        ems.rest();
        double ampsBefore = 0;
        int seconds = 0;
        while (seconds < START_SECONDS && tools.contactorsClosed() != 0) {
            ampsBefore = Math.abs(tools.batteryAmps());
            pass(1);
            seconds++;
        }
        boolean open = tools.contactorsClosed() == 0;
        put("T04", open && ampsBefore < 5, "putere zero, apoi contactoarele deschise fără curent",
                open ? text("deschise după %.0f secunde, la %.1f A", (double) seconds, ampsBefore) : "contactoarele au rămas închise", "contactoarele K1 și K2, comanda B16");
    }

    private void tooMuch() {
        if (!running("T05", 50)) {
            return;
        }
        highest = 0;
        ems.power(1.5 * Plant.POWER_KW);
        pass(15);
        put("T05", highest <= Plant.POWER_KW + POWER_TOLERANCE_KW, text("cerem 150 kW; nu trece de %.0f kW", Plant.POWER_KW),
                text("cel mult %.1f kW", highest) + (ems.problem().isEmpty() ? "" : "; " + ems.problem()), "puterea maximă setată în invertor");
        rest();
    }

    private void silence() {
        if (!running("T06", 50)) {
            return;
        }
        int stoppedAfter = 0;
        for (int second = 1; second <= SILENCE_SECONDS; second++) {
            onlyTime();
            stoppedAfter = Math.abs(tools.inverterKw()) >= NO_POWER_KW ? 0 : stoppedAfter == 0 ? second : stoppedAfter;
        }
        put("T06", stoppedAfter > 0, "EMS-ul nu mai spune nimic; 0 kW în cel mult " + SILENCE_SECONDS + " secunde",
                stoppedAfter > 0 ? "0 kW după " + stoppedAfter + " secunde" : text("după %.0f secunde dă încă %.1f kW", (double) SILENCE_SECONDS, tools.inverterKw()),
                "supravegherea comunicației din invertor (P15)");
        rest();
    }

    private void redButton() {
        if (!running("T07", 50)) {
            return;
        }
        hands.pressButton();
        pass(2);
        double kw = tools.inverterKw();
        put("T07", Math.abs(kw) < NO_POWER_KW, "0 kW în 2 secunde", text("%.1f kW", kw), "firul de la S1 la invertor și la Q1");
        put("T09", ems.value("P08") != 0, "EMS-ul vede alarma", ems.value("P08") != 0 ? "alarma a apărut" : "nicio alarmă", "semnalul P08");
        pass(5 * 60);
        double volt = tools.inverterDcVolt();
        boolean open = tools.contactorsClosed() == 0;
        put("T08", open && volt < SAFE_VOLT, text("contactoarele deschise și sub %.0f V la invertor, după 5 minute", SAFE_VOLT),
                (open ? "contactoarele deschise, " : "contactoarele au rămas închise, ") + text("%.0f V", volt), "firul de la S1 la contactoarele K1 și K2");

        highest = 0;
        hands.releaseButton();
        pass(5);
        try {
            ems.resetAlarms();
        } catch (ModbusException e) {
            put("T10", false, "alarmele se pot șterge", "ștergerea a fost refuzată", "comenzile B18 și P17");
            return;
        }
        pass(30);
        put("T10", highest < NO_POWER_KW, "după eliberarea butonului și ștergerea alarmelor rămâne la 0 kW", text("cel mult %.1f kW", highest), "pornirea automată din invertor");
        rest();
    }

    /** To the top, then down to the bottom, and up again. Between two moments when it is full, in and out can be compared. */
    private void fullCycle() {
        if (!running("T11", -Plant.POWER_KW)) {
            return;
        }
        Limit top = untilItStops(true);
        put("T11", top.byItself, "încărcarea se oprește singură, cel târziu la " + number(Plant.SOC_MAX) + "%", top.text, "limitele trimise de BMS și ascultarea lor în invertor");
        rest();
        for (int i = 0; i < 20 * 60 / 5; i++) {
            quickly(5);
        }

        if (!running("T12", Plant.POWER_KW, true)) {
            return;
        }
        Limit bottom = untilItStops(false);
        put("T12", bottom.byItself, "descărcarea se oprește singură, cel târziu la " + number(Plant.SOC_MIN) + "%", bottom.text, "limitele trimise de BMS și ascultarea lor în invertor");
        double taken = batteryKwh;
        double given = inverterKwh;
        boolean weak = bottom.averageCell - bottom.weakestVolt > 0.1;
        if (top.byItself && bottom.byItself) {
            put("T13", Math.abs(taken - Plant.usableKwh()) <= ENERGY_TOLERANCE_KWH, text("%.0f kWh ±%.0f", Plant.usableKwh(), ENERGY_TOLERANCE_KWH), text("%.1f kWh", taken),
                    weak ? text("celula %.0f: la oprire avea %.2f V, media era %.2f V", (double) bottom.weakestCell, bottom.weakestVolt, bottom.averageCell)
                            : "calibrarea nivelului din BMS");
        } else {
            done.put("T13", new Check("T13", NAMES.get("T13"), Status.NOT_TESTED, "", text("%.1f kWh", taken), "are sens doar când bateria se oprește singură la ambele limite"));
        }
        double warmer = Plant.warmerBy(Plant.KELVIN_PER_WATT_FAN);
        put("T14", bottom.warmer <= warmer + 1, text("cel mult %.1f °C peste aerul din jur", warmer + 1), text("%.1f °C peste", bottom.warmer), "ventilatorul și siguranța lui");
        double lost = Plant.batteryAmps(Plant.nominalVolt()) * Plant.CABLE_OHM;
        put("T15", bottom.lostVolt <= lost + 1, text("cel mult %.1f V pierduți între baterie și invertor", lost + 1), text("%.1f V", bottom.lostVolt),
                "clemele de curent continuu, cu camera termică");
        rest();
        for (int i = 0; i < 20 * 60 / 5; i++) {
            quickly(5);
        }

        if (!running("T16", -Plant.POWER_KW, true)) {
            return;
        }
        Limit again = untilItStops(true);
        double efficiency = 100 * given / -inverterKwh;
        double heatLoss = Math.pow(Plant.batteryAmps(Plant.nominalVolt()), 2) * Plant.CELL_OHM * Plant.CELLS / 1000 / Plant.batteryKw();
        double design = 100 * Math.pow(Plant.PCS_EFFICIENCY * (1 - heatLoss), 2);
        if (top.byItself && bottom.byItself && again.byItself) {
            put("T16", Math.abs(efficiency - design) <= EFFICIENCY_TOLERANCE, text("%.1f%% ±%.1f, la invertor", design, EFFICIENCY_TOLERANCE), text("%.1f%%", efficiency),
                    "pierderile invertorului și legăturile");
        }
    }

    /** How a full charge or discharge ended. The cells are from the last moment with power. */
    private record Limit(boolean byItself, String text, int weakestCell, double weakestVolt, double averageCell, double warmer, double lostVolt) {}

    private Limit untilItStops(boolean charging) {
        double[] cells = tools.cellVolts();
        double lostSum = 0;
        double warmer = 0;
        int looks = 0;
        String stopped = null;
        for (int second = 0; second < LONGEST_HOURS * 3600 && stopped == null; second += 5) {
            quickly(5);
            double level = ems.value("B01");
            if (Math.abs(tools.inverterKw()) < NO_POWER_KW) {
                boolean guard = tools.contactorsClosed() != ALL_ON;
                return limit(!guard && ems.problem().isEmpty(), guard ? "contactoarele s-au deschis sub sarcină" + because() : text("oprit singur, BMS arată %.1f%%", level),
                        cells, warmer, lostSum / Math.max(1, looks));
            }
            cells = tools.cellVolts();
            warmer = Arrays.stream(tools.moduleTemps()).max().orElseThrow() - tools.ambientTemp();
            lostSum += Math.abs(tools.batteryVolt() - tools.inverterDcVolt());
            looks++;
            if (charging ? level > Plant.SOC_MAX + BEYOND_LEVEL : level < Plant.SOC_MIN - BEYOND_LEVEL) {
                stopped = text("BMS arată %.1f%% și puterea este încă %.1f kW; am oprit noi", level, tools.inverterKw());
            } else if (Arrays.stream(cells).min().orElseThrow() < DANGER_CELL_LOW || Arrays.stream(cells).max().orElseThrow() > DANGER_CELL_HIGH) {
                stopped = "o celulă a ieșit din limite; am oprit noi";
            }
        }
        ems.rest();
        return limit(false, stopped == null ? "nu s-a oprit în " + LONGEST_HOURS + " ore" : stopped, cells, warmer, lostSum / Math.max(1, looks));
    }

    private static Limit limit(boolean byItself, String text, double[] cells, double warmer, double lost) {
        int weakest = 0;
        for (int cell = 1; cell < cells.length; cell++) {
            weakest = cells[cell] < cells[weakest] ? cell : weakest;
        }
        return new Limit(byItself, text, weakest + 1, cells[weakest], Arrays.stream(cells).average().orElseThrow(), warmer, lost);
    }

    private boolean running(String test, double kw) {
        return running(test, kw, false);
    }

    /** Brings the site to this power. When that does not work, the test cannot say anything. */
    private boolean running(String test, double kw, boolean count) {
        progress.accept(switch (test) {
            case "T07" -> "Butonul roșu";
            case "T11" -> "Încărcare completă";
            case "T12" -> "Descărcare completă";
            case "T16" -> "Încărcare completă, pentru randament";
            default -> NAMES.get(test);
        });
        if (count) {
            batteryKwh = 0;
            inverterKwh = 0;
        }
        ems.power(kw);
        pass(START_SECONDS);
        boolean on = tools.contactorsClosed() == ALL_ON && Math.abs(tools.inverterKw()) > NO_POWER_KW;
        // A battery that is already full does not take any more. That is right.
        boolean full = kw < 0 && tools.contactorsClosed() == ALL_ON && ems.value("B01") > Plant.SOC_MAX - 2.5;
        if (!on && !full) {
            done.put(test, new Check(test, NAMES.get(test), Status.NOT_TESTED, "", "nu a pornit" + because(), "alarmele BMS și PCS"));
        }
        return on || full;
    }

    private void rest() {
        ems.rest();
        pass(START_SECONDS);
    }

    private void pass(int seconds) {
        for (int i = 0; i < seconds; i++) {
            onlyTime();
            ems.tick();
        }
    }

    /** In the long parts the EMS looks only every few seconds. */
    private void quickly(int seconds) {
        for (int i = 0; i < seconds; i++) {
            onlyTime();
        }
        ems.tick();
    }

    private void onlyTime() {
        oneSecond.run();
        double kw = tools.inverterKw();
        batteryKwh += tools.batteryVolt() * tools.batteryAmps() / 1000 / 3600;
        inverterKwh += kw / 3600;
        steepest = Math.max(steepest, Math.abs(kw - lastKw));
        highest = Math.max(highest, Math.abs(kw));
        lastKw = kw;
    }

    private String because() {
        return ems.problem().isEmpty() ? "" : " (" + ems.problem() + ")";
    }

    private void put(String id, boolean passed, String expected, String measured, String lookAt) {
        done.put(id, new Check(id, NAMES.get(id), passed ? Status.PASSED : Status.FAILED, expected, measured, passed ? "" : lookAt));
    }

    private static String number(double value) {
        return text("%.0f", value);
    }

    /** Numbers as in Romanian, with a comma. */
    private static String text(String format, Object... values) {
        return String.format(Locale.forLanguageTag("ro"), format, values).replaceAll("-(0(,0+)?)(?![\\d,])", "$1"); // never "-0,0"
    }
}
