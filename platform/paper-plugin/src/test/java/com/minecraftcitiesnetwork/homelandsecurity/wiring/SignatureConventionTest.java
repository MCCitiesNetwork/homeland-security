package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.RecordComponentVisitor;
import org.objectweb.asm.Type;
import org.objectweb.asm.TypePath;
import org.objectweb.asm.TypeReference;
import org.objectweb.asm.signature.SignatureReader;
import org.objectweb.asm.signature.SignatureVisitor;

/**
 * Reads the bytecode of every main class and holds three rules of its shape that no compiler checks.
 * <p>
 * Every reference-typed parameter, return type, record component and field carries
 * {@code org.jetbrains.annotations.NotNull} or {@code Nullable}. They are kept in the class file, so a
 * missing one can be found there. Only those two annotation types count, matched by their full name,
 * and only when they annotate the type itself: an annotation on a type argument or an array's element
 * says nothing about the value. A declaration without one leaves the next reader guessing, and the
 * guess is what a NullPointerException is made of.
 * <p>
 * Left out, because nobody wrote them or they cannot say: what the compiler adds (synthetic members,
 * an enum's {@code values} and {@code valueOf}, a record's accessors, which carry their component's
 * annotation, the leading and captured constructor parameters of an enum, inner, local and anonymous
 * class), the elements of an annotation type and the methods {@code Object} fixes. A
 * {@code @ConfigSerializable} type is read like any other: each of its keys is required, and a blank
 * key reads as the empty value of its kind.
 * <p>
 * A class with nothing but static methods cannot be extended or built: it is {@code final} with a
 * private constructor.
 * <p>
 * A parameter, return type or record component is {@code @Nullable} only where the plugin does not choose
 * the shape: a database type and a method that overrides one declared outside the plugin. A
 * {@code @ConfigSerializable} type is held to this too, since no key of one reads as null. Anywhere else
 * a value that may be absent is an {@code Optional}, an empty value or an overload. A field may still be {@code @Nullable}, and the type arguments and array
 * elements of a signature are not read.
 */
class SignatureConventionTest {

    private static final Set<String> NULLNESS = Set.of("Lorg/jetbrains/annotations/NotNull;", "Lorg/jetbrains/annotations/Nullable;");
    private static final String NULLABLE = "Lorg/jetbrains/annotations/Nullable;";
    private static final Pattern ANONYMOUS = Pattern.compile("\\$\\d+$");
    private static final Pattern MAPPER_STATEMENT = Pattern.compile("Lorg/apache/ibatis/annotations/(Select|Insert|Update|Delete)(Provider)?;");
    private static final String PLUGIN_PACKAGE = "com/minecraftcitiesnetwork/homelandsecurity/";
    // A MyBatis type handler turns a column's value into a Java one, and a column may hold null.
    private static final String TYPE_HANDLER = "org/apache/ibatis/type/TypeHandler";
    // Set by the Gradle test task: the jars the main classes compiled against, the soft dependencies among them.
    private static final String COMPILE_CLASSPATH = "homelandsecurity.mainCompileClasspath";

    /*
     * The database types, by class name: what may carry a nullable column. A class is here when MyBatis
     * builds it from a row or reads it into a statement, one component per column or parameter, or when
     * it turns a stored column's value into the plugin's own. A nullable column is a fact about stored
     * data. A class is listed only while it has a nullable member: the test fails on a name with none.
     * A class that only builds rows into the plugin's objects, or holds them on the way, is not.
     * Mapper interfaces are found by their statement annotations, the neutral interface each one extends by
     * that, and type handlers by what they implement. A mapper is exempt for its parameters only: a
     * select that may find no row returns an Optional.
     */
    private static final Set<String> DATABASE_TYPES = new TreeSet<>(List.of(
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.StepInNoticeEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.record.CaptureHistoryEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope",
            "com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressSessionEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationSessionAwardEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.PlayerCorpseClueEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidChargeEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.TameableCorpseClueEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryEntity",
            "com.minecraftcitiesnetwork.homelandsecurity.database.DamageType"
    ));

