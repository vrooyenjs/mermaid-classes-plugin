package io.github.vrooyenjs.diagram.write;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.stream.Stream;

/** The folder with the diagrams. It can also have files that the plugin did not make. */
public final class DiagramFolder {

    /** The folder. */
    private final Path folder;

    /**
     * Makes the folder object. It does not make the folder on the disk.
     *
     * @param folder the folder
     */
    public DiagramFolder(Path folder) {
        this.folder = folder;
    }

    /**
     * Writes the files, and makes the folder if there is a file to write.
     *
     * @param files the text of each file, by its name
     * @throws IOException if a file cannot be written
     */
    public void write(SortedMap<String, String> files) throws IOException {
        if (!files.isEmpty()) {
            Files.createDirectories(folder);
        }
        for (Map.Entry<String, String> file : files.entrySet()) {
            Files.writeString(folder.resolve(file.getKey()), file.getValue());
        }
    }

    /**
     * Finds the files that the plugin made and that no longer belong here.
     *
     * @param names the names of the files that belong here
     * @return the other files with the mark of the plugin, in the order of their names
     * @throws IOException if the folder or a file cannot be read
     */
    public List<Path> leftOver(Set<String> names) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<Path> others;
        try (Stream<Path> all = Files.list(folder)) {
            others =
                    all.filter(file -> String.valueOf(file.getFileName()).endsWith(".md"))
                            .filter(file -> !names.contains(String.valueOf(file.getFileName())))
                            .filter(Files::isRegularFile)
                            .sorted()
                            .toList();
        }
        List<Path> made = new ArrayList<>();
        for (Path file : others) {
            if (read(file).startsWith(PackageDiagram.MARK)) {
                made.add(file);
            }
        }
        return List.copyOf(made);
    }

    /**
     * Compares the folder with the files that belong in it.
     *
     * @param files the text of each file, by its name
     * @return one sentence for each file that is wrong; empty if all are right
     * @throws IOException if the folder or a file cannot be read
     */
    public List<String> problems(SortedMap<String, String> files) throws IOException {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, String> entry : files.entrySet()) {
            Path file = folder.resolve(entry.getKey());
            if (!Files.isRegularFile(file)) {
                problems.add(file + " is missing.");
            } else if (!read(file).equals(entry.getValue())) {
                problems.add(file + " differs from the classes.");
            }
        }
        for (Path file : leftOver(files.keySet())) {
            problems.add(file + " is left over: no package or focus gives it.");
        }
        return List.copyOf(problems);
    }

    /**
     * Reads a file. Git can give a file the line ends of Windows, so they count as {@code \n}.
     *
     * @param file the file
     * @return its text; bytes that are not UTF-8 give a replacement character
     * @throws IOException if the file cannot be read
     */
    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
