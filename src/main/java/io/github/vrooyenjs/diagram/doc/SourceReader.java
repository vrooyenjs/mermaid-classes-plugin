package io.github.vrooyenjs.diagram.doc;

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WildcardTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import io.github.vrooyenjs.diagram.read.JavaType;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** Reads the comments in the source files of a project. It parses the files, and compiles none. */
public final class SourceReader extends TreePathScanner<Void, String> {

    /** The name that the compiler gives a constructor. */
    private static final String CONSTRUCTOR = "<init>";

    /** Finds the comment of a type or a member. */
    private final DocTrees trees;

    /** Finds the types that a comment names. */
    private final TypeFinder finder;

    /** Gets the comments. */
    private final ProjectDocs docs;

    /**
     * Makes a reader for one file.
     *
     * @param trees finds the comments
     * @param finder finds the types that a comment names
     * @param docs gets the comments
     */
    private SourceReader(DocTrees trees, TypeFinder finder, ProjectDocs docs) {
        super();
        this.trees = trees;
        this.finder = finder;
        this.docs = docs;
    }

    /**
     * Reads the comments. A file with an error gives those that the parser finds.
     *
     * @param folders the folders with the source files; one that does not exist has no files
     * @param encoding the encoding of the files
     * @param types the types that the page shows, with the members that it shows
     * @return the comments
     * @throws IOException if a file cannot be read, or this Java has no compiler
     */
    public static ProjectDocs read(
            Collection<Path> folders, Charset encoding, Collection<JavaType> types)
            throws IOException {
        ProjectDocs docs = new ProjectDocs();
        List<Path> files = new ArrayList<>();
        for (Path folder : folders) {
            if (Files.isDirectory(folder)) {
                try (Stream<Path> all = Files.walk(folder)) {
                    all.filter(SourceReader::isSource).sorted().forEach(files::add);
                }
            }
        }
        if (files.isEmpty()) {
            return docs;
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IOException("This Java has no compiler to read the source. Use a JDK.");
        }
        // The compiler of the project reports the errors, so they do not show here.
        DiagnosticCollector<JavaFileObject> errors = new DiagnosticCollector<>();
        try (StandardJavaFileManager manager =
                compiler.getStandardFileManager(errors, Locale.ROOT, encoding)) {
            JavacTask task =
                    (JavacTask)
                            compiler.getTask(
                                    Writer.nullWriter(),
                                    manager,
                                    errors,
                                    List.of("-proc:none"),
                                    null,
                                    manager.getJavaFileObjectsFromPaths(files));
            List<CompilationUnitTree> units = new ArrayList<>();
            task.parse().forEach(units::add);
            Map<String, JavaType> shown =
                    types.stream().collect(Collectors.toMap(JavaType::fullName, type -> type));
            Set<String> all = new HashSet<>(shown.keySet());
            for (CompilationUnitTree unit : units) {
                String packageName = TypeFinder.packageOf(unit);
                unit.getTypeDecls().forEach(type -> addNames(type, packageName, all));
            }
            DocTrees trees = DocTrees.instance(task);
            for (CompilationUnitTree unit : units) {
                new SourceReader(trees, new TypeFinder(unit, all, shown), docs)
                        .scan(unit, TypeFinder.packageOf(unit));
            }
        }
        return docs;
    }

    /**
     * Whether a file can have types.
     *
     * @param file the file
     * @return false also for {@code package-info} and {@code module-info}
     */
    private static boolean isSource(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(".java") && name.indexOf('-') < 0 && Files.isRegularFile(file);
    }

    /**
     * Adds the names of a type and the types inside it.
     *
     * @param tree the type, or another member of a type
     * @param outer the full name of what is around it
     * @param names gets the full names
     */
    private static void addNames(Tree tree, String outer, Set<String> names) {
        if (tree instanceof ClassTree type) {
            String name = TypeFinder.join(outer, type.getSimpleName().toString());
            names.add(name);
            type.getMembers().forEach(member -> addNames(member, name, names));
        }
    }

    /**
     * Reads a type and its members. The comment of a record also describes its fields.
     *
     * @param tree the type
     * @param outer the full name of what is around it
     * @return nothing
     */
    @Override
    public Void visitClass(ClassTree tree, String outer) {
        String type = TypeFinder.join(outer, tree.getSimpleName().toString());
        DocCommentTree doc = trees.getDocCommentTree(getCurrentPath());
        Set<String> components = new HashSet<>();
        if (doc != null) {
            if (tree.getKind() == Tree.Kind.RECORD) {
                doc.getBlockTags().stream()
                        .filter(ParamTree.class::isInstance)
                        .map(ParamTree.class::cast)
                        .filter(param -> !param.isTypeParameter())
                        .forEach(param -> {
                            String name = param.getName().toString();
                            components.add(name);
                            docs.addField(
                                    type,
                                    name,
                                    DocWriter.write(param.getDescription(), finder, type));
                        });
            }
            docs.addType(type, DocWriter.write(doc, finder, type, components));
        }
        return super.visitClass(tree, type);
    }

    /**
     * Reads a field.
     *
     * @param tree the field
     * @param type the full name of its type
     * @return nothing
     */
    @Override
    public Void visitVariable(VariableTree tree, String type) {
        String text = textOf(type);
        if (!text.isEmpty()) {
            docs.addField(type, tree.getName().toString(), text);
        }
        return null;
    }

    /**
     * Reads a method. It does not read the types inside it.
     *
     * @param tree the method
     * @param type the full name of its type
     * @return nothing
     */
    @Override
    public Void visitMethod(MethodTree tree, String type) {
        String name = tree.getName().toString();
        docs.addMethod(
                type,
                CONSTRUCTOR.equals(name) ? type.substring(type.lastIndexOf('.') + 1) : name,
                tree.getParameters().stream()
                        .map(parameter -> nameOf(parameter.getType()))
                        .toList(),
                textOf(type));
        return null;
    }

    /**
     * Skips a block of code that starts a class or an object.
     *
     * @param tree the block
     * @param type the full name of its type
     * @return nothing
     */
    @Override
    public Void visitBlock(BlockTree tree, String type) {
        return null;
    }

    /**
     * Writes the comment of the member that the reader is at.
     *
     * @param type the full name of its type
     * @return the HTML; empty for no comment
     */
    private String textOf(String type) {
        DocCommentTree doc = trees.getDocCommentTree(getCurrentPath());
        return doc == null ? "" : DocWriter.write(doc, finder, type, Set.of());
    }

    /**
     * The name of a type, in the form that a compiled class gives.
     *
     * @param type the type
     * @return for example {@code Entry<String, Order[]>}
     */
    private static String nameOf(Tree type) {
        return switch (type) {
            case AnnotatedTypeTree annotated -> nameOf(annotated.getUnderlyingType());
            case ArrayTypeTree array -> nameOf(array.getType()) + "[]";
            case MemberSelectTree member -> member.getIdentifier().toString();
            case ParameterizedTypeTree generic ->
                    generic.getTypeArguments().stream()
                            .map(SourceReader::nameOf)
                            .collect(
                                    Collectors.joining(", ", nameOf(generic.getType()) + "<", ">"));
            case WildcardTree wildcard ->
                    switch (wildcard.getKind()) {
                        case EXTENDS_WILDCARD -> "? extends " + nameOf(wildcard.getBound());
                        case SUPER_WILDCARD -> "? super " + nameOf(wildcard.getBound());
                        default -> "?";
                    };
            default -> type.toString();
        };
    }
}
