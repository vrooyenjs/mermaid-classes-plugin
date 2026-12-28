package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** The types of one package and their connections. A connection counts in both directions. */
final class TypeGraph {

    /** The types, in the order of the diagram. */
    private final List<JavaType> types;

    /** The names of the types that each type is connected to. */
    private final Map<String, Set<String>> links = new HashMap<>();

    /**
     * Connects the types.
     *
     * @param types the types, in the order of the diagram
     */
    TypeGraph(List<JavaType> types) {
        this.types = List.copyOf(types);
        for (JavaType type : types) {
            links.put(type.fullName(), new TreeSet<>());
        }
        for (JavaType type : types) {
            connect(type.fullName(), List.of(type.superclass()));
            connect(type.fullName(), type.interfaces());
            connect(type.fullName(), type.uses());
        }
    }

    /**
     * Connects a type to others. It leaves out those of another package.
     *
     * @param name the type
     * @param others the others
     */
    private void connect(String name, Collection<String> others) {
        for (String other : others) {
            if (links.containsKey(other)) {
                links.get(name).add(other);
                links.get(other).add(name);
            }
        }
    }

    /**
     * Whether a type has no connection.
     *
     * @param type the type
     * @return true if it is connected to no other type of the package
     */
    boolean isAlone(JavaType type) {
        return links.get(type.fullName()).isEmpty();
    }

    /**
     * Finds the types near a type.
     *
     * @param start the full name of the type
     * @param levels how many connections to follow from it
     * @return the type and those near it, in the order of the diagram
     */
    List<JavaType> near(String start, int levels) {
        Set<String> found = new HashSet<>(Set.of(start));
        Set<String> edge = Set.of(start);
        for (int level = 0; level < levels && !edge.isEmpty(); level++) {
            Set<String> next = new HashSet<>();
            for (String name : edge) {
                next.addAll(links.get(name));
            }
            next.removeAll(found);
            found.addAll(next);
            edge = next;
        }
        return types.stream().filter(type -> found.contains(type.fullName())).toList();
    }

    /**
     * Splits the types into groups with no connection between them.
     *
     * @return the groups, in the order of the first type of each
     */
    List<List<JavaType>> groups() {
        List<List<JavaType>> groups = new ArrayList<>();
        Set<JavaType> done = new HashSet<>();
        for (JavaType type : types) {
            if (!done.contains(type)) {
                List<JavaType> group = near(type.fullName(), Integer.MAX_VALUE);
                groups.add(group);
                done.addAll(group);
            }
        }
        return groups;
    }

    /**
     * Finds the type with the most connections. The first one wins a tie.
     *
     * @param group the types to look at, at least one
     * @return the type
     */
    JavaType centre(List<JavaType> group) {
        JavaType best = group.getFirst();
        for (JavaType type : group) {
            if (links.get(type.fullName()).size() > links.get(best.fullName()).size()) {
                best = type;
            }
        }
        return best;
    }
}
