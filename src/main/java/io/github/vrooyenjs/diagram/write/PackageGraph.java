package io.github.vrooyenjs.diagram.write;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.TreeSet;

/** The packages of a project, and which package uses which. */
public final class PackageGraph {

    /** The packages that each package uses, in the order of their names. */
    private final SortedMap<String, SortedSet<String>> uses = new TreeMap<>();

    /** How many characters each name shares with all others at its start. */
    private final int prefix;

    /**
     * Connects the packages.
     *
     * @param packages the packages of the project
     * @param named the packages that each package names, also itself and those of a library
     */
    public PackageGraph(Collection<String> packages, Map<String, Set<String>> named) {
        for (String name : packages) {
            SortedSet<String> others = new TreeSet<>(named.getOrDefault(name, Set.of()));
            others.retainAll(packages);
            others.remove(name);
            uses.put(name, others);
        }
        prefix = uses.isEmpty() ? 0 : prefixOf(names());
    }

    /**
     * The packages.
     *
     * @return their names, in order
     */
    List<String> names() {
        return List.copyOf(uses.keySet());
    }

    /**
     * The name of a package in a diagram.
     *
     * @param name the package
     * @return the name without the start that all names share
     */
    String labelOf(String name) {
        return PackageDiagram.titleOf(name).substring(prefix);
    }

    /**
     * The name of a package as a label of Mermaid.
     *
     * @param name the package
     * @return the label
     */
    private String textOf(String name) {
        return name.isEmpty() ? labelOf(name) : Names.label(labelOf(name));
    }

    /**
     * Finds the packages next to a package.
     *
     * @param name the package
     * @return those that it uses and those that use it, in order
     */
    SortedSet<String> around(String name) {
        SortedSet<String> around = new TreeSet<>(uses.getOrDefault(name, new TreeSet<>()));
        uses.forEach((other, used) -> {
            if (used.contains(name)) {
                around.add(other);
            }
        });
        return around;
    }

    /**
     * Adds what the arrows and the names mean.
     *
     * @param lines gets the lines
     */
    void addLegend(StringJoiner lines) {
        lines.add("An arrow goes from a package to a package that it uses.");
        addPrefix(lines);
    }

    /**
     * Adds the start that all names share, if there is one.
     *
     * @param lines gets the line
     */
    void addPrefix(StringJoiner lines) {
        if (prefix > 0) {
            lines.add("Each name starts with `" + uses.firstKey().substring(0, prefix) + "`.");
        }
    }

    /**
     * Adds a diagram of all packages.
     *
     * @param lines gets the lines
     */
    void addAll(StringJoiner lines) {
        addDiagram(uses, lines);
    }

    /**
     * Adds a diagram of a package and those next to it. It leaves out the arrows between the
     * others.
     *
     * @param name the package
     * @param lines gets the lines
     */
    void addAround(String name, StringJoiner lines) {
        SortedMap<String, SortedSet<String>> near = new TreeMap<>();
        for (String other : around(name)) {
            boolean arrow = uses.get(other).contains(name);
            near.put(other, new TreeSet<>(arrow ? Set.of(name) : Set.of()));
        }
        near.put(name, uses.get(name));
        addDiagram(near, lines);
    }

    /**
     * Adds a diagram.
     *
     * @param shown the packages, each with those that it uses
     * @param lines gets the lines
     */
    private void addDiagram(SortedMap<String, SortedSet<String>> shown, StringJoiner lines) {
        lines.add("```mermaid").add("flowchart LR");
        Map<String, String> ids = new HashMap<>();
        for (String name : shown.keySet()) {
            // A name can be a word that Mermaid keeps for itself, so each box gets a number.
            ids.put(name, "p" + (ids.size() + 1));
            lines.add("    " + ids.get(name) + "[\"" + textOf(name) + "\"]");
        }
        shown.forEach((name, others) -> {
            for (String other : others) {
                lines.add("    " + ids.get(name) + " --> " + ids.get(other));
            }
        });
        lines.add("```");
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
            String start = String.join(".", words) + ".";
            if (names.stream().allMatch(name -> name.startsWith(start))) {
                return start.length();
            }
            words.removeLast();
        }
        return 0;
    }
}
