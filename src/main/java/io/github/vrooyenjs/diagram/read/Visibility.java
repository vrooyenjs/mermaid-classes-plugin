package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.AccessFlags;
import java.lang.reflect.AccessFlag;

/** Who can use a method or a field, with the sign that a diagram shows for it. */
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
     * Finds who can use a method or a field.
     *
     * @param flags its flags
     * @return the visibility
     */
    static Visibility of(AccessFlags flags) {
        if (flags.has(AccessFlag.PUBLIC)) {
            return PUBLIC;
        }
        if (flags.has(AccessFlag.PROTECTED)) {
            return PROTECTED;
        }
        return flags.has(AccessFlag.PRIVATE) ? PRIVATE : PACKAGE;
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
