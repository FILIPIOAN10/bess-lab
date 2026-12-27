package dev.besslab.check;

/**
 * What a person measures with their own instruments, without asking any computer of the site: multimeter, clamp meter, power
 * analyser and thermometer. A signal is right only when it agrees with these.
 */
public interface Tools {

    double batteryVolt();

    /** At the terminals of the inverter, on the battery side. */
    double inverterDcVolt();

    /** Plus means: the battery discharges. */
    double batteryAmps();

    double[] cellVolts();

    double[] moduleTemps();

    double cabinetTemp();

    /** The air around the battery. */
    double ambientTemp();

    /** Between two phases. */
    double gridVolt();

    double gridHz();

    /** All three phases added up. */
    double inverterAmps();

    double inverterKw();

    double inverterKvar();

    double meterAmps();

    double meterKw();

    double outKwh();

    double inKwh();

    /** Seen on the contactors themselves: K1 = 1, K2 = 2, K3 = 4, added up. */
    int contactorsClosed();
}
