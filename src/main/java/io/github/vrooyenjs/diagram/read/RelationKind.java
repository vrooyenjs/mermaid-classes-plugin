package io.github.vrooyenjs.diagram.read;

/** How a type is connected to another one, from the strongest to the weakest. */
public enum RelationKind {

    /** A class extends a class, or an interface extends an interface. */
    INHERITANCE("<|--"),

    /** A class implements an interface. */
    REALIZATION("<|.."),

    /** The type has a field, and makes the object in it itself. */
    COMPOSITION("*--"),

    /** The type has a field that holds many objects. */
    AGGREGATION("o--"),

    /** The type has any other field. */
    ASSOCIATION("-->"),

    /** The type has no field, but its code names the other one. */
    DEPENDENCY("..>");

    /** The line of the diagram. */
    private final String line;

    /**
     * Makes a kind.
     *
     * @param arrow the line of the diagram
     */
    RelationKind(String arrow) {
        this.line = arrow;
    }

    /**
     * The line that Mermaid draws.
     *
     * @return the arrow
     */
    public String arrow() {
        return line;
    }

    /**
     * Whether the other type is a parent. A diagram names a parent first.
     *
     * @return true for a type that it extends or implements
     */
    public boolean isParent() {
        return this == INHERITANCE || this == REALIZATION;
    }
}
