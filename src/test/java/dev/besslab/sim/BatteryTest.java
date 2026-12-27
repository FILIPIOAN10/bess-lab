package dev.besslab.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.besslab.plan.Plant;
import dev.besslab.sim.Bms.Alarm;
import org.junit.jupiter.api.Test;

/** Compares the simulator with sums done by hand, and tries to push the battery over each of its limits. */
class BatteryTest {

    private static final double FULL = Plant.SOC_MAX;
    private static final double EMPTY = Plant.SOC_MIN;

    @Test
    void aFullDischargeGivesWhatThePlanSays() {
        Cabinet cabinet = new Cabinet(new Battery(FULL, 25), 25);

        double kwh = runUntilItStops(cabinet, 100);

        assertThat(kwh).as("energy out of the battery").isCloseTo(Plant.usableKwh(), within(3.0));
        assertThat(cabinet.hours()).isCloseTo(Plant.fullDischargeHours(), within(0.03));
        assertThat(cabinet.battery().soc()).isCloseTo(EMPTY, within(0.05));
        assertThat(cabinet.battery().hottest()).isCloseTo(25 + Plant.warmerBy(Plant.KELVIN_PER_WATT_FAN), within(1.0));
        assertThat(cabinet.bms().alarms()).as("stopping in time is not an alarm").isEmpty();
    }

    @Test
    void theCurrentIsPowerDividedByVoltage() {
        Battery battery = new Battery(50, 25);
        battery.step(Plant.batteryKw(), 25, 1);

        assertThat(battery.kw()).isCloseTo(Plant.batteryKw(), within(0.01));
        assertThat(battery.amps()).isCloseTo(Plant.batteryKw() * 1000 / battery.volt(), within(0.01)).isBetween(130.0, 135.0);
        // By hand: 240 cells of 3.26 V at rest, minus 240 x 0.3 mOhm x the current.
        assertThat(battery.volt()).isCloseTo(240 * 3.26 - 0.072 * battery.amps(), within(0.05));
    }

    @Test
    void theVoltageFallsWhenItGivesAndRisesWhenItTakes() {
        Battery battery = new Battery(50, 25);
        battery.step(0, 25, 1);
        double rest = battery.volt();
        battery.step(100, 25, 1);
        assertThat(battery.volt()).isLessThan(rest - 5);
        battery.step(-100, 25, 1);
        assertThat(battery.volt()).isGreaterThan(rest + 5);
    }

    @Test
    void chargingBringsBackTheSameChargeButCostsMoreEnergy() {
        Cabinet cabinet = new Cabinet(new Battery(FULL, 25), 25);
        runUntilItStops(cabinet, 100);
        runUntilItStops(cabinet, -100);

        assertThat(cabinet.battery().soc()).isCloseTo(FULL, within(0.05));
        // By hand: the inverter loses 2% twice, the cells about 1.2% twice: 0.98 x 0.98 x 0.988 x 0.988 = 0.94.
        assertThat(cabinet.outKwh() / cabinet.inKwh()).isCloseTo(0.94, within(0.01));
    }

    @Test
    void theEnergyThatIsMissingHasBecomeHeat() {
        Battery battery = new Battery(80, 25);
        double restVolt = battery.volt();
        double heat = 0;
        double chemistry = 0;
        double given = 0;
        for (int second = 0; second < 600; second++) {
            battery.step(100, 25, 1);
            heat += battery.amps() * battery.amps() * 0.072;
            chemistry += battery.amps() * (battery.volt() + battery.amps() * 0.072);
            given += battery.kw() * 1000;
        }
        assertThat(chemistry - given).isCloseTo(heat, within(1.0));
        assertThat(heat / 600).as("about 1.3 kW of heat in " + restVolt + " V").isBetween(1100.0, 1300.0);
    }

    @Test
    void withoutAFanItGetsWarmer() {
        Battery battery = new Battery(FULL, 25);
        battery.fan(false);
        Cabinet cabinet = new Cabinet(battery, 25);
        runUntilItStops(cabinet, 100);

        assertThat(battery.hottest()).isCloseTo(25 + Plant.warmerBy(Plant.KELVIN_PER_WATT_NO_FAN), within(1.0));
        assertThat(battery.coldest()).isLessThanOrEqualTo(battery.hottest());
    }

    @Test
    void itCoolsDownAtRestButNeverBelowTheAirAround() {
        Battery battery = new Battery(50, 40);
        battery.step(0, 20, 1);
        for (int minute = 0; minute < 600; minute++) {
            battery.step(0, 20, 60);
        }
        assertThat(battery.hottest()).isBetween(20.0, 20.1);
    }

    @Test
    void oneWeakCellStopsTheWholeRow() {
        Cabinet cabinet = new Cabinet(new Battery(FULL, 25).withCell(100, 0.85), 25);

        double kwh = runUntilItStops(cabinet, 100);

        assertThat(kwh).isCloseTo(Plant.kwhWithWeakCell(0.85), within(3.0));
        assertThat(cabinet.battery().soc()).as("the BMS still shows charge").isGreaterThan(14);
        assertThat(cabinet.battery().cellVoltMin()).as("at rest its voltage comes back a little").isGreaterThan(Plant.CELL_VOLT_MIN + 0.03);
        cabinet.battery().step(Plant.batteryKw(), 25, 1);
        assertThat(cabinet.battery().cellVoltMin()).as("but with load it is at the limit").isCloseTo(Plant.CELL_VOLT_MIN, within(0.01));
        assertThat(cabinet.battery().cellVolt(0)).as("the others are fine").isGreaterThan(3.1);
    }

