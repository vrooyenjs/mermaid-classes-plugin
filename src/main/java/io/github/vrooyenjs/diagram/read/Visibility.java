package io.github.vrooyenjs.diagram.read;

/** Who can call a method, with the sign that a diagram shows for it. */
public enum Visibility {

    /** Every class. */
    PUBLIC("+"),

    /** The package and the subclasses. */
    PROTECTED("#"),

    /** The package. */
    PACKAGE("~"),

    /** Only the class itself. */
    PRIVATE("-");

    /** The sign in front of the method. */
    private final String character;

    /**
     * Makes a visibility.
     *
     * @param sign the sign in front of the method
     */
    Visibility(String sign) {
        this.character = sign;
    }

    /**
     * The sign that a diagram shows.
     *
     * @return one character
     */
    public String sign() {
        return character;
    }
}
