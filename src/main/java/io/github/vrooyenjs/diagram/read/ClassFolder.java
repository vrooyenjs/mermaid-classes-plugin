package io.github.vrooyenjs.diagram.read;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Reads each class in a folder of compiled classes, such as {@code target/classes}. */
public final class ClassFolder {

    /** How the name of a class file ends. */
    private static final String CLASS_FILE = ".class";

    /** Not used: this class has only static methods. */
    private ClassFolder() {}

    /**
     * Reads the top-level types, and the packages that all classes name.
     *
     * @param folder the folder
     * @return the classes; empty if there is no folder
     * @throws IOException if a file cannot be read, or is not a class file
     */
    public static ProjectClasses read(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return new ProjectClasses(List.of(), Map.of());
        }
        List<Path> files;
        try (Stream<Path> all = Files.walk(folder)) {
            files = all.filter(ClassFolder::isClass).toList();
        }
        List<JavaType> types = new ArrayList<>();
        Map<String, Set<String>> uses = new HashMap<>();
        for (Path file : files) {
            try {
                ClassModel model = ClassFile.of().parse(Files.readAllBytes(file));
                String home = model.thisClass().asSymbol().packageName();
                uses.computeIfAbsent(home, name -> new HashSet<>()).addAll(PackageNames.of(model));
                if (isTopLevel(file)) {
                    types.add(ClassReader.read(model));
                }
            } catch (IllegalArgumentException e) {
                throw new IOException(file + " is not a class file that this Java can read.", e);
            }
        }
        types.sort(Comparator.comparing(JavaType::fullName));
        return new ProjectClasses(types, uses);
    }

    /**
     * Whether a file has a class.
     *
     * @param file the file
     * @return false also for {@code package-info} and {@code module-info}
     */
    private static boolean isClass(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(CLASS_FILE) && name.indexOf('-') < 0;
    }

    /**
     * Whether a class file has a top-level type. A nested class has a {@code $} in its name.
     *
     * @param file the file
     * @return false for a nested class
     */
    private static boolean isTopLevel(Path file) {
        return String.valueOf(file.getFileName()).indexOf('$', 1) < 0;
    }
}