    private static List<ClassReader> classes;

    @BeforeAll
    static void scanOnce() throws IOException {
        classes = pluginClasses();
    }

    @Test
    @DisplayName("every reference-typed parameter, return type, record component and field says whether it may be null")
    void everyDeclarationSaysWhetherItMayBeNull() {
        Set<String> missing = new TreeSet<>();
        for (ClassReader reader : classes) {
            reader.accept(new NullnessVisitor(missing), ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
        }
        // Joined, since a list is cut short in the failure message past a thousand entries.
        Assertions.assertThat(String.join("\n", missing))
                .as("%d declarations do not say whether a value may be null. Add @NotNull or @Nullable.", missing.size())
                .isEmpty();
    }

    @Test
    @DisplayName("a class of static methods is final with a private constructor")
    void aClassOfStaticMethodsIsFinalAndCannotBeBuilt() {
        Set<String> open = new TreeSet<>();
        for (ClassReader reader : classes) {
            reader.accept(new UtilityShapeVisitor(open), ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
        }
        Assertions.assertThat(open)
                .as("Make each of these final and give it a private constructor.")
                .isEmpty();
    }

    @Test
    @DisplayName("a primitive record component or field carries no nullness annotation and no @Required")
    void aPrimitiveSaysNothingAboutNull() {
        Set<String> marked = new TreeSet<>();
        for (ClassReader reader : classes) {
            reader.accept(new PrimitiveMarkVisitor(marked), ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
        }
        Assertions.assertThat(marked)
                .as("A primitive is never null, and a key read as one is never missing to Configurate. Remove these annotations.")
                .isEmpty();
    }

    @Test
    @DisplayName("a parameter, return type or record component is @Nullable only in a database type or a framework's signature")
    void nullableOnlyWhereThePluginDoesNotChooseTheShape() throws IOException {
        Set<String> found = new TreeSet<>();
        Set<String> scanned = new TreeSet<>();
        Set<String> exemptionsUsed = new TreeSet<>();
        try (URLClassLoader compiledAgainst = compileClasspath()) {
            Ancestry ancestry = new Ancestry(classes, compiledAgainst);
            Set<String> contracts = mapperContracts();
            for (ClassReader reader : classes) {
                scanned.add(reader.getClassName().replace('/', '.'));
                reader.accept(new NullableVisitor(ancestry, contracts, found, exemptionsUsed), ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
            }
            Assertions.assertThat(ancestry.unreadable())
                    .as("These types are ancestors of plugin classes and could not be read, so no override of theirs can be told apart."
                            + " Run the test through Gradle, which hands it the compile classpath.")
                    .isEmpty();
        }
        Assertions.assertThat(scanned)
                .as("Every database type the rule exempts is a class of the plugin. Remove a name that has gone.")
                .containsAll(DATABASE_TYPES);
        Assertions.assertThat(exemptionsUsed)
                .as("Every database type the rule exempts has a @Nullable member to be exempt for. Remove a name that has none.")
                .containsExactlyInAnyOrderElementsOf(DATABASE_TYPES);
        Assertions.assertThat(String.join("\n", found))
                .as("%d signatures say a value may be null where the plugin chooses the shape."
                        + " Return an Optional or an empty value, and take a @NotNull parameter or an overload.", found.size())
                .isEmpty();
    }

    @Test
    @DisplayName("no signature or field says a type argument may be null: an absent value is an Optional")
    void noTypeArgumentIsNullable() {
        List<String> found = new ArrayList<>();
        classes.forEach(reader -> reader.accept(new TypeArgumentVisitor(found), ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES));
        Assertions.assertThat(String.join("\n", found))
                .as("%d declarations carry a @Nullable inside a type argument, such as CompletableFuture<@Nullable T>."
                        + " Say CompletableFuture<Optional<T>>, or an empty value of the type.", found.size())
                .isEmpty();
    }

    /**
     * The neutral mapper interfaces: each one a mapper with its statements extends. It declares the
     * same methods with no SQL, so it binds and returns what the columns hold as its engine's does.
     */
    private static Set<String> mapperContracts() {
        Set<String> contracts = new HashSet<>();
        for (ClassReader reader : classes) {
            StatementVisitor statements = new StatementVisitor();
            reader.accept(statements, ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
            if (statements.isMapper) {
                contracts.addAll(Arrays.asList(reader.getInterfaces()));
            }
        }
        return contracts;
    }

    /** Whether a class is an interface with a MyBatis statement on one of its methods. */
    private static final class StatementVisitor extends ClassVisitor {

        private boolean isInterface;
        private boolean isMapper;

        StatementVisitor() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    isMapper |= isInterface && MAPPER_STATEMENT.matcher(annotationDescriptor).matches();
                    return null;
                }
            };
        }
    }

    /** A loader over the jars the main classes compiled against, falling back to the test's own classpath. */
    private static URLClassLoader compileClasspath() {
        URL[] jars = Arrays.stream(System.getProperty(COMPILE_CLASSPATH, "").split(File.pathSeparator))
                .filter(entry -> !entry.isBlank())
                .map(SignatureConventionTest::toUrl)
                .toArray(URL[]::new);
        return new URLClassLoader(jars, SignatureConventionTest.class.getClassLoader());
    }

    private static URL toUrl(String path) {
        try {
            return new File(path).toURI().toURL();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("A compile classpath entry is not a path: " + path, e);
        }
    }

    private static List<ClassReader> pluginClasses() throws IOException {
        List<ClassReader> readers = new ArrayList<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                try (InputStream in = type.getResource().open()) {
                    readers.add(new ClassReader(in));
                }
            }
        }
        Assertions.assertThat(readers).as("the scan found the plugin's classes").hasSizeGreaterThan(1000);
        return readers;
    }

