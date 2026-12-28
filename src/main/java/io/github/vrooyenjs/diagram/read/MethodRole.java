package io.github.vrooyenjs.diagram.read;

/** What a method is for. Most classes have the usual methods, so they say little about a class. */
public enum MethodRole {

    /** A method that is special to its class. */
    OWN,

    /** A constructor. */
    CONSTRUCTORS,

    /**
     * A method that only reads or sets a field: {@code getName}, {@code setName}, or of a record.
     */
    ACCESSORS,

    /** The methods {@code equals}, {@code hashCode} and {@code toString}. */
    OBJECT,

    /** The methods {@code values} and {@code valueOf} of an enum. */
    ENUM
}
