package io.github.vrooyenjs.diagram.read;

/** Which nested types the diagrams show. Each other one counts as the type around it. */
public enum NestedTypes {

    /** No nested type. */
    NONE,

    /** The types that a sealed type permits, and the sealed types themselves. */
    VARIANTS,

    /** Each nested type with a name that belongs to a class, and not to a method. */
    ALL
}