    private static boolean isReference(Type type) {
        return type.getSort() == Type.OBJECT || type.getSort() == Type.ARRAY;
    }

    /** Whether an annotation says, of the type it sits on and not of a part of it, that it may or may not be null. */
    private static boolean statesNullness(String descriptor, TypePath typePath) {
        return typePath == null && NULLNESS.contains(descriptor);
    }

    /** Finds a nullness annotation or {@code @Required} on a primitive record component or field. */
    private static final class PrimitiveMarkVisitor extends ClassVisitor {

        private static final Set<String> MARKS = Set.of("Lorg/jetbrains/annotations/NotNull;", "Lorg/jetbrains/annotations/Nullable;",
                "Lorg/spongepowered/configurate/objectmapping/meta/Required;");

        private final Set<String> marked;
        private String className;

        PrimitiveMarkVisitor(Set<String> marked) {
            super(Opcodes.ASM9);
            this.marked = marked;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            className = name.replace('/', '.');
        }

        @Override
        public RecordComponentVisitor visitRecordComponent(String name, String descriptor, String signature) {
            if (isReference(Type.getType(descriptor))) {
                return null;
            }
            String where = className + " record component " + name;
            return new RecordComponentVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    note(annotationDescriptor, where);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    note(annotationDescriptor, where);
                    return null;
                }
            };
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            if (isReference(Type.getType(descriptor))) {
                return null;
            }
            String where = className + " field " + name;
            return new FieldVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    note(annotationDescriptor, where);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    note(annotationDescriptor, where);
                    return null;
                }
            };
        }

        private void note(String annotationDescriptor, String where) {
            if (MARKS.contains(annotationDescriptor)) {
                marked.add(where + " carries " + Type.getType(annotationDescriptor).getClassName());
            }
        }
    }

    private static final class NullnessVisitor extends ClassVisitor {

        private final Set<String> missing;
        private String className;
        private String internalName;
        private boolean isRecord;
        private boolean isEnum;
        private boolean isExempt;
        private boolean isAnonymous;
        private boolean isInner;
        private boolean isLocal;
        private String enclosingOwner;
        private int capturedFields;
        private final Set<String> accessors = new TreeSet<>();

        NullnessVisitor(Set<String> missing) {
            super(Opcodes.ASM9);
            this.missing = missing;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            internalName = name;
            className = name.replace('/', '.');
            isRecord = (access & Opcodes.ACC_RECORD) != 0;
            isEnum = (access & Opcodes.ACC_ENUM) != 0;
            // An annotation type's elements are methods nobody gives parameters or a null.
            isExempt = (access & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_ANNOTATION)) != 0;
            isAnonymous = ANONYMOUS.matcher(name).find();
        }

        @Override
        public void visitOuterClass(String owner, String name, String descriptor) {
            enclosingOwner = owner;
        }

        @Override
        public void visitInnerClass(String name, String outerName, String innerName, int access) {
            if (!name.equals(internalName)) {
                return;
            }
            if (outerName != null && (access & Opcodes.ACC_STATIC) == 0) {
                isInner = true;
            }
            // A local class has a name and no enclosing class; an anonymous one has no name.
            if (outerName == null && innerName != null) {
                isLocal = true;
            }
        }

        @Override
        public RecordComponentVisitor visitRecordComponent(String name, String descriptor, String signature) {
            accessors.add(name + "()" + descriptor);
            if (isExempt || !isReference(Type.getType(descriptor))) {
                return null;
            }
            boolean[] annotated = {false};
            return new RecordComponentVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    annotated[0] |= statesNullness(annotationDescriptor, null);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    annotated[0] |= statesNullness(annotationDescriptor, typePath);
                    return null;
                }

                @Override
                public void visitEnd() {
                    if (!annotated[0]) {
                        missing.add(className + " record component " + name);
                    }
                }
            };
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            // A local class's captured variables are synthetic fields named val$x, one constructor parameter each.
            if ((access & Opcodes.ACC_SYNTHETIC) != 0 && name.startsWith("val$")) {
                capturedFields++;
            }
            // An enum constant is the enum itself, and a synthetic field is the compiler's.
            if (isExempt || (access & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_ENUM)) != 0 || !isReference(Type.getType(descriptor))) {
                return null;
            }
            boolean[] annotated = {false};
            return new FieldVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    annotated[0] |= statesNullness(annotationDescriptor, null);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    annotated[0] |= statesNullness(annotationDescriptor, typePath);
                    return null;
                }

                @Override
                public void visitEnd() {
                    if (!annotated[0]) {
                        missing.add(className + "#" + name + " field");
                    }
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            if (isExempt || (access & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) {
                return null;
            }
            Type[] parameters = Type.getArgumentTypes(descriptor);
            Type returns = Type.getReturnType(descriptor);
            boolean constructor = name.equals("<init>");
            // What the compiler writes for an enum is not a signature anybody wrote.
            if (isEnum && ((name.equals("values") && descriptor.equals("()[L" + internalName + ";"))
                    || (name.equals("valueOf") && descriptor.equals("(Ljava/lang/String;)L" + internalName + ";")))) {
                return null;
            }
            // An anonymous class's constructor is the compiler's, and takes what its body captured.
            if (isAnonymous && constructor) {
                return null;
            }
            // Fixed by java.lang.Object, and never null-annotated there.
            if ((name.equals("equals") && descriptor.equals("(Ljava/lang/Object;)Z"))
                    || (name.equals("toString") && parameters.length == 0)) {
                return null;
            }
            // A record's own accessor carries its component's annotation, which is checked on the component.
            boolean accessor = isRecord && accessors.contains(name + descriptor);
            // Parameters the source declares, indexed from the first one it declares.
            BitSet annotatedDeclared = new BitSet();
            boolean[] returnAnnotated = {!isReference(returns) || constructor || accessor};
            int[] annotable = {parameters.length};
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitAnnotableParameterCount(int parameterCount, boolean visible) {
                    annotable[0] = Math.min(annotable[0], parameterCount);
                }

                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    returnAnnotated[0] |= statesNullness(annotationDescriptor, null);
                    return null;
                }

                @Override
                public AnnotationVisitor visitParameterAnnotation(int parameter, String annotationDescriptor, boolean visible) {
                    if (statesNullness(annotationDescriptor, null)) {
                        annotatedDeclared.set(parameter);
                    }
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    if (!statesNullness(annotationDescriptor, typePath)) {
                        return null;
                    }
                    TypeReference reference = new TypeReference(typeRef);
                    if (reference.getSort() == TypeReference.METHOD_RETURN) {
                        returnAnnotated[0] = true;
                    } else if (reference.getSort() == TypeReference.METHOD_FORMAL_PARAMETER) {
                        annotatedDeclared.set(reference.getFormalParameterIndex());
                    }
                    return null;
                }

                @Override
                public void visitEnd() {
                    String method = className + "#" + name + descriptor;
                    if (!returnAnnotated[0]) {
                        missing.add(method + " return");
                    }
                    int captured = constructor && isLocal ? capturedFields : 0;
                    int leading = constructor ? leadingParameters(parameters, annotable[0], captured) : 0;
                    for (int i = leading; i < parameters.length - captured; i++) {
                        if (isReference(parameters[i]) && !annotatedDeclared.get(i - leading)) {
                            missing.add(method + " parameter " + (i - leading));
                        }
                    }
                }
            };
        }

        /**
         * How many constructor parameters come before the declared ones: an enum's name and ordinal, the
         * instance an inner or local class lives in. Parameter annotations number the declared parameters
         * only, so with any of them the answer is what they leave over. Without, it is worked out from
         * what kind of class this is.
         */
        private int leadingParameters(Type[] parameters, int annotable, int captured) {
            if (annotable < parameters.length) {
                return parameters.length - annotable - captured;
            }
            if (isEnum) {
                return 2;
            }
            if (isInner) {
                return 1;
            }
            // A local class in an instance method takes that instance first.
            boolean takesOwner = isLocal && enclosingOwner != null && parameters.length > 0
                    && parameters[0].getDescriptor().equals("L" + enclosingOwner + ";");
            return takesOwner ? 1 : 0;
        }
    }

    private static final class UtilityShapeVisitor extends ClassVisitor {

        private final Set<String> open;
        private String className;
        private int classAccess;
        private boolean plainClass;
        private boolean hasStaticMethod;
        private boolean hasInstanceMember;
        private boolean hasOpenConstructor;

        UtilityShapeVisitor(Set<String> open) {
            super(Opcodes.ASM9);
            this.open = open;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            className = name.replace('/', '.');
            classAccess = access;
            int notPlain = Opcodes.ACC_INTERFACE | Opcodes.ACC_ENUM | Opcodes.ACC_RECORD | Opcodes.ACC_ANNOTATION
                    | Opcodes.ACC_ABSTRACT | Opcodes.ACC_SYNTHETIC;
            plainClass = (access & notPlain) == 0 && "java/lang/Object".equals(superName) && interfaces.length == 0;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            if ((access & Opcodes.ACC_STATIC) == 0) {
                hasInstanceMember = true;
            }
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            if (name.equals("<init>")) {
                if ((access & Opcodes.ACC_PRIVATE) == 0) {
                    hasOpenConstructor = true;
                }
                if (!descriptor.equals("()V")) {
                    hasInstanceMember = true;
                }
            } else if (name.equals("<clinit>") || (access & Opcodes.ACC_SYNTHETIC) != 0) {
                return null;
            } else if ((access & Opcodes.ACC_STATIC) != 0) {
                hasStaticMethod = true;
            } else {
                hasInstanceMember = true;
            }
            return null;
        }

        @Override
        public void visitEnd() {
            if (!plainClass || !hasStaticMethod || hasInstanceMember) {
                return;
            }
            if ((classAccess & Opcodes.ACC_FINAL) == 0 || hasOpenConstructor) {
                open.add(className);
            }
        }
    }

    /** Records each declaration that has a {@code @Nullable} written inside a type argument. */
    private static final class TypeArgumentVisitor extends ClassVisitor {

        private final List<String> found;
        private String className = "";

        TypeArgumentVisitor(List<String> found) {
            super(Opcodes.ASM9);
            this.found = found;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            className = name.replace('/', '.');
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            return new FieldVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    note(className + "#" + name + " field", annotationDescriptor, typePath);
                    return null;
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    note(className + "#" + name + descriptor, annotationDescriptor, typePath);
                    return null;
                }
            };
        }

        private void note(String where, String annotationDescriptor, TypePath typePath) {
            if (!NULLABLE.equals(annotationDescriptor) || !hasTypeArgumentStep(typePath)) {
                return;
            }
            found.add(where);
        }

        private static boolean hasTypeArgumentStep(TypePath typePath) {
            return typePath != null
                    && IntStream.range(0, typePath.getLength()).anyMatch(step -> typePath.getStep(step) == TypePath.TYPE_ARGUMENT);
        }
    }

    /** Whether a type path leads to the type itself: none, or only the steps into a nested class. */
    private static boolean isWholeType(TypePath typePath) {
        return typePath == null
                || IntStream.range(0, typePath.getLength()).allMatch(step -> typePath.getStep(step) == TypePath.INNER_TYPE);
    }

    /**
     * What a class file says about one declaration's {@code @Nullable}. Written in front of a type,
     * the annotation is kept twice: on the declaration and on the type. Only the type's copy says
     * whether it is the value or a part of it, such as an array's elements.
     */
    private static final class Nullability {

        private boolean declared;
        private boolean onTheType;
        private boolean onAPart;

        void declared(String descriptor) {
            declared |= NULLABLE.equals(descriptor);
        }

        void typed(String descriptor, TypePath typePath) {
            if (!NULLABLE.equals(descriptor)) {
                return;
            }
            if (isWholeType(typePath)) {
                onTheType = true;
            } else {
                onAPart = true;
            }
        }

        boolean mayBeNull() {
            return onTheType || (declared && !onAPart);
        }
    }

    /** The parents and the overridable methods of a class, enough to tell whether one of its methods is an override. */
    private record Shape(List<String> parents, List<Inherited> methods) {

        static Shape of(ClassReader reader) {
            List<String> parents = new ArrayList<>();
            List<Inherited> methods = new ArrayList<>();
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    if (superName != null) {
                        parents.add(superName);
                    }
                    parents.addAll(List.of(interfaces));
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    // A static or private method, or a constructor, is never overridden.
                    if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0 && !name.startsWith("<")) {
                        methods.add(new Inherited(name, Type.getArgumentTypes(descriptor), typeVariableParameters(signature)));
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
            return new Shape(parents, methods);
        }

        boolean isOverriddenBy(String name, Type[] parameters) {
            return methods.stream().anyMatch(method -> method.isOverriddenBy(name, parameters));
        }
    }

    /**
     * A method a subclass may override. A parameter whose declared type is a type variable is erased
     * to its bound, and a subclass that fixes the variable takes a narrower type there: any reference
     * type is taken to match it. The return type is left out, since an override may narrow it.
     */
    private record Inherited(String name, Type[] parameters, BitSet typeVariables) {

        boolean isOverriddenBy(String otherName, Type[] otherParameters) {
            return name.equals(otherName) && parameters.length == otherParameters.length
                    && IntStream.range(0, parameters.length).allMatch(i -> parameters[i].equals(otherParameters[i])
                            || (typeVariables.get(i) && isReference(otherParameters[i])));
        }
    }

    /** Which parameters of a generic method signature are declared as a type variable, or an array of one. */
    private static BitSet typeVariableParameters(String signature) {
        BitSet typeVariables = new BitSet();
        if (signature == null) {
            return typeVariables;
        }
        int[] parameter = {-1};
        new SignatureReader(signature).accept(new SignatureVisitor(Opcodes.ASM9) {
            @Override
            public SignatureVisitor visitParameterType() {
                parameter[0]++;
                return new TopLevelTypeVariable(typeVariables, parameter[0]);
            }
        });
        return typeVariables;
    }

    /** Marks a parameter when its type, under any array, is a type variable. A type argument says nothing of it. */
    private static final class TopLevelTypeVariable extends SignatureVisitor {

        private static final SignatureVisitor IGNORED = new SignatureVisitor(Opcodes.ASM9) {
        };

        private final BitSet typeVariables;
        private final int parameter;

        TopLevelTypeVariable(BitSet typeVariables, int parameter) {
            super(Opcodes.ASM9);
            this.typeVariables = typeVariables;
            this.parameter = parameter;
        }

        @Override
        public void visitTypeVariable(String name) {
            typeVariables.set(parameter);
        }

        @Override
        public SignatureVisitor visitArrayType() {
            return this;
        }

        @Override
        public SignatureVisitor visitTypeArgument(char wildcard) {
            return IGNORED;
        }
    }

    /**
     * The ancestors of the plugin's classes. A plugin class is read from the scan, any other from the
     * jars the plugin compiled against, so a soft dependency the tests never load is read too. Nothing
     * is loaded or initialised: only the class files are read.
     */
    private static final class Ancestry {

        private final Map<String, Shape> shapes = new HashMap<>();
        private final ClassLoader compiledAgainst;
        private final Set<String> unreadable = new TreeSet<>();

        Ancestry(List<ClassReader> pluginClasses, ClassLoader compiledAgainst) {
            this.compiledAgainst = compiledAgainst;
            pluginClasses.forEach(reader -> shapes.put(reader.getClassName(), Shape.of(reader)));
        }

        Set<String> unreadable() {
            return unreadable;
        }

        /** Whether a method of this class overrides or implements one that a type outside the plugin declares. */
        boolean isDictated(String owner, String name, String descriptor) {
            Type[] parameters = Type.getArgumentTypes(descriptor);
            return anyAncestor(owner, (type, shape) -> !type.startsWith(PLUGIN_PACKAGE) && shape.isOverriddenBy(name, parameters));
        }

        /** Whether this class extends or implements the given type, by internal name. */
        boolean isA(String owner, String ancestor) {
            return anyAncestor(owner, (type, shape) -> type.equals(ancestor));
        }

        private boolean anyAncestor(String owner, BiPredicate<String, Shape> test) {
            Deque<String> toVisit = new ArrayDeque<>(shapes.get(owner).parents());
            Set<String> visited = new HashSet<>();
            while (!toVisit.isEmpty()) {
                String type = toVisit.poll();
                Shape shape = visited.add(type) ? shape(type) : null;
                if (shape == null) {
                    continue;
                }
                if (test.test(type, shape)) {
                    return true;
                }
                toVisit.addAll(shape.parents());
            }
            return false;
        }

        private Shape shape(String type) {
            if (shapes.containsKey(type)) {
                return shapes.get(type);
            }
            Shape shape = read(type);
            shapes.put(type, shape);
            if (shape == null) {
                unreadable.add(type.replace('/', '.'));
            }
            return shape;
        }

        private Shape read(String type) {
            try (InputStream in = compiledAgainst.getResourceAsStream(type + ".class")) {
                return in == null ? null : Shape.of(new ClassReader(in));
            } catch (IOException e) {
                throw new UncheckedIOException("Could not read " + type, e);
            }
        }
    }

    /**
     * Collects each parameter, return type and record component that may be null where the plugin
     * chooses the shape. A mapper is only known once its methods have been read, so a class's
     * findings are kept until its end.
     */
    private static final class NullableVisitor extends ClassVisitor {

        private final Ancestry ancestry;
        private final Set<String> mapperContracts;
        private final Set<String> collected;
        private final Set<String> exemptionsUsed;
        private final List<String> found = new ArrayList<>();
        private final Set<String> accessors = new HashSet<>();
        private final StringBuilder canonical = new StringBuilder("(");
        private String internalName;
        private String className;
        private boolean isRecord;
        private boolean isInterface;
        private boolean isExempt;
        private boolean isDatabaseType;
        private boolean hasStatement;

        NullableVisitor(Ancestry ancestry, Set<String> mapperContracts, Set<String> collected, Set<String> exemptionsUsed) {
            super(Opcodes.ASM9);
            this.ancestry = ancestry;
            this.mapperContracts = mapperContracts;
            this.collected = collected;
            this.exemptionsUsed = exemptionsUsed;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            internalName = name;
            className = name.replace('/', '.');
            isRecord = (access & Opcodes.ACC_RECORD) != 0;
            isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
            // A database type is read like any other, and what it says is kept apart: the exemption is
            // used only by a type that has something nullable to be exempt for.
            isDatabaseType = DATABASE_TYPES.contains(className);
            isExempt = (access & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_ANNOTATION)) != 0 || ancestry.isA(name, TYPE_HANDLER);
        }

        @Override
        public RecordComponentVisitor visitRecordComponent(String name, String descriptor, String signature) {
            accessors.add(name + "()" + descriptor);
            canonical.append(descriptor);
            if (isExempt || !isReference(Type.getType(descriptor))) {
                return null;
            }
            Nullability nullability = new Nullability();
            return new RecordComponentVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    nullability.declared(annotationDescriptor);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    nullability.typed(annotationDescriptor, typePath);
                    return null;
                }

                @Override
                public void visitEnd() {
                    if (nullability.mayBeNull()) {
                        found.add(className + " record component " + name);
                    }
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            // What the compiler writes, a bridge or a lambda's body, takes the shape of what it stands for.
            if (isExempt || (access & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) {
                return null;
            }
            // A record's accessors and canonical constructor are its components, which are read on their own.
            if (isRecord && (accessors.contains(name + descriptor) || (name.equals("<init>") && descriptor.equals(canonical + ")V")))) {
                return null;
            }
            boolean overridable = (access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0 && !name.startsWith("<");
            if (overridable && ancestry.isDictated(internalName, name, descriptor)) {
                return null;
            }
            Nullability returned = new Nullability();
            Map<Integer, Nullability> parameters = new TreeMap<>();
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    hasStatement |= MAPPER_STATEMENT.matcher(annotationDescriptor).matches();
                    returned.declared(annotationDescriptor);
                    return null;
                }

                @Override
                public AnnotationVisitor visitParameterAnnotation(int parameter, String annotationDescriptor, boolean visible) {
                    parameters.computeIfAbsent(parameter, index -> new Nullability()).declared(annotationDescriptor);
                    return null;
                }

                @Override
                public AnnotationVisitor visitTypeAnnotation(int typeRef, TypePath typePath, String annotationDescriptor, boolean visible) {
                    TypeReference reference = new TypeReference(typeRef);
                    if (reference.getSort() == TypeReference.METHOD_RETURN) {
                        returned.typed(annotationDescriptor, typePath);
                    } else if (reference.getSort() == TypeReference.METHOD_FORMAL_PARAMETER) {
                        parameters.computeIfAbsent(reference.getFormalParameterIndex(), index -> new Nullability())
                                .typed(annotationDescriptor, typePath);
                    }
                    return null;
                }

                @Override
                public void visitEnd() {
                    String method = className + "#" + name + descriptor;
                    if (returned.mayBeNull()) {
                        found.add(method + " return");
                    }
                    parameters.forEach((index, nullability) -> {
                        if (nullability.mayBeNull()) {
                            found.add(method + " parameter " + index);
                        }
                    });
                }
            };
        }

        @Override
        public void visitEnd() {
            if (isDatabaseType) {
                if (!found.isEmpty()) {
                    exemptionsUsed.add(className);
                }
                return;
            }
            // A MyBatis mapper's parameters bind what a column may hold, NULL included. What it
            // returns is the plugin's choice: a select that may find no row returns an Optional.
            if (isInterface && (hasStatement || mapperContracts.contains(internalName))) {
                found.stream().filter(finding -> finding.endsWith(" return")).forEach(collected::add);
                return;
            }
            collected.addAll(found);
        }
    }
}
