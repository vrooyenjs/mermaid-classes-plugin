package io.github.vrooyenjs.diagram.write;

import java.util.List;
import java.util.StringJoiner;

/** The Markdown file with all packages of a project. */
public final class PackageOverview {

    /** The name of the file. A package has no {@code -} in its name, so the two never mix. */
    private static final String FILE = "package-overview.md";

    /** Not used: this class has only static methods. */
    private PackageOverview() {}

    /**
     * Makes the file. A project with too many packages gets the links and no diagram.
     *
     * @param graph the packages
     * @param maxPackages how many packages the diagram can have; 0 for no limit
     * @return the file
     */
    public static DiagramFile of(PackageGraph graph, int maxPackages) {
        List<String> names = graph.names();
        StringJoiner lines = new StringJoiner("\n", "", "\n");
        lines.add(PackageDiagram.MARK).add("").add("# Packages").add("");
        if (maxPackages > 0 && names.size() > maxPackages) {
            lines.add("The " + names.size() + " packages are too many for one diagram.");
            lines.add("The file of each package shows the packages around it.");
            graph.addPrefix(lines);
        } else {
            graph.addLegend(lines);
            lines.add("");
            graph.addAll(lines);
        }
        lines.add("").add("The diagram of each package:").add("");
        for (String name : names) {
            String link = PackageDiagram.fileOf(name).replace(" ", "%20");
            lines.add("- [" + Names.markdown(graph.labelOf(name)) + "](" + link + ")");
        }
        return new DiagramFile(FILE, lines.toString(), List.of());
    }
}
