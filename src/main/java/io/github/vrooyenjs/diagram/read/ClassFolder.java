package io.github.vrooyenjs.diagram.read;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
     * Reads the types, and the packages that all classes name.
     *
     * @param folder the folder
     * @param nested which nested types to give
     * @param patterns the types to show; the uses that the other types make do not count
     * @return the classes; empty if there is no folder
     * @throws IOException if a file cannot be read, or is not a class file
     */
    public static ProjectClasses read(Path folder, NestedTypes nested, TypePatterns patterns)
            throws IOException {
        if (!Files.isDirectory(folder)) {
            return new ProjectClasses(List.of(), Map.of());
        }
        List<Path> files;
        try (Stream<Path> all = Files.walk(folder)) {
            files = all.filter(ClassFolder::isClass).toList();
        }
        Map<Path, ClassModel> models = new LinkedHashMap<>();
        Map<Path, Set<ClassDesc>> named = new HashMap<>();
        for (Path file : files) {
            try {
                ClassModel model = ClassFile.of().parse(Files.readAllBytes(file));
                models.put(file, model);
                named.put(file, TypeNames.of(model));
            } catch (IllegalArgumentException e) {
                throw unreadable(file, e);
            }
        }
        TypeHomes homes = new TypeHomes(models.values(), nested);
        Map<String, Set<String>> names = new HashMap<>();
        Map<String, Set<String>> packageUses = new HashMap<>();
        for (Map.Entry<Path, ClassModel> entry : models.entrySet()) {
            ClassDesc self = entry.getValue().thisClass().asSymbol();
            if (isLeftOut(self, homes, patterns)) {
                continue;
            }
            Set<String> types = names.computeIfAbsent(homes.of(self), name -> new HashSet<>());
            Set<String> packages =
                    packageUses.computeIfAbsent(self.packageName(), name -> new HashSet<>());
            for (ClassDesc type : named.get(entry.getKey())) {
                if (!isLeftOut(type, homes, patterns)) {
                    types.add(homes.of(type));
                    packages.add(type.packageName());
                }
            }
        }
        List<JavaType> types = new ArrayList<>();
        for (Map.Entry<Path, ClassModel> entry : models.entrySet()) {
            ClassDesc self = entry.getValue().thisClass().asSymbol();
            if (homes.shows(self) && !isLeftOut(self, homes, patterns)) {
                try {
                    types.add(ClassReader.read(entry.getValue(), homes, names.get(homes.of(self))));
                } catch (IllegalArgumentException e) {
                    throw unreadable(entry.getKey(), e);
                }
            }
        }
        types.sort(Comparator.comparing(JavaType::fullName));
        return new ProjectClasses(types, packageUses);
    }

    /**
     * Whether the diagrams leave a class out.
     *
     * @param type the class
     * @param homes the types that a diagram shows
     * @param patterns the types to show
     * @return true if they leave out the type that stands for the class
     */
    private static boolean isLeftOut(ClassDesc type, TypeHomes homes, TypePatterns patterns) {
        return patterns.leaveOut(type.packageName(), homes.of(type));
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
     * Whether a file has a class.
     *
     * @param file the file
     * @return false also for {@code package-info} and {@code module-info}
     */
    private static boolean isClass(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(CLASS_FILE) && name.indexOf('-') < 0;
    }
}
