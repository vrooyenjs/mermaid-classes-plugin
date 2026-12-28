package io.github.vrooyenjs.diagram.sample;

/** An enum that is abstract in its class file. */
public enum Colour {
    /** A value with a class of its own. */
    RED {
        @Override
        int code() {
            return 1;
        }
    };

    /**
     * A number that each value gives itself.
     *
     * @return the number
     */
    abstract int code();
}
