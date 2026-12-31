package io.github.vrooyenjs.diagram.read;

/**
 * One field.
 *
 * @param name its name
 * @param visibility who can use it
 * @param isStatic true if it belongs to the class, and not to an object
 * @param isEnumConstant true if it is a value of an enum
 * @param type its type
 */
public record JavaField(
        String name,
        Visibility visibility,
        boolean isStatic,
        boolean isEnumConstant,
        TypeName type) {}
