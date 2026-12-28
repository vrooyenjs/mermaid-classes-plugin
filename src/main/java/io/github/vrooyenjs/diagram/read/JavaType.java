package io.github.vrooyenjs.diagram.read;

import java.util.List;
import java.util.TreeSet;

/**
 * One top-level type. Other types are named with their package, for example {@code shop.Order}.
 *
 * @param packageName its package; empty for the package with no name
 * @param name its name without the package
 * @param kind what kind of type it is
 * @param superclass the class it extends; empty for none, and for {@code Object}
 * @param interfaces the interfaces that it names itself
 * @param uses the types of its fields, also those between {@code <} and {@code >}
 */
public record JavaType(
        String packageName,
        String name,
        TypeKind kind,
        String superclass,
        List<String> interfaces,
        List<String> uses) {

    /** Keeps each name once, in order, so that the same classes give the same diagram. */
    public JavaType {
        interfaces = List.copyOf(new TreeSet<>(interfaces));
        uses = List.copyOf(new TreeSet<>(uses));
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
