package dev.besslab.check;

/** What a person does on the site with their own hands. */
public interface Hands {

    void pressButton();

    /** Turns the red button back and closes Q1 again. */
    void releaseButton();
}
