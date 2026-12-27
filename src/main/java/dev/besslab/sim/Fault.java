package dev.besslab.sim;

/** What can be wrong with the site itself. The signals tell the truth about it. */
public enum Fault {
    PRECHARGE_SKIPPED(0, "K1 se închide direct, fără preîncărcare"),
    POWER_LIMIT(80, "invertorul dă cel mult 80 kW"),
    NO_RAMP(0, "puterea sare dintr-o dată"),
    ACCEPTS_TOO_MUCH(0, "invertorul acceptă și peste 100 kW"),
    CONTACTORS_STUCK(0, "contactoarele rămân lipite"),
    IGNORES_SILENCE(0, "invertorul nu observă că EMS-ul tace"),
    BUTTON_WIRE_MISSING(0, "butonul roșu nu ajunge la contactoare"),
    RESTARTS_ALONE(0, "invertorul repornește singur după butonul roșu"),
    IGNORES_LIMITS(0, "invertorul nu ascultă de limitele bateriei"),
    WEAK_CELL(0.85, "o celulă are doar 85% din capacitate"),
    FAN_OFF(10, "ventilatorul nu merge"),
    LOOSE_CABLE(0.040, "o clemă slăbită pe curent continuu"),
    HIGH_LOSSES(0.93, "invertorul pierde prea multă energie");

    /** The usual size: kW, share of capacity, times worse cooling, ohm or efficiency. 0 when it has no size. */
    public final double usual;
    public final String romanian;

    Fault(double usual, String romanian) {
        this.usual = usual;
        this.romanian = romanian;
    }
}
