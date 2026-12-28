package io.github.vrooyenjs.diagram.write;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.StringJoiner;
import java.util.TreeSet;

/** The Markdown file with all packages of a project, and which package uses which. */
public final class PackageOverview {

    /** The name of the file. A package has no {@code -} in its name, so the two never mix. */
    private static final String FILE = "package-overview.md";

    /** Not used: this class has only static methods. */
    private PackageOverview() {}

    /**
     * Makes the file. It shows only packages of the project.
     *
     * @param packages the packages of the project
     * @param uses the packages that each package names, also itself and those of a library
     * @return the file
     */
    public static DiagramFile of(SortedSet<String> packages, Map<String, Set<String>> uses) {
        List<String> names = List.copyOf(packages);
        int prefix = prefixOf(names);
        StringJoiner lines = new StringJoiner("\n", "", "\n");
        lines.add(PackageDiagram.MARK).add("").add("# Packages").add("");
        lines.add("An arrow goes from a package to a package that it uses.");
        if (prefix > 0) {
            lines.add("Each name starts with `" + names.getFirst().substring(0, prefix) + "`.");
        }
        lines.add("").add("```mermaid").add("flowchart LR");
        Map<String, String> ids = new HashMap<>();
        for (String name : names) {
            // A name can be a word that Mermaid keeps for itself, so each box gets a number.
            ids.put(name, "p" + (ids.size() + 1));
            lines.add("    " + ids.get(name) + "[\"" + labelOf(name, prefix) + "\"]");
        }
        for (String name : names) {
            SortedSet<String> others = new TreeSet<>(uses.getOrDefault(name, Set.of()));
            others.retainAll(packages);
            others.remove(name);
            for (String other : others) {
                lines.add("    " + ids.get(name) + " --> " + ids.get(other));
            }
        }
        lines.add("```").add("").add("The diagram of each package:").add("");
        for (String name : names) {
            String link = PackageDiagram.fileOf(name).replace(" ", "%20");
            lines.add("- [" + labelOf(name, prefix) + "](" + link + ")");
        }
        return new DiagramFile(FILE, lines.toString(), List.of());
    }

    /**
     * The name of a package in the diagram.
     *
     * @param name the package
     * @param prefix how many characters to leave out
     * @return the rest of the name
     */
    private static String labelOf(String name, int prefix) {
        return PackageDiagram.titleOf(name).substring(prefix);
    }

    /**
     * Finds the start that all names share. Each name keeps at least its last word.
     *
     * @param names the packages
     * @return the count of characters, with the last dot; 0 for none
     */
    private static int prefixOf(List<String> names) {
        List<String> words = new ArrayList<>(List.of(names.getFirst().split("\\.")));
        words.removeLast();
        while (!words.isEmpty()) {
            String prefix = String.join(".", words) + ".";
            if (names.stream().allMatch(name -> name.startsWith(prefix))) {
                return prefix.length();
            }
            words.removeLast();
        }
        return 0;
    }
}
