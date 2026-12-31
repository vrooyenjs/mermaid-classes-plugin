package io.github.vrooyenjs.diagram.read;

/**
 * A part of the name of a type. The name {@code List<Order>} has four parts.
 *
 * @param text the part, for example {@code Order} or {@code <}
 * @param target the full name of the type that a diagram shows for it; empty if it is not a class
 */
public record NamePart(String text, String target) {}
