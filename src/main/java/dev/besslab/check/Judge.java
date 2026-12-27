package dev.besslab.check;

import dev.besslab.check.Finding.Kind;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

/** Compares what a device shows with what was measured by hand, and says in which way it is wrong. */
final class Judge {

    /** One moment: measured by hand, and shown by the device. */
    record Pair(double measured, double shown) {}

    private static final double KELVIN = 273.15;

    private Judge() {}

    static Finding judge(String signal, double tolerance, List<Pair> pairs) {
        if (pairs.stream().anyMatch(one -> Double.isNaN(one.shown))) {
            return finding(signal, Kind.MISSING, "aparatul nu trimite nicio valoare", pairs);
        }
        if (fits(pairs, same -> same, tolerance)) {
            return finding(signal, Kind.OK, "", pairs);
        }
        if (spread(pairs.stream().mapToDouble(Pair::shown).toArray()) < 1e-9 && spread(pairs.stream().mapToDouble(Pair::measured).toArray()) > tolerance) {
            return finding(signal, Kind.FROZEN, "arată mereu aceeași valoare", pairs);
        }
        if (fits(pairs, value -> -value, tolerance)) {
            return finding(signal, Kind.SIGN, "arată plus în loc de minus", pairs);
        }

        double factor = pairs.stream().mapToDouble(one -> one.measured * one.shown).sum() / pairs.stream().mapToDouble(one -> one.measured * one.measured).sum();
        double offset = pairs.stream().mapToDouble(one -> one.shown - one.measured).average().orElseThrow();
        boolean factorFits = Math.abs(factor) > 1e-5 && fits(pairs, value -> factor * value, tolerance * Math.abs(factor));
        boolean offsetFits = fits(pairs, value -> value + offset, tolerance);

        if (factorFits) {
            int power = (int) Math.round(Math.log10(Math.abs(factor)));
            boolean minus = factor < 0;
            if (power != 0 && near(Math.abs(factor), Math.pow(10, power))) {
                String how = "de " + (long) Math.pow(10, Math.abs(power)) + (Math.abs(power) == 1 ? " ori prea " : " de ori prea ") + (power > 0 ? "mult" : "puțin") + (minus ? ", și cu semn invers" : "");
                return Math.abs(power) == 3 ? finding(signal, Kind.UNIT, how + ": probabil kilo în loc de unitatea simplă, sau invers", pairs)
                        : finding(signal, Kind.SCALE, how, pairs);
            }
            if (near(factor, Math.sqrt(3)) || near(factor, 1 / Math.sqrt(3))) {
                return finding(signal, Kind.UNIT, "raport 1,73: tensiune între faze în loc de fază și nul, sau invers", pairs);
            }
        }
        if (offsetFits && Math.abs(Math.abs(offset) - KELVIN) < 2) {
            return finding(signal, Kind.UNIT, "diferență de 273: kelvin în loc de grade Celsius, sau invers", pairs);
        }
        // When the value hardly moved, both would fit and neither is sure.
        if (factorFits && !offsetFits) {
            return finding(signal, Kind.FACTOR, String.format(Locale.ROOT, "arată mereu de %.2f ori valoarea reală", factor).replace('.', ','), pairs);
        }
        if (offsetFits && !factorFits) {
            return finding(signal, Kind.OFFSET, String.format(Locale.ROOT, "arată mereu cu %.1f prea %s", Math.abs(offset), offset > 0 ? "mult" : "puțin").replace('.', ','), pairs);
        }
        return finding(signal, Kind.VALUE, "nu se potrivește cu măsurătoarea", pairs);
    }

    private static boolean fits(List<Pair> pairs, DoubleUnaryOperator expected, double tolerance) {
        return pairs.stream().allMatch(one -> Math.abs(one.shown - expected.applyAsDouble(one.measured)) <= tolerance);
    }

    private static boolean near(double value, double wanted) {
        return Math.abs(value / wanted - 1) < 0.02;
    }

    private static double spread(double[] values) {
        return java.util.Arrays.stream(values).max().orElseThrow() - java.util.Arrays.stream(values).min().orElseThrow();
    }

    private static Finding finding(String signal, Kind kind, String text, List<Pair> pairs) {
        Comparator<Pair> byDifference = Comparator.comparingDouble(one -> Double.isNaN(one.shown) ? Double.MAX_VALUE : Math.abs(one.shown - one.measured));
        // When all agree exactly, the biggest value says most.
        Pair worst = pairs.stream().max(byDifference.thenComparingDouble(one -> Math.abs(one.measured))).orElseThrow();
        return new Finding(signal, kind, text, worst.measured, worst.shown);
    }
}
