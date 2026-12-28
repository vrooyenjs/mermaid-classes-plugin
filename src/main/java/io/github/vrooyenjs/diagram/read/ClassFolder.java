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
        Map<Path, ClassModel> topLevel = new HashMap<>();
        Map<String, Set<String>> names = new HashMap<>();
        for (Path file : files) {
            try {
                ClassModel model = ClassFile.of().parse(Files.readAllBytes(file));
                String home = TypeNames.nameOf(model.thisClass().asSymbol());
                names.computeIfAbsent(home, name -> new HashSet<>()).addAll(TypeNames.of(model));
                if (isTopLevel(file)) {
                    topLevel.put(file, model);
                }
            } catch (IllegalArgumentException e) {
                throw unreadable(file, e);
            }
        }
        List<JavaType> types = new ArrayList<>();
        for (Map.Entry<Path, ClassModel> entry : topLevel.entrySet()) {
            try {
                ClassModel model = entry.getValue();
                String home = TypeNames.nameOf(model.thisClass().asSymbol());
                types.add(ClassReader.read(model, names.get(home)));
            } catch (IllegalArgumentException e) {
                throw unreadable(entry.getKey(), e);
            }
        }
        types.sort(Comparator.comparing(JavaType::fullName));
        Map<String, Set<String>> uses = new HashMap<>();
        names.forEach((home, others) -> {
            Set<String> packages = uses.computeIfAbsent(packageOf(home), name -> new HashSet<>());
            others.forEach(other -> packages.add(packageOf(other)));
        });
        return new ProjectClasses(types, uses);
    }

    /**
     * Makes the error for a file that is not a class file.
     *
     * @param file the file
     * @param cause what is wrong
     * @return the error
     */
    private static IOException unreadable(Path file, IllegalArgumentException cause) {
        return new IOException(file + " is not a class file that this Java can read.", cause);
    }

    /**
     * The package of a type.
     *
     * @param fullName the type
     * @return the package; empty for the package with no name
     */
    private static String packageOf(String fullName) {
        int dot = fullName.lastIndexOf('.');
        return dot < 0 ? "" : fullName.substring(0, dot);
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
