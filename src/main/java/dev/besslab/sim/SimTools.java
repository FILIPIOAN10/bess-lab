package dev.besslab.sim;

import dev.besslab.check.Hands;
import dev.besslab.check.Tools;
import dev.besslab.plan.Plant;
import java.util.Random;
import java.util.stream.IntStream;

/** Good instruments on the simulated site: they see what is really there, with a very small error of their own. */
public final class SimTools implements Tools, Hands {

    private final Site site;
    private final Random noise;

    public SimTools(Site site, long seed) {
        this.site = site;
        noise = new Random(seed);
    }

    @Override
    public double batteryVolt() {
        return about(battery().volt(), 0.3);
    }

    @Override
    public double inverterDcVolt() {
        return about(site.inverter().dcVolt(), 0.3);
    }

    @Override
    public double batteryAmps() {
        return about(battery().amps(), 0.2);
    }

    @Override
    public double[] cellVolts() {
        return IntStream.range(0, Plant.CELLS).mapToDouble(cell -> about(battery().cellVolt(cell), 0.0003)).toArray();
    }

    @Override
    public double[] moduleTemps() {
        return new double[] {about(battery().coldest(), 0.1), about(battery().hottest(), 0.1)};
    }

    @Override
    public double cabinetTemp() {
        return about(site.cabinetTemp(), 0.1);
    }

    @Override
    public double gridVolt() {
        return about(site.gridVolt(), 0.2);
    }

    @Override
    public double gridHz() {
        return about(site.gridHz(), 0.002);
    }

    @Override
    public double inverterAmps() {
        return about(site.inverterAmps(), 0.3);
    }

    @Override
    public double inverterKw() {
        return about(site.cabinet().gridKw(), 0.05);
    }

    @Override
    public double inverterKvar() {
        return about(0, 0.05);
    }

    @Override
    public double meterAmps() {
        return about(site.meterAmps(), 0.3);
    }

    @Override
    public double meterKw() {
        return about(site.meterKw(), 0.05);
    }

    @Override
    public double outKwh() {
        return site.exportedKwh();
    }

    @Override
    public double inKwh() {
        return site.importedKwh();
    }

    @Override
    public int contactorsClosed() {
        Bms bms = site.cabinet().bms();
        return (bms.k1() ? 1 : 0) + (bms.k2() ? 2 : 0) + (bms.k3() ? 4 : 0);
    }

    @Override
    public double ambientTemp() {
        return about(site.cabinet().ambient(), 0.1);
    }

    @Override
    public void pressButton() {
        site.pressButton();
    }

    @Override
    public void releaseButton() {
        site.releaseButton();
    }

    private Battery battery() {
        return site.cabinet().battery();
    }

    private double about(double value, double error) {
        return value + Math.clamp(noise.nextGaussian(), -2, 2) * error;
    }
}
