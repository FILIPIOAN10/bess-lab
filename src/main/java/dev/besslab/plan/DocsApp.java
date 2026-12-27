package dev.besslab.plan;

import dev.besslab.plan.RegisterMap.Register;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Writes the two lists for people from the files in plant/ and answers/, so that they cannot say something else. */
public final class DocsApp {

    static final Path SIGNALS = Path.of("docs/SEMNALE.md");
    static final Path DEFECTS = Path.of("docs/DEFECTE.md");

    private static final Map<String, String> DEVICES = Map.of("BMS", "Bateria (BMS)", "PCS", "Invertorul (PCS)", "METER", "Contorul (M1)");

    private DocsApp() {}

    public static void main(String[] args) throws IOException {
        Files.writeString(SIGNALS, signals());
        Files.writeString(DEFECTS, defects());
        System.out.println("Written: " + SIGNALS + ", " + DEFECTS);
    }

    static String signals() {
        List<Signal> all = Signal.all();
        StringBuilder text = new StringBuilder("# Harta semnalelor\n\nAdresele vin din fișierele oficiale SunSpec (`sunspec/`). Fișierul acesta este scris de program din\n"
                + "`plant/signals.csv`; nu îl modifica de mână.\n\n**Cum se citește:** aparatul trimite un număr întreg, iar scara spune unde este virgula. Exemplu: nivelul bateriei vine\n"
                + "ca 505, cu scara 0,1, deci 50,5%. Dacă scara este greșită, valoarea iese de 10 ori mai mare.\n\n**Semnul:** plus = bateria se descarcă și dă în rețea.\n\n"
                + "## Cele mai importante " + all.stream().filter(Signal::key).count() + "\n\n| Semnal | Ce înseamnă |\n|---|---|\n");
        all.stream().filter(Signal::key).forEach(one -> text.append("| ").append(one.id()).append(" | ").append(one.meaning()).append(" |\n"));
        for (String device : List.of("BMS", "PCS", "METER")) {
            RegisterMap map = RegisterMap.of(device);
            text.append("\n## ").append(DEVICES.get(device)).append("\n\n| Semnal | Adresă | Nume SunSpec | Ce înseamnă | Scară | Toleranță | |\n|---|---|---|---|---|---|---|\n");
            for (Signal one : all.stream().filter(signal -> signal.device().equals(device)).toList()) {
                Register register = map.get(one.model(), one.point());
                text.append("| %s | %d | %d.%s | %s | %s | %s | %s |\n".formatted(one.id(), register.address(), one.model(), one.point(), one.meaning(), scale(one),
                        one.tolerance() == null ? "" : "± " + number(one.tolerance()) + " " + one.unit(), register.writable() ? "scriere" : "citire"));
            }
        }
        return text.append("\nToleranțele sunt alese de noi. Pe șantier vin din fișele aparatelor.\n").toString();
    }

    static String defects() {
        StringBuilder text = new StringBuilder("# Defectele ascunse\n\n**Acesta este răspunsul corect.** Programul de test nu are voie să îl citească. Fișierul este scris de program din\n"
                + "`answers/`; nu îl modifica de mână.\n");
        Table.read("answers/defects.csv").stream().collect(Collectors.groupingBy(row -> row.get("group"), java.util.LinkedHashMap::new, Collectors.toList()))
                .forEach((group, rows) -> {
                    text.append("\n## ").append(group).append("\n\n| | Defect | Cauza | Când se vede | Normal | Cu defect |\n|---|---|---|---|---|---|\n");
                    rows.forEach(row -> text.append("| %s | **%s** | %s | %s | %s: %s %s | %s %s |\n".formatted(row.get("id"), row.get("name"), row.get("cause"),
                            row.get("when"), row.get("quantity"), number(Double.parseDouble(row.get("normal"))), row.get("unit"),
                            number(Double.parseDouble(row.get("faulty"))), row.get("unit"))));
                });
        text.append("\n## Cazuri sănătoase\n\nLa acestea programul nu are voie să spună că este un defect.\n\n| | Caz | De ce este în regulă |\n|---|---|---|\n");
        Table.read("answers/healthy.csv").forEach(row -> text.append("| %s | %s | %s |\n".formatted(row.get("id"), row.get("name"), row.get("why"))));
        return text.toString();
    }

    private static String scale(Signal one) {
        return one.scale() == null ? "" : number(Math.pow(10, one.scale()));
    }

    /** With a decimal comma and without zeros at the end. */
    private static String number(double value) {
        return new java.math.BigDecimal(String.format(Locale.ROOT, "%.3f", value)).stripTrailingZeros().toPlainString().replace('.', ',').replace("-", "−");
    }
}
