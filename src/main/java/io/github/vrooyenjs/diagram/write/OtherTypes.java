package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.Relation;
import io.github.vrooyenjs.diagram.read.RelationKind;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The types of other packages that a diagram shows. They are only the parents and the types of the
 * fields, each as a box with a name.
 */
public final class OtherTypes {

    /** Each type of the project, by its full name. */
    private final Map<String, JavaType> all = new HashMap<>();

    /** The name of each type in a diagram of another package, by its full name. */
    private final Map<String, String> labels = new HashMap<>();

    /**
     * Keeps the types.
     *
     * @param types each type of the project
     * @param graph the packages of the project
     */
    public OtherTypes(Collection<JavaType> types, PackageGraph graph) {
        for (JavaType type : types) {
            String packageName = type.packageName();
            all.put(type.fullName(), type);
            labels.put(
                    type.fullName(),
                    packageName.isEmpty()
                            ? type.name()
                            : graph.labelOf(packageName) + "." + type.name());
        }
    }

    /**
     * Finds the parents and the types of the fields that are in another package.
     *
     * @param types the types of one package, with the relations that the diagram shows
     * @return the other types, in the order of their names
     */
    List<JavaType> of(Collection<JavaType> types) {
        SortedMap<String, JavaType> others = new TreeMap<>();
        for (JavaType type : types) {
            for (Relation relation : type.relations()) {
                JavaType other = all.get(relation.target());
                if (other != null
                        && relation.kind() != RelationKind.DEPENDENCY
                        && !other.packageName().equals(type.packageName())) {
                    others.put(other.fullName(), other);
                }
            }
        }
        return List.copyOf(others.values());
    }

    /**
     * The name of a type in a diagram of another package.
     *
     * @param type the type
     * @return its name after that of its package, without the start that all packages share
     */
    String labelOf(JavaType type) {
        return labels.get(type.fullName());
    }

    /**
     * Adds a part with a link to the file of each other package, if there is one.
     *
     * @param types the types that the diagrams of this file show from their own package
     * @param lines gets the lines
     */
    void addLinks(Collection<JavaType> types, StringJoiner lines) {
        SortedMap<String, String> names =
                of(types).stream()
                        .collect(
                                Collectors.groupingBy(
                                        JavaType::packageName,
                                        TreeMap::new,
                                        Collectors.mapping(
                                                type -> "`" + type.name() + "`",
                                                Collectors.joining(", "))));
        if (names.isEmpty()) {
            return;
        }
        lines.add("").add("## Types from other packages").add("");
        names.forEach(
                (name, list) -> lines.add("- " + PackageDiagram.linkTo(name, name) + ": " + list));
    }
}
