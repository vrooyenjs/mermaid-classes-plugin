package io.github.vrooyenjs.diagram.read;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Reads each class in a folder of compiled classes, such as {@code target/classes}. */
public final class ClassFolder {

    /** How the name of a class file ends. */
    private static final String CLASS_FILE = ".class";

    /** Not used: this class has only static methods. */
    private ClassFolder() {}

    /**
     * Reads the top-level types.
     *
     * @param folder the folder
     * @return the types, in the order of their names; empty if there is no folder
     * @throws IOException if a file cannot be read, or is not a class file
     */
    public static List<JavaType> read(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<Path> files;
        try (Stream<Path> all = Files.walk(folder)) {
            files = all.filter(ClassFolder::isTopLevel).toList();
        }
        List<JavaType> types = new ArrayList<>();
        for (Path file : files) {
            try {
                types.add(ClassReader.read(Files.readAllBytes(file)));
            } catch (IllegalArgumentException e) {
                throw new IOException(file + " is not a class file that this Java can read.", e);
            }
        }
        types.sort(Comparator.comparing(JavaType::fullName));
        return List.copyOf(types);
    }

    /**
     * Whether a file has a top-level type. A nested class has a {@code $} in its name.
     *
     * @param file the file
     * @return false also for {@code package-info} and {@code module-info}
     */
    private static boolean isTopLevel(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(CLASS_FILE) && name.indexOf('$', 1) < 0 && name.indexOf('-') < 0;
    }
}
