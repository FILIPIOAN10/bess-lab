package dev.besslab.check;

/** The result of one function test: what should happen, what was measured, and where to look when it is wrong. */
public record Check(String id, String name, Status status, String expected, String measured, String lookAt) {

    public enum Status {
        PASSED("trecut"), FAILED("PICAT"), NOT_TESTED("netestat");

        public final String romanian;

        Status(String romanian) {
            this.romanian = romanian;
        }
    }
}
