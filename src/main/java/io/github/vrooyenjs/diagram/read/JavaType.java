package io.github.vrooyenjs.diagram.read;

import java.util.List;

/**
 * One type.
 *
 * @param packageName its package; empty for the package with no name
 * @param name its name without the package; {@code Shape.Circle} for a nested type
 * @param kind what kind of type it is
 * @param relations how it is connected to other types, in the order of the diagram
 * @param methods its constructors and methods, in the order of the diagram
 */
public record JavaType(
        String packageName,
        String name,
        TypeKind kind,
        List<Relation> relations,
        List<JavaMethod> methods) {

    /** Keeps copies of the lists. */
    public JavaType {
        relations = List.copyOf(relations);
        methods = List.copyOf(methods);
    }

    /**
     * The name with the package.
     *
     * @return for example {@code shop.Order}
     */
    public String fullName() {
        return packageName.isEmpty() ? name : packageName + "." + name;
    }
}
