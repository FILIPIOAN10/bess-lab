package dev.besslab.plan;

/**
 * The battery of this project and the sums a person can check with a calculator. All values are our choice for an invented
 * cabinet of a usual size. On a real site they come from the data sheets.
 */
public final class Plant {

    public static final int CELLS = 240;
    public static final int MODULES = 5;
    public static final double CELL_AH = 280;
    public static final double CELL_VOLT = 3.2;
    public static final double CELL_VOLT_MIN = 2.8;
    public static final double CELL_VOLT_MAX = 3.6;
    public static final double SOC_MIN = 5;
    public static final double SOC_MAX = 98;

    public static final double POWER_KW = 100;
    public static final double APPARENT_KVA = 110;
    public static final double GRID_VOLT = 400;
    public static final double PCS_EFFICIENCY = 0.98;
    /** What the inverter accepts from the battery. */
    public static final double PCS_DC_VOLT_MIN = 620;
    public static final double PCS_DC_VOLT_MAX = 950;
    /** Fan 0.8 kW, control 0.2 kW. */
    public static final double AUXILIARY_KW = 1.0;

    public static final double BREAKER_AMPS = 200;
    public static final double CURRENT_TRANSFORMER_AMPS = 200;
    public static final double DC_FUSE_AMPS = 250;
    public static final double DC_FUSE_VOLT = 1000;

    public static final double CELL_OHM = 0.0003;
    public static final double CELL_KG = 5.4;
    public static final double JOULE_PER_KG_K = 1000;
    public static final double KELVIN_PER_WATT_FAN = 0.002;
    public static final double KELVIN_PER_WATT_NO_FAN = 0.020;
    public static final double CABLE_OHM = 0.005;

    private Plant() {}

    public static double nominalVolt() {
        return CELLS * CELL_VOLT;
    }

    public static double nominalKwh() {
        return nominalVolt() * CELL_AH / 1000;
    }

    public static double usableKwh() {
        return nominalKwh() * (SOC_MAX - SOC_MIN) / 100;
    }

    public static double gridAmps(double kva) {
        return kva * 1000 / (Math.sqrt(3) * GRID_VOLT);
    }

    /** What the battery must give so that the grid gets the full power. */
    public static double batteryKw() {
        return POWER_KW / PCS_EFFICIENCY;
    }

    public static double batteryAmps(double volt) {
        return batteryKw() * 1000 / volt;
    }

    public static double fullDischargeHours() {
        return usableKwh() / batteryKw();
    }

    /** How much warmer the cells are after a full discharge. */
    public static double warmerBy(double kelvinPerWatt) {
        double watt = Math.pow(batteryAmps(nominalVolt()), 2) * CELLS * CELL_OHM;
        double seconds = kelvinPerWatt * CELLS * CELL_KG * JOULE_PER_KG_K;
        return watt * kelvinPerWatt * (1 - Math.exp(-fullDischargeHours() * 3600 / seconds));
    }

    /** A weak cell is empty before the others, and then the whole row must stop. */
    public static double kwhWithWeakCell(double share) {
        return Math.min(usableKwh(), nominalKwh() * SOC_MAX / 100 * share);
    }
}
