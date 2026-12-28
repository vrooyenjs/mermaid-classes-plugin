package io.github.vrooyenjs.diagram.read;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The classes of a project.
 *
 * @param types the top-level types, in the order of their names
 * @param packageUses the packages that the code of each package names, also those of a library
 */
public record ProjectClasses(List<JavaType> types, Map<String, Set<String>> packageUses) {

    /** Keeps copies that cannot change. */
    public ProjectClasses {
        types = List.copyOf(types);
        packageUses = Map.copyOf(packageUses);
    }
}
