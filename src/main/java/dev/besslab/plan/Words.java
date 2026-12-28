package dev.besslab.plan;

import java.util.Locale;

/** Numbers as in Romanian, with a comma, the same in Java and in the browser. */
public final class Words {

    /** TeaVM does not know the newer ways to name a language. */
    @SuppressWarnings("deprecation")
    public static final Locale ROMANIAN = new Locale("ro", "RO");

    private Words() {}
}
