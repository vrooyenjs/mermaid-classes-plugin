package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Annotation;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MethodTypeEntry;
import java.lang.classfile.constantpool.NameAndTypeEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the packages that one compiled class names, also in the code of its methods. */
final class PackageNames {

    /** The package of a class in a descriptor or a signature, such as {@code Lshop/Order;}. */
    private static final Pattern IN_DESCRIPTOR =
            Pattern.compile("L([^;:<>\\[./]+(?:/[^;:<>\\[./]+)*)/");

    /** How the descriptor of an array starts. */
    private static final String ARRAY = "[";

    /** The packages found so far. */
    private final Set<String> found = new HashSet<>();

    /** Makes an empty set of packages. */
    private PackageNames() {}

    /**
     * Finds the packages.
     *
     * @param model the class
     * @return the packages, also its own; not the package with no name
     */
    static Set<String> of(ClassModel model) {
        PackageNames names = new PackageNames();
        for (PoolEntry entry : model.constantPool()) {
            switch (entry) {
                case ClassEntry type -> names.addClass(type.asInternalName());
                case NameAndTypeEntry member -> names.addDescriptor(member.type().stringValue());
                case MethodTypeEntry type -> names.addDescriptor(type.descriptor().stringValue());
                default -> {
                    // A text or a number names no package.
                }
            }
        }
        names.addDeclaration(model);
        for (FieldModel field : model.fields()) {
            names.addDescriptor(field.fieldType().stringValue());
            names.addDeclaration(field);
        }
        for (MethodModel method : model.methods()) {
            names.addDescriptor(method.methodType().stringValue());
            names.addDeclaration(method);
        }
        return Set.copyOf(names.found);
    }

    /**
     * Adds the type arguments and the annotations of a class, a field or a method.
     *
     * @param element the class, the field or the method
     */
    private void addDeclaration(AttributedElement element) {
        element.findAttribute(Attributes.signature())
                .ifPresent(attribute -> addDescriptor(attribute.signature().stringValue()));
        element.findAttribute(Attributes.runtimeVisibleAnnotations())
                .ifPresent(attribute -> addAnnotations(attribute.annotations()));
        element.findAttribute(Attributes.runtimeInvisibleAnnotations())
                .ifPresent(attribute -> addAnnotations(attribute.annotations()));
    }

    /**
     * Adds the packages of annotations.
     *
     * @param annotations the annotations
     */
    private void addAnnotations(List<Annotation> annotations) {
        for (Annotation annotation : annotations) {
            addDescriptor(annotation.className().stringValue());
        }
    }

    /**
     * Adds the package of a class.
     *
     * @param name such as {@code shop/Order}, or a descriptor for an array
     */
    private void addClass(String name) {
        if (name.startsWith(ARRAY)) {
            addDescriptor(name);
        } else if (name.indexOf('/') >= 0) {
            found.add(name.substring(0, name.lastIndexOf('/')).replace('/', '.'));
        }
    }

    /**
     * Adds each package in a descriptor or a signature.
     *
     * @param text such as {@code (Lshop/Order;I)V}
     */
    private void addDescriptor(String text) {
        Matcher matcher = IN_DESCRIPTOR.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1).replace('/', '.'));
        }
    }
}
