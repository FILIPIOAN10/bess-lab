package dev.besslab.sim;

/** What can be wrong with the site itself. The signals tell the truth about it. */
public enum Fault {
    PRECHARGE_SKIPPED("K1 se închide direct, fără preîncărcare"),
    POWER_LIMIT_80("invertorul dă cel mult 80 kW"),
    NO_RAMP("puterea sare dintr-o dată"),
    ACCEPTS_TOO_MUCH("invertorul acceptă și peste 100 kW"),
    CONTACTORS_STUCK("contactoarele rămân lipite"),
    IGNORES_SILENCE("invertorul nu observă că EMS-ul tace"),
    BUTTON_WIRE_MISSING("butonul roșu nu ajunge la contactoare"),
    RESTARTS_ALONE("invertorul repornește singur după butonul roșu"),
    IGNORES_LIMITS("invertorul nu ascultă de limitele bateriei"),
    WEAK_CELL("o celulă are doar 85% din capacitate"),
    FAN_OFF("ventilatorul nu merge"),
    LOOSE_CABLE("o clemă slăbită pe curent continuu"),
    HIGH_LOSSES("invertorul pierde prea multă energie");

    public final String romanian;

    Fault(String romanian) {
        this.romanian = romanian;
    }
}
