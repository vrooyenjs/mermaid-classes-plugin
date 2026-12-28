package io.github.vrooyenjs.diagram.sample;

/**
 * A record with a nested type.
 *
 * @param axis its axis
 */
public record Point(Axis axis) implements Shape {

    /** A nested type, which counts as its outer type. */
    public enum Axis {
        /** The only one. */
        X
    }
}
