package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Knows which nested types a diagram shows. Each class has a home: itself, or a type around it. */
final class TypeHomes {

    /** What the compiler puts between the names of a class and its nested class. */
    private static final char NESTED = '$';

    /** The nested types that a diagram shows, by their binary names. */
    private final Set<String> shown = new HashSet<>();

    /**
     * Selects the nested types to show.
     *
     * @param models the classes of the project
     * @param nested which nested types to show
     */
    TypeHomes(Collection<ClassModel> models, NestedTypes nested) {
        Map<String, ClassModel> members = new HashMap<>();
        Set<String> variants = new HashSet<>();
        for (ClassModel model : models) {
            String name = binaryNameOf(model.thisClass().asSymbol());
            if (isMember(model)) {
                members.put(name, model);
            }
            // The compiler also seals an enum whose values have classes of their own.
            if (!model.flags().has(AccessFlag.ENUM)) {
                model.findAttribute(Attributes.permittedSubclasses())
                        .ifPresent(attribute -> {
                            variants.add(name);
                            attribute
                                    .permittedSubclasses()
                                    .forEach(type -> variants.add(binaryNameOf(type.asSymbol())));
                        });
            }
        }
        for (String name : members.keySet()) {
            boolean selected =
                    nested == NestedTypes.ALL
                            || nested == NestedTypes.VARIANTS && variants.contains(name);
            if (selected && isInMembers(name, members.keySet())) {
                shown.add(name);
            }
        }
    }

    /**
     * The name of a class as the class loader knows it.
     *
     * @param type the class
     * @return for example {@code java.util.Map$Entry}
     */
    static String binaryNameOf(ClassDesc type) {
        String descriptor = type.descriptorString();
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
    }

    /**
     * Finds the type that a diagram shows for a class.
     *
     * @param type the class
     * @return the full name, for example {@code shop.Shape.Circle}
     */
    String of(ClassDesc type) {
        String name = binaryNameOf(type);
        while (!shown.contains(name) && isNested(name)) {
            name = around(name);
        }
        return name.replace(NESTED, '.');
    }

    /**
     * Whether a diagram shows a class itself, and not a type around it.
     *
     * @param type the class
     * @return true if it is its own home
     */
    boolean shows(ClassDesc type) {
        String name = binaryNameOf(type);
        return shown.contains(name) || !isNested(name);
    }

    /**
     * Whether two classes are in the same top-level class.
     *
     * @param first a class
     * @param second the other class
     * @return true if one is around the other, or the same class is around both
     */
    static boolean areTogether(ClassDesc first, ClassDesc second) {
        return outermost(binaryNameOf(first)).equals(outermost(binaryNameOf(second)));
    }

    /**
     * Finds the top-level class.
     *
     * @param name the binary name of a class
     * @return the binary name of the class around all others
     */
    private static String outermost(String name) {
        String outer = name;
        while (isNested(outer)) {
            outer = around(outer);
        }
        return outer;
    }

    /**
     * Whether each class around a class has a name that belongs to a class.
     *
     * @param name the binary name of the class
     * @param members the binary names of the nested classes that belong to a class
     * @return false for a class inside a method or inside a class with no name
     */
    private static boolean isInMembers(String name, Set<String> members) {
        String outer = name;
        while (isNested(outer)) {
            if (!members.contains(outer)) {
                return false;
            }
            outer = around(outer);
        }
        return true;
    }

    /**
     * Whether a class is a nested one that belongs to a class, and has a name.
     *
     * @param model the class
     * @return false for a top-level class, and for one inside a method
     */
    private static boolean isMember(ClassModel model) {
        return model.findAttribute(Attributes.innerClasses()).stream()
                .flatMap(attribute -> attribute.classes().stream())
                .filter(info -> info.innerClass().equals(model.thisClass()))
                .anyMatch(TypeHomes::belongsToClass);
    }

    /**
     * Whether a nested class belongs to a class.
     *
     * @param info what the class file says about it
     * @return true if it has a name and a class around it
     */
    private static boolean belongsToClass(InnerClassInfo info) {
        return info.outerClass().isPresent()
                && info.innerName().isPresent()
                && !info.has(AccessFlag.SYNTHETIC);
    }

    /**
     * Whether a name is that of a nested class. A class can also have {@code $} as its first
     * letter.
     *
     * @param name the binary name
     * @return true if there is a class around it
     */
    private static boolean isNested(String name) {
        return name.lastIndexOf(NESTED) > name.lastIndexOf('.') + 1;
    }

    /**
     * The class around a nested class.
     *
     * @param name the binary name of the nested class
     * @return the binary name of the class around it
     */
    private static String around(String name) {
        return name.substring(0, name.lastIndexOf(NESTED));
    }
}
