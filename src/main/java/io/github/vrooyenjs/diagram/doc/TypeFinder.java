package io.github.vrooyenjs.diagram.doc;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ImportTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Finds the type that a comment names, as the compiler does for a name in the same file. */
final class TypeFinder {

    /** How an import of a whole package ends. */
    private static final String ALL = ".*";

    /** The full names of the types in the source code. */
    private final Set<String> all;

    /** The full names of the types that the page shows. */
    private final Set<String> shown;

    /** The package of the file; empty for none. */
    private final String packageName;

    /** The names that the file imports. */
    private final List<String> imports = new ArrayList<>();

    /**
     * Makes a finder for one file.
     *
     * @param file the file
     * @param all the full names of the types in the source code
     * @param shown the full names of the types that the page shows
     */
    TypeFinder(CompilationUnitTree file, Set<String> all, Set<String> shown) {
        this.all = all;
        this.shown = shown;
        packageName = packageOf(file);
        for (ImportTree line : file.getImports()) {
            if (!line.isStatic() && !line.isModule()) {
                imports.add(line.getQualifiedIdentifier().toString());
            }
        }
    }

    /**
     * The package of a file.
     *
     * @param file the file
     * @return its name; empty for none
     */
    static String packageOf(CompilationUnitTree file) {
        return file.getPackageName() == null ? "" : file.getPackageName().toString();
    }

    /**
     * Joins a name and the name around it.
     *
     * @param outer the package or the type around it; empty for none
     * @param name the name
     * @return for example {@code shop.Order}
     */
    static String join(String outer, String name) {
        return outer.isEmpty() ? name : outer + "." + name;
    }

    /**
     * Finds the type that the page shows for a name.
     *
     * @param name the name, for example {@code Order} or {@code shop.Order}
     * @param inside the full name of the type with the comment
     * @return the full name; the type around it if the page does not show the type itself; empty if
     *     it is not a type of the page
     */
    Optional<String> find(String name, String inside) {
        return namesFor(name, inside).stream()
                .filter(all::contains)
                .findFirst()
                .flatMap(this::shownFor);
    }

    /**
     * What a name can mean, the nearest first.
     *
     * @param name the name
     * @param inside the full name of the type with the comment
     * @return full names
     */
    private List<String> namesFor(String name, String inside) {
        List<String> names = new ArrayList<>();
        String outer = inside;
        while (outer.length() > packageName.length()) {
            names.add(join(outer, name));
            outer = around(outer);
        }
        String first = name.split("\\.", 2)[0];
        for (String line : imports) {
            if (line.endsWith("." + first)) {
                names.add(line + name.substring(first.length()));
            }
        }
        names.add(join(packageName, name));
        for (String line : imports) {
            if (line.endsWith(ALL)) {
                names.add(line.substring(0, line.length() - 1) + name);
            }
        }
        names.add(name);
        return names;
    }

    /**
     * Finds the type that the page shows for a type.
     *
     * @param name the full name of the type
     * @return the type or the nearest one around it; empty if the page shows none of them
     */
    private Optional<String> shownFor(String name) {
        String type = name;
        while (!type.isEmpty() && !shown.contains(type)) {
            type = around(type);
        }
        return type.isEmpty() ? Optional.empty() : Optional.of(type);
    }

    /**
     * Leaves out the last word of a name.
     *
     * @param name the name
     * @return what is before the last dot; empty if there is no dot
     */
    private static String around(String name) {
        return name.substring(0, Math.max(name.lastIndexOf('.'), 0));
    }
}
