package dev.besslab.check;

/** The result for one signal. {@code measured} and {@code shown} are from the moment where they differ most. */
public record Finding(String signal, Kind kind, String text, double measured, double shown) {

    public enum Kind {
        OK("în regulă"), MISSING("lipsește"), FROZEN("înghețat"), SIGN("semn"), SCALE("scară"), UNIT("unitate"), FACTOR("raport"), OFFSET("decalaj"),
        VALUE("valoare"), LATER("mai târziu"), NOT_TESTED("netestat");

        public final String romanian;

        Kind(String romanian) {
            this.romanian = romanian;
        }
    }

    public boolean wrong() {
        return kind != Kind.OK && kind != Kind.LATER && kind != Kind.NOT_TESTED;
    }
}
