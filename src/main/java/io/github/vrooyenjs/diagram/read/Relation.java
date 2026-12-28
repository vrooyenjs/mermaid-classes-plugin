package io.github.vrooyenjs.diagram.read;

/**
 * A connection from one type to another.
 *
 * @param target the full name of the other type
 * @param kind how they are connected
 * @param count how many objects it can have: {@code *}, {@code 0..1}, or empty if it is one
 */
public record Relation(String target, RelationKind kind, String count) {}
