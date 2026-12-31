package io.github.vrooyenjs.diagram.read;

import java.util.List;

/**
 * One method or constructor. Types are named without their package, for example {@code
 * List<Order>}.
 *
 * @param name its name; for a constructor, the name of the class
 * @param visibility who can call it
 * @param role what it is for
 * @param isStatic true if it needs no object
 * @param isAbstract true if it has no code
 * @param parameters the type of each parameter
 * @param result the type that it returns; without parts for none
 */
public record JavaMethod(
        String name,
        Visibility visibility,
        MethodRole role,
        boolean isStatic,
        boolean isAbstract,
        List<TypeName> parameters,
        TypeName result) {

    /** Keeps a copy of the list. */
    public JavaMethod {
        parameters = List.copyOf(parameters);
    }
}
