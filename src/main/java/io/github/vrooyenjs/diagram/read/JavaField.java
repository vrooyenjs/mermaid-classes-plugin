package io.github.vrooyenjs.diagram.read;

import java.util.List;

/**
 * One field.
 *
 * @param name its name
 * @param visibility who can use it
 * @param isStatic true if it belongs to the class, and not to an object
 * @param isEnumConstant true if it is a value of an enum
 * @param type the name of its type, in parts
 */
public record JavaField(
        String name,
        Visibility visibility,
        boolean isStatic,
        boolean isEnumConstant,
        List<NamePart> type) {

    /** Keeps a copy of the list. */
    public JavaField {
        type = List.copyOf(type);
    }
}