    @Test
    void aCellWithThreePercentLessIsHealthy() {
        assertThat(runUntilItStops(new Cabinet(new Battery(FULL, 25).withCell(7, 0.97), 25), 100)).isCloseTo(Plant.usableKwh(), within(3.0));
    }

    @Test
    void itDoesNotSwitchOnAndOffWhenItIsEmpty() {
        Cabinet cabinet = new Cabinet(new Battery(6, 25), 25);
        int starts = 0;
        double before = 0;
        for (int second = 0; second < 3600; second++) {
            cabinet.step(100, 1);
            starts += before == 0 && cabinet.gridKw() > 0 ? 1 : 0;
            before = cabinet.gridKw();
        }
        assertThat(starts).isEqualTo(1);
        cabinet.step(-100, 1);
        assertThat(cabinet.gridKw()).as("an empty battery may still be charged").isEqualTo(-100);
    }

    @Test
    void aFullBatteryIsNotChargedButMayGive() {
        Cabinet cabinet = new Cabinet(new Battery(FULL, 25), 25);
        cabinet.step(0, 1);
        cabinet.step(-100, 1);
        assertThat(cabinet.gridKw()).isZero();
        cabinet.step(100, 1);
        assertThat(cabinet.gridKw()).isEqualTo(100);
    }

    @Test
    void frostForbidsChargingAndHeatForbidsBoth() {
        Cabinet frost = new Cabinet(new Battery(50, -5), -5);
        frost.step(-50, 1);
        assertThat(frost.gridKw()).isZero();
        frost.step(50, 1);
        assertThat(frost.gridKw()).isEqualTo(50);

        Cabinet heat = new Cabinet(new Battery(50, 51), 51);
        heat.step(-50, 1);
        assertThat(heat.gridKw()).isZero();
        heat.step(50, 1);
        assertThat(heat.gridKw()).isZero();
    }

    @Test
    void aHotDayIsStillFine() {
        Cabinet cabinet = new Cabinet(new Battery(FULL, 38), 38);
        assertThat(runUntilItStops(cabinet, 100)).isCloseTo(Plant.usableKwh(), within(3.0));
        assertThat(cabinet.battery().hottest()).isBetween(39.5, 41.5);
    }

    @Test
    void theGuardOpensTheContactorsWhenTheInverterDoesNotListen() {
        Cabinet low = new Cabinet(new Battery(6, 25), 25).disobedient();
        run(low, 100, 3600);
        assertThat(low.bms().alarms()).containsExactly(Alarm.CELL_VOLT_LOW);
        assertThat(low.bms().closed()).isFalse();
        assertThat(low.gridKw()).isZero();
        assertThat(low.battery().soc()).as("it went below the limit, but was not emptied").isBetween(-2.0, EMPTY);

        Cabinet high = new Cabinet(new Battery(97, 25), 25).disobedient();
        run(high, -100, 3600);
        assertThat(high.bms().alarms()).containsExactly(Alarm.CELL_VOLT_HIGH);
        assertThat(high.gridKw()).isZero();
    }

    @Test
    void anAlarmStaysUntilAPersonResetsIt() {
        Cabinet cabinet = new Cabinet(new Battery(50, 60), 25);
        cabinet.step(0, 1);
        assertThat(cabinet.bms().alarms()).containsExactly(Alarm.OVER_TEMP);

        cabinet.bms().reset();
        cabinet.bms().connectAtOnce();
        cabinet.step(0, 1);
        assertThat(cabinet.bms().closed()).as("still hot, so it opens again").isFalse();

        run(cabinet, 0, 6 * 3600);
        assertThat(cabinet.battery().hottest()).isLessThan(30);
        assertThat(cabinet.bms().closed()).as("cool, but nobody has looked").isFalse();
        cabinet.bms().reset();
        assertThat(cabinet.bms().closed()).as("the reset alone connects nothing").isFalse();
        cabinet.bms().connectAtOnce();
        cabinet.step(50, 1);
        assertThat(cabinet.gridKw()).isEqualTo(50);
    }

    @Test
    void moreThanTheInverterCanGiveIsNotGiven() {
        Cabinet cabinet = new Cabinet(new Battery(50, 25), 25);
        cabinet.step(500, 1);
        assertThat(cabinet.gridKw()).isEqualTo(100);
    }

    @Test
    void theResultDoesNotDependOnTheLengthOfAStep() {
        Cabinet fine = new Cabinet(new Battery(FULL, 25), 25);
        Cabinet rough = new Cabinet(new Battery(FULL, 25), 25);
        for (int second = 0; second < 3600; second++) {
            fine.step(100, 1);
        }
        for (int step = 0; step < 360; step++) {
            rough.step(100, 10);
        }
        assertThat(rough.battery().soc()).isCloseTo(fine.battery().soc(), within(0.01));
        assertThat(rough.battery().hottest()).isCloseTo(fine.battery().hottest(), within(0.01));
        // By hand, from stage 0: after one hour at 100 kW the level is 50.5%.
        assertThat(fine.battery().soc()).isCloseTo(50.5, within(1.0));
    }

    /** Gives back the energy at the battery, in kWh. */
    private static double runUntilItStops(Cabinet cabinet, double kw) {
        double kwh = 0;
        for (int second = 0; second < 4 * 3600; second++) {
            cabinet.step(kw, 1);
            if (cabinet.gridKw() == 0) {
                return Math.abs(kwh);
            }
            kwh += cabinet.battery().kw() / 3600;
        }
        throw new AssertionError("It never stopped");
    }

    private static void run(Cabinet cabinet, double kw, int seconds) {
        for (int second = 0; second < seconds; second++) {
            cabinet.step(kw, 1);
        }
    }
}
