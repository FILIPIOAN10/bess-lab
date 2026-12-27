package dev.besslab.sim;

import dev.besslab.plan.Plant;
import java.util.Arrays;

/**
 * The physics: 240 cells in one row, in five modules. Plus means that the battery gives.
 *
 * <p>All cells carry the same current. So one number says how full they are: how much charge was taken out since they were
 * all equally full, at 98%. A cell with less capacity gets empty before the others.
 */
public final class Battery {

    /** Voltage of a cell at rest, for how full it is. The usual shape of LFP: flat in the middle, steep at both ends. */
    private static final double[][] REST_VOLT = {{0, 2.70}, {2, 2.90}, {5, 3.05}, {10, 3.15}, {20, 3.21}, {30, 3.24}, {50, 3.26}, {70, 3.29}, {90, 3.31}, {98, 3.33},
            {100, 3.45}, {101, 3.70}};
    /** The module in the middle gets less air. */
    private static final double[] LESS_AIR = {0.9, 1.0, 1.1, 1.0, 0.9};

    private final double[] capacity = new double[Plant.CELLS];
    private final double[] celsius = new double[Plant.MODULES];
    /** Voltage of each cell at rest, for the charge that is in it now. */
    private final double[] rest = new double[Plant.CELLS];
    private double takenAh;
    private double amps;
    private double kelvinPerWatt = Plant.KELVIN_PER_WATT_FAN;

    /** @param soc how full, in percent, at most 98 */
    public Battery(double soc, double celsius) {
        Arrays.fill(capacity, Plant.CELL_AH);
        Arrays.fill(this.celsius, celsius);
        takenAh = (Plant.SOC_MAX - soc) / 100 * Plant.CELL_AH;
        settle();
    }

    /** One cell with less capacity: 0.85 is 85%. */
    public Battery withCell(int cell, double share) {
        capacity[cell] = Plant.CELL_AH * share;
        settle();
        return this;
    }

    public void fan(boolean on) {
        kelvinPerWatt = on ? Plant.KELVIN_PER_WATT_FAN : Plant.KELVIN_PER_WATT_NO_FAN;
    }

    /** A weak fan: 2 means that the heat leaves half as well. Without any fan it is 10. */
    void cooling(double timesWorse) {
        kelvinPerWatt = Plant.KELVIN_PER_WATT_FAN * timesWorse;
    }

    /** Lets the battery give this power (minus: take it) for some seconds. */
    void step(double kw, double ambient, double seconds) {
        amps = ampsFor(kw);
        takenAh += amps * seconds / 3600;
        settle();
        double wattPerModule = amps * amps * Plant.CELL_OHM * Plant.CELLS / Plant.MODULES;
        double joulePerKelvin = Plant.CELL_KG * Plant.JOULE_PER_KG_K * Plant.CELLS / Plant.MODULES;
        for (int module = 0; module < celsius.length; module++) {
            double here = kelvinPerWatt * Plant.MODULES * LESS_AIR[module];
            celsius[module] += (wattPerModule - (celsius[module] - ambient) / here) * seconds / joulePerKelvin;
        }
    }

    /** Power is voltage times current, and the voltage falls when current flows. That gives a quadratic equation. */
    private double ampsFor(double kw) {
        double sum = Arrays.stream(rest).sum();
        double ohm = Plant.CELL_OHM * Plant.CELLS;
        double root = sum * sum - 4 * ohm * kw * 1000;
        if (root < 0) {
            throw new IllegalArgumentException("The battery cannot give " + kw + " kW");
        }
        return (sum - Math.sqrt(root)) / (2 * ohm);
    }

    /** What a BMS shows: it counts the charge and knows nothing about a weak cell. */
    public double soc() {
        return Plant.SOC_MAX - takenAh / Plant.CELL_AH * 100;
    }

    public double amps() {
        return amps;
    }

    public double volt() {
        double sum = 0;
        for (int cell = 0; cell < Plant.CELLS; cell++) {
            sum += cellVolt(cell);
        }
        return sum;
    }

    public double kw() {
        return volt() * amps / 1000;
    }

    public double cellVolt(int cell) {
        return rest[cell] - amps * Plant.CELL_OHM;
    }

    public double cellVoltMin() {
        double least = Double.MAX_VALUE;
        for (int cell = 0; cell < Plant.CELLS; cell++) {
            least = Math.min(least, cellVolt(cell));
        }
        return least;
    }

    public double cellVoltMax() {
        double most = -Double.MAX_VALUE;
        for (int cell = 0; cell < Plant.CELLS; cell++) {
            most = Math.max(most, cellVolt(cell));
        }
        return most;
    }

    public double hottest() {
        return Arrays.stream(celsius).max().orElseThrow();
    }

    public double coldest() {
        return Arrays.stream(celsius).min().orElseThrow();
    }

    private void settle() {
        for (int cell = 0; cell < Plant.CELLS; cell++) {
            rest[cell] = cell > 0 && capacity[cell] == capacity[cell - 1] ? rest[cell - 1] : restVolt(Plant.SOC_MAX - takenAh / capacity[cell] * 100);
        }
    }

    private static double restVolt(double full) {
        int at = 1;
        while (at < REST_VOLT.length - 1 && REST_VOLT[at][0] < full) {
            at++;
        }
        double[] low = REST_VOLT[at - 1];
        double[] high = REST_VOLT[at];
        return low[1] + (full - low[0]) * (high[1] - low[1]) / (high[0] - low[0]); // beyond the ends it goes on as steeply
    }
}
