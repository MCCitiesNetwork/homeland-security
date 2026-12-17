package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ClassRefTypeSignature;
import io.github.classgraph.FieldInfo;
import io.github.classgraph.ScanResult;
import io.github.classgraph.TypeArgument;
import io.github.classgraph.TypeSignature;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Conventions the compiler cannot enforce, each standing in for a real failure mode. */
class ConventionTest {

    private static final String NAVIGABLE_MENU = "com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu";
    private static final String TOOL_IMP = "com.minecraftcitiesnetwork.homelandsecurity.tool.ToolImp";
    private static final String API_PACKAGE = "com.minecraftcitiesnetwork.homelandsecurity.api.";
    private static final String BUKKIT_LISTENER = "org.bukkit.event.Listener";
    private static final String PLUGIN_CLASS_FILE = Modules.pluginClassInternalName() + ".class";
    private static final String PACKET_LISTENER = "com.github.retrooper.packetevents.event.PacketListenerAbstract";
    /** A {@code StyledLog} statement up to the first {@code ;}, ended by an exception's text being read. */
    private static final Pattern MESSAGE_IN_LOG =
            Pattern.compile("StyledLog\\.[^;]*?(?:\\.getMessage\\(\\)|\\.getLocalizedMessage\\(\\)|Failures\\.messageOf\\()");
    /** The one class left that looks the plugin up through a static, and so names it. */
    private static final String DRIVEN_ITEM = "com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp";
    private static final Pattern PERMISSION = Pattern.compile("\"(homelandsecurity\\.[a-z0-9._]+)\"");

    @Test
    @DisplayName("a test that needs the database is named IT, so -PskipDatabaseTests leaves it out")
    void databaseTestsAreNamedIT() throws IOException {
        List<String> offenders = new ArrayList<>();
        List<String> databaseTests = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Modules.plugin().resolve("src/test/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                boolean fixture = file.toString().replace('\\', '/').contains("/fixtures/");
                boolean usesDatabase = Files.readString(file).contains("TestDatabases" + ".");
                if (!fixture && usesDatabase) {
                    databaseTests.add(name);
                }
                if (!fixture && usesDatabase && !name.endsWith("IT.java")) {
                    offenders.add(file.toString());
                }
            }
        }

        Assertions.assertThat(databaseTests)
                .as("the walk found the database tests; if it found none it checked nothing")
                .contains("SchemaMigrationIT.java", "DatabaseSessionsIT.java");
        Assertions.assertThat(offenders)
                .as("a test class that uses TestDatabases ends in IT. "
                        + "-PskipDatabaseTests leaves out *IT classes only, so a differently named one "
                        + "runs on a machine with no Docker and fails there")
                .isEmpty();
    }

    @Test
    @DisplayName("every permission checked in code is declared in paper-plugin.yml")
    void everyCheckedPermissionIsDeclared() throws IOException {
        Set<String> declared = declaredPermissions();
        Set<String> undeclared = new TreeSet<>(usedPermissions());
        undeclared.removeAll(declared);

        Assertions.assertThat(undeclared)
                .as("""
                        These permissions are checked in code and declared nowhere.

                        An undeclared permission has no default, so the `default: op` a new command \
                        was expected to inherit never applies and the check silently answers false \
                        for everybody who has not been granted it explicitly.""")
                .isEmpty();
    }

    @Test
    @DisplayName("every permission declared in paper-plugin.yml is checked somewhere")
    void everyDeclaredPermissionIsUsed() throws IOException {
        Set<String> used = usedPermissions();
        Set<String> unused = new TreeSet<>(declaredPermissions());
        unused.removeAll(used);

        Assertions.assertThat(unused)
                .as("these permissions are declared and nothing checks them, so granting one has "
                        + "no effect - either the check was removed or it was never written")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing depends on DemocracyLib")
    void nothingDependsOnDemocracyLib() throws IOException {
        // DemocracyLib was removed: menus build Paper dialogs (MenuDialogs), the database is MyBatis
        // with hand-written SQL (HomelandDatabase), names come from Namebook or Paper, and configs are
        // Configurate records. Its single shared connection, one Bukkit task per query, is what made
        // boot start 10,000 threads. Brought back for one convenience, it would bring that back too.
        // Nothing on the classpath the tests run with comes from it: with no class to compile
        // against, no source can name it either.
        List<String> found = new ArrayList<>();
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.democracyLib")
                .enableClassInfo()
                .scan()) {
            scan.getAllClasses().forEach(type -> found.add(type.getName()));
        }
        Assertions.assertThat(found)
                .as("DemocracyLib is on the classpath again; see CLAUDE.md for what replaced each part of it")
                .isEmpty();

        Path root = Modules.root();
        // The buildSrc scripts too: the conventions declare what every module depends on, and a
        // compileOnly there would not reach the classpath the scan above reads.
        for (String script : List.of("settings.gradle.kts", "api/build.gradle.kts", "core/build.gradle.kts",
                "platform/paper-plugin/build.gradle.kts", "gradle/libs.versions.toml",
                "buildSrc/build.gradle.kts", "buildSrc/settings.gradle.kts",
                "buildSrc/src/main/kotlin/homelandsecurity-conventions.gradle.kts",
                "buildSrc/src/main/kotlin/homelandsecurity-publish.gradle.kts",
                "buildSrc/src/main/kotlin/homelandsecurity-shared-relocation.gradle.kts")) {
            Assertions.assertThat(Files.readString(root.resolve(script)).toLowerCase())
                    .as(script + " names DemocracyLib, which this plugin no longer depends on")
                    .doesNotContain("democracylib")
                    .doesNotContain("democracy-lib");
        }
    }

    @Test
    @DisplayName("the Bukkit scheduler is only used to get back to the main thread")
    void noAsyncSchedulerTasks() throws IOException {
        // Each async Bukkit task holds a scheduler thread for as long as it runs or waits. DemocracyLib
        // sent every query that way, and one boot made over 10,000 of them. Work off the main thread
        // goes on an executor of its own - HomelandDatabase's for the database - and comes back with
        // runTask.
        Assertions.assertThat(sourcesMatching(Pattern.compile("\\b(run\\w*Asynchronously|getAsyncScheduler)\\s*\\(")))
                .as("these run work on the Bukkit async scheduler; use an executor of their own, and "
                        + "the scheduler's runTask only to return to the main thread")
                .isEmpty();
    }

    @Test
    @DisplayName("a delay or a time limit waits on the database, so it ends at shutdown")
    void noSharedDelayTimer() throws IOException {
        // CompletableFuture.delayedExecutor waits on a JVM-wide timer that nothing shuts down, so a
        // retry scheduled just before a stop ran after the plugin had gone, against a closed
        // database. HomelandDatabase.after waits on the database's own executor and ends with it.
        // orTimeout and completeOnTimeout wait on the same JVM-wide timer, and run what is chained
        // on them on its one thread.
        Assertions.assertThat(sourcesMatching(Pattern.compile("\\b(delayedExecutor|orTimeout|completeOnTimeout)\\s*\\(")))
                .as("these wait on CompletableFuture's JVM-wide timer, which outlives the plugin; wait with "
                        + "HomelandDatabase.after before database work, Delays.within for a time limit, or "
                        + "runTaskLater before main-thread work")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing reaches for the running plugin through a static")
    void noStaticPluginLookup() throws IOException {
        // A class that calls HomelandSecurity.instance() cannot be built without a server, and
        // hides what it depends on. A class is handed what it uses. DrivenItemDtoImp is the one
        // left: a value type built by the config loader inside every tool's and clue's settings, which
        // resolves its own Nexo item, and which the configuration stage of the playbook work rebuilds.
        // Another plugin asks the server's services for HomelandSecurityApi. Read from the bytecode,
        // so a call written with the class's qualified name counts.
        Set<String> calling = new TreeSet<>();
        mainClassNodes().stream()
                .filter(type -> type.methods.stream().anyMatch(ConventionTest::callsPluginInstance))
                .forEach(type -> calling.add(outermost(type.name.replace('/', '.'))));
        Assertions.assertThat(calling)
                .as("these look the plugin up through a static; pass the plugin, a Supplier or the thing itself")
                .isEqualTo(Set.of(DRIVEN_ITEM));
    }

    @Test
    @DisplayName("nothing but the plugin class names the plugin class")
    void nothingTakesTheWholePlugin() throws IOException {
        // A class that takes the plugin can reach anything in it, so nothing says what it uses, and
        // it cannot be built without a server. A class takes its feature's host instead, such as
        // JailHost: an interface that lists what the feature asks of the plugin. DrivenItemDtoImp
        // is the one left, for its static lookup (see noStaticPluginLookup). Read from the bytecode:
        // every type a class names, in a field, a signature, a call, a cast, a constant or an
        // annotation, goes through the remapper, so an inline qualified name counts as an import does.
        Set<String> naming = new TreeSet<>();
        Set<String> beside = new TreeSet<>();
        mainClassNodes().forEach(type -> {
            String name = type.name.replace('/', '.');
            boolean pluginItself = type.name.equals(PLUGIN_CLASS_NAME) || type.name.startsWith(PLUGIN_CLASS_NAME + "$");
            if (!pluginItself && namesThePluginClass(type)) {
                naming.add(outermost(name));
            }
            if (!pluginItself && type.name.startsWith(PLUGIN_CLASS_NAME.substring(0, PLUGIN_CLASS_NAME.lastIndexOf('/') + 1))) {
                beside.add(name);
            }
        });
        Assertions.assertThat(naming)
                .as("these name the plugin class; take the feature's host in the constructor")
                .isEqualTo(Set.of(DRIVEN_ITEM));
        Assertions.assertThat(beside)
                .as("the plugin class's package holds the plugin class alone; move these to their feature's package")
                .isEmpty();
    }

    @Test
    @DisplayName("no field shares its name with a field of a class it extends")
    void noFieldHidesAnother() throws IOException {
        // Each confirmation once kept a field named plugin beside ConfirmScreen's protected plugin, and
        // two had three: this.plugin meant a different field in each class of one object, and they
        // agreed only because every constructor passed the same argument. Checkstyle's HiddenField
        // reads parameters and locals, not a field that hides an inherited one, and javac says nothing.
        Map<String, ClassNode> byName = new HashMap<>();
        mainClassNodes().forEach(type -> byName.put(type.name, type));
        Set<String> hiding = new TreeSet<>();
        byName.values().forEach(type -> type.fields.stream()
                .filter(field -> (field.access & Opcodes.ACC_STATIC) == 0)
                .filter(field -> inheritedFieldNames(byName, type.superName).contains(field.name))
                .forEach(field -> hiding.add(type.name.replace('/', '.') + "." + field.name)));
        Assertions.assertThat(hiding)
                .as("these fields have the name of a field of a class they extend; name each for what it holds")
                .isEmpty();
    }

    private static boolean callsPluginInstance(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(PLUGIN_CLASS_NAME) && call.name.equals("instance")) {
                return true;
            }
        }
        return false;
    }

    /** The instance fields of {@code superName} and every main class above it. */
    private static Set<String> inheritedFieldNames(Map<String, ClassNode> byName, String superName) {
        Set<String> names = new HashSet<>();
        for (ClassNode parent = byName.get(superName); parent != null; parent = byName.get(parent.superName)) {
            parent.fields.stream().filter(field -> (field.access & Opcodes.ACC_STATIC) == 0).forEach(field -> names.add(field.name));
        }
        return names;
    }

    /** Whether any type reference in the class, of any kind, is the plugin class. */
    private static boolean namesThePluginClass(ClassNode type) {
        boolean[] found = {false};
        Remapper watching = new Remapper(Opcodes.ASM9) {
            @Override
            public String map(String internalName) {
                found[0] |= internalName.equals(PLUGIN_CLASS_NAME);
                return internalName;
            }

            @Override
            public Object mapValue(Object value) {
                found[0] |= value instanceof String text && text.equals(PLUGIN_CLASS_NAME.replace('/', '.'));
                return super.mapValue(value);
            }
        };
        type.accept(new ClassRemapper(new ClassNode(), watching));
        return found[0];
    }

    /** Every module's main classes, read whole. */
    private static List<ClassNode> mainClassNodes() throws IOException {
        List<ClassNode> nodes = new ArrayList<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                try (InputStream in = type.getResource().open()) {
                    ClassNode node = new ClassNode();
                    new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES);
                    nodes.add(node);
                }
            }
        }
        Assertions.assertThat(nodes).as("the scan found the plugin's classes").hasSizeGreaterThan(1000);
        return nodes;
    }

    @Test
    @DisplayName("the api names nothing outside itself")
    void theApiStandsAlone() throws IOException {
        // The api is what another plugin compiles against, and is published on its own. A type
        // there that names the plugin class or anything outside the api cannot be compiled without
        // the whole plugin, and hands out an implementation as if it were a contract.
        // The compiler holds this too, since the api is a module of its own. This says why.
        Pattern outside = Pattern.compile(
                "^import (static )?com\\.minecraftcitiesnetwork\\.homelandsecurity\\.(?!api\\.)", Pattern.MULTILINE);
        Path apiModule = Modules.mainJava().getFirst();
        List<String> reaching = new ArrayList<>();
        List<String> misplaced = new ArrayList<>();
        mainSources().forEach((file, source) -> {
            boolean inApiPackage = file.toString().replace('\\', '/').contains("/homelandsecurity/api/");
            if (inApiPackage && outside.matcher(source).find()) {
                reaching.add(file.getFileName().toString());
            }
            if (inApiPackage != file.startsWith(apiModule)) {
                misplaced.add(file.toString());
            }
        });
        Assertions.assertThat(reaching).as("api files importing something of the plugin's that is not in the api").isEmpty();
        // The api module is what is published, so it holds the api package and nothing else.
        Assertions.assertThat(misplaced).as("files of the api package outside the api module, or other files inside it").isEmpty();
    }

    @Test
    @DisplayName("the paper package holds the plugin class and nothing else")
    void thePaperPackageHoldsThePluginClassAlone() throws IOException {
        Path pluginSource = Modules.pluginSource();
        List<Path> inPaperPackage = mainSources().keySet().stream()
                .filter(file -> pluginSource.getParent().equals(file.getParent()))
                .toList();
        Assertions.assertThat(inPaperPackage)
                .as("paper-plugin.yml names the class there as main; everything else is packaged by what it does")
                .containsExactly(pluginSource);
    }

    @Test
    @DisplayName("the rules that decide who is blamed are never published")
    void theBlamePolicyStaysOutOfTheApi() throws IOException {
        // LethalAttacks stays published: it says which hit killed, and carries no number a server tunes.
        List<String> policy = List.of("AttributionRule.java", "AttributionRules.java", "CaseAttribution.java", "SelfDefenceResolver.java",
                "KillingBlows.java", "KillCredit.java", "HazardBlame.java", "WhoAnswers.java", "LastingHarm.java");
        Path apiModule = Modules.mainJava().getFirst();
        List<String> published;
        try (Stream<Path> files = Files.walk(apiModule)) {
            published = files.map(file -> file.getFileName().toString()).filter(policy::contains).toList();
        }
        Assertions.assertThat(published)
                .as("""
                        These are deliberately not in the api: they are the policy deciding who gets \
                        arrested, and it is policy the server tunes, so publishing the formula would \
                        make every adjustment a breaking change. Keep them in core.""")
                .isEmpty();
    }

    @Test
    @DisplayName("every Imp class implements an api interface")
    void everyImpImplementsAnApiInterface() {
        List<String> offenders = new ArrayList<>();
        int scanned = 0;
        // Read from the scanned metadata rather than loading. Several classes here extend types
        // from compileOnly dependencies that are deliberately absent at test time - packetevents,
        // Nexo - and loading one throws NoClassDefFoundError before the check even runs.
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("com.minecraftcitiesnetwork.homelandsecurity")
                .enableClassInfo()
                .scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                if (!type.getSimpleName().endsWith("Imp") || type.isInterface()) {
                    continue;
                }
                scanned++;
                boolean implementsApi = declaresApiInterface(type)
                        || type.getSuperclasses().stream().anyMatch(ConventionTest::declaresApiInterface);
                if (!implementsApi) {
                    offenders.add(type.getName());
                }
            }
        }

        // A scan that found nothing would pass. There are about 118 across the three modules.
        Assertions.assertThat(scanned).as("Imp classes scanned").isGreaterThan(110);
        Assertions.assertThat(offenders)
                .as("the Imp suffix means 'implementation of an api interface' throughout this "
                        + "codebase. A class named Imp that implements nothing from api is either "
                        + "misnamed or has lost the contract it was written against.")
                .isEmpty();
    }

    private static boolean declaresApiInterface(ClassInfo type) {
        return type.getInterfaces().stream().anyMatch(face -> face.getName().contains(".api."));
    }

    @Test
    @DisplayName("nothing in the api is named Imp")
    void noImpInTheApi() throws IOException {
        // The suffix is for an implementation, outside the api, of an api interface. What the api
        // publishes is a contract or a value, and a value is named for what it is.
        Pattern declaresImp = Pattern.compile("\\b(class|record|enum|interface)\\s+(\\w+Imp)\\b");
        Path apiModule = Modules.mainJava().getFirst();
        Map<Path, String> apiSources = new TreeMap<>(mainSources());
        apiSources.keySet().removeIf(file -> !file.startsWith(apiModule));
        // A scan that found nothing would pass: the api holds over two hundred files.
        Assertions.assertThat(apiSources).as("api sources scanned").hasSizeGreaterThan(200);
        List<String> named = new ArrayList<>();
        apiSources.forEach((file, source) -> matches(declaresImp.matcher(source), 2, file.getFileName() + ": ").forEach(named::add));
        Assertions.assertThat(named)
                .as("""
                        The Imp suffix is for an implementation of an api interface outside the api. \
                        In the api, make a plain value a record named for what it is, with no interface \
                        beside it, or name a class beside its interface for what it is (Recorded..., \
                        Simple...), or move the implementation to core.""")
                .isEmpty();
    }

    /** {@code prefix} and the {@code group} of each match, in order. */
    private static Stream<String> matches(Matcher matcher, int group, String prefix) {
        return matcher.results().map(match -> prefix + match.group(group));
    }

    @Test
    @DisplayName("a manager or service is asked for as its api interface, never as its Imp")
    void noSupplierOfAnImplementation() {
        List<String> found = new ArrayList<>();
        try (ScanResult scan = MainClasses.scanMembers()) {
            for (ClassInfo type : scan.getAllClasses()) {
                found.addAll(suppliedByFields(scan, type));
                found.addAll(suppliedByConstructors(scan, type));
            }
        }

        Assertions.assertThat(found)
                .as("these take a Supplier of an Imp; ask for the api interface, which is what a fake can stand in for")
                .isEmpty();
    }

    private static List<String> suppliedByFields(ScanResult scan, ClassInfo type) {
        return type.getDeclaredFieldInfo().stream()
                .flatMap(field -> suppliedImplementations(scan, field.getTypeSignatureOrTypeDescriptor()).stream()
                        .map(bad -> type.getName() + "." + field.getName() + " is a Supplier of " + bad))
                .toList();
    }

    private static List<String> suppliedByConstructors(ScanResult scan, ClassInfo type) {
        return type.getDeclaredConstructorInfo().stream()
                .flatMap(method -> Arrays.stream(method.getParameterInfo()))
                .flatMap(parameter -> suppliedImplementations(scan, parameter.getTypeSignatureOrTypeDescriptor()).stream()
                        .map(bad -> type.getName() + " constructor takes a Supplier of " + bad))
                .toList();
    }

    /** The concrete classes of the plugin, implementing an api interface, that a Supplier in this type hands out. */
    private static List<String> suppliedImplementations(ScanResult scan, TypeSignature signature) {
        List<String> found = new ArrayList<>();
        if (signature instanceof ClassRefTypeSignature ref) {
            for (TypeArgument argument : ref.getTypeArguments()) {
                if (argument.getTypeSignature() != null) {
                    found.addAll(suppliedImplementations(scan, argument.getTypeSignature()));
                }
            }
            if (ref.getBaseClassName().equals("java.util.function.Supplier") && !ref.getTypeArguments().isEmpty()
                    && ref.getTypeArguments().get(0).getTypeSignature() instanceof ClassRefTypeSignature supplied) {
                ClassInfo target = scan.getClassInfo(supplied.getBaseClassName());
                if (target != null && target.isStandardClass() && !target.isAbstract() && !isSettingsWrapper(target)
                        && target.getInterfaces().stream().anyMatch(type -> type.getName().startsWith(API_PACKAGE))) {
                    found.add(target.getName());
                }
            }
        }
        return found;
    }

    /**
     * Held on purpose, by class, each with its reason. A class that stops holding a config must leave this list.
     * Inner classes count under the class that holds them.
     */
    private static final Map<String, String> CONFIG_HOLDERS = Map.ofEntries(
            Map.entry(HomelandSecurity.class.getName(),
                    "the plugin class keeps each config in a field that the config registry swaps on every load"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager",
                    "the config registry: it holds each file it reads, and stores them all again on every load"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle",
                    "built inside a config transform, so the registry builds a new one whenever the config loads"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationMenuConfigProvider",
                    "holds the case screens' settings, which the registry sets again on every load"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider",
                    "holds the jail screens' settings, which the registry sets again on every load"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueCollector",
                    "built inside a config transform, so the registry builds a new one whenever the config loads"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame",
                    "lives for one search, built from the config as it stands, and is meant to keep it"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionFlagRegistry",
                    "WorldGuard takes flags only while it loads, so the registry cannot follow a reload"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueManager",
                    "the config registry reads it again and swaps it in whole on every config load"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueDtoImp",
                    "an item definition, built from the clue's settings when the clue is made"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayImp",
                    "lives for one replay, which starts from the config as it stands"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.replay.InvestigationReplayImp",
                    "lives for one replay, which starts from the config as it stands"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.scene.CrimeSceneImp",
                    "a scene is sized from the config when it is built for a case"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase",
                    "the connection settings are read once to open the pool, and a changed one needs a restart"),
            Map.entry("com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.EvidenceAnalysisRun",
                    "one scan run keeps the config it started with"));

    /** Why a class may hold a config by a rule of its kind rather than by name, or {@code null}. */
    private static String exemptKind(ScanResult scan, ClassInfo type) {
        String outer = outermost(type.getName());
        ClassInfo outerType = scan.getClassInfo(outer);
        if (isSettingsWrapper(outerType)) {
            return "a settings wrapper: built in a config transform, so the registry builds it again on every load, "
                    + "or a menu config provider, whose setters are held to an AtomicReference by everyConfigASetterStoresIsAnAtomicReference";
        }
        if (outerType != null && outerType.implementsInterface(NAVIGABLE_MENU)) {
            return "a screen is built when it is opened, from the settings as they stand, and lives while the dialog is open";
        }
        if (outer.equals(TOOL_IMP) || outerType != null && outerType.extendsSuperclass(TOOL_IMP)) {
            return "reloadTools builds every tool again on each /hs reload";
        }
        return null;
    }

    private static String outermost(String className) {
        int inner = className.indexOf('$');
        return inner < 0 ? className : className.substring(0, inner);
    }

    @Test
    @DisplayName("no class holds a config by value, which /hs reload would leave stale")
    void noClassHoldsAConfigByValue() throws IOException {
        Map<String, Set<String>> found = new TreeMap<>();
        try (ScanResult scan = MainClasses.scanMembers()) {
            Set<String> configTypes = configTypes(scan);
            for (ClassInfo type : scan.getAllClasses()) {
                if (configTypes.contains(type.getName())) {
                    continue;
                }
                List<String> held = new ArrayList<>(configFields(type, configTypes));
                held.addAll(configReadsInConstructors(type, configTypes));
                if (!held.isEmpty()) {
                    found.computeIfAbsent(outermost(type.getName()), key -> new TreeSet<>()).addAll(held);
                }
            }
            found.keySet().removeIf(holder -> exemptKind(scan, scan.getClassInfo(holder)) != null);
        }

        Map<String, Set<String>> unexplained = new TreeMap<>(found);
        unexplained.keySet().removeAll(CONFIG_HOLDERS.keySet());
        Assertions.assertThat(unexplained)
                .as("""
                        These classes hold a config, or read one in their constructor and keep what they read.

                        /hs reload swaps the config, so a copy taken at construction goes stale. Hold a Supplier \
                        of it and read it where it is used.""")
                .isEmpty();
        Set<String> stale = new TreeSet<>(CONFIG_HOLDERS.keySet());
        stale.removeAll(found.keySet());
        Assertions.assertThat(stale)
                .as("these no longer hold a config; remove them from CONFIG_HOLDERS")
                .isEmpty();
    }

    /** The fields of a class that hold a config, other than through a Supplier or a Function. */
    private static List<String> configFields(ClassInfo type, Set<String> configTypes) {
        List<String> held = new ArrayList<>();
        for (FieldInfo field : type.getDeclaredFieldInfo()) {
            String signature = field.getTypeSignatureOrTypeDescriptor().toString().replaceAll("@[\\w.]+\\s+", "");
            boolean readsOnly = signature.startsWith("java.util.function.Supplier<") || signature.startsWith("java.util.function.Function<");
            if (!field.isStatic() && !readsOnly && mentionsAny(signature, configTypes)) {
                held.add(type.getName() + "." + field.getName() + " is " + signature);
            }
        }
        return held;
    }

    /** The calls on a config that a class's constructors make. */
    private static List<String> configReadsInConstructors(ClassInfo type, Set<String> configTypes) throws IOException {
        return constructorCallsOn(type, configTypes).stream()
                .map(call -> type.getName() + " constructor reads " + call)
                .toList();
    }

    @Test
    @DisplayName("every config the plugin class holds is a final AtomicReference, so a pool thread's store is seen by the main thread")
    void everyConfigOnThePluginClassIsAnAtomicReference() throws IOException {
        List<String> plain = new ArrayList<>();
        try (ScanResult scan = MainClasses.scanMembers()) {
            Set<String> configTypes = configTypes(scan);
            ClassInfo plugin = scan.getClassInfo(HomelandSecurity.class.getName());
            Assertions.assertThat(plugin).as("the plugin class").isNotNull();
            for (FieldInfo field : plugin.getDeclaredFieldInfo()) {
                String signature = field.getTypeSignatureOrTypeDescriptor().toString().replaceAll("@[\\w.]+\\s+", "");
                boolean reference = signature.startsWith("java.util.concurrent.atomic.AtomicReference<") && field.isFinal();
                if (!field.isStatic() && !reference && mentionsAny(signature, configTypes)) {
                    plain.add(field.getName() + " is " + signature);
                }
            }
        }
        Assertions.assertThat(plain)
                .as("""
                        These fields of the plugin class hold a config and are not a final AtomicReference.

                        A config is stored on the main thread and read by other threads too (the packet listeners, \
                        the database's), and a plain field is not safely published between them. Make it an \
                        AtomicReference and register it with ::set.""")
                .isEmpty();
    }

    @Test
    @DisplayName("every config a class is handed through a setter is held in a final AtomicReference")
    void everyConfigASetterStoresIsAnAtomicReference() {
        List<String> plain = new ArrayList<>();
        Set<String> stores = new TreeSet<>();
        try (ScanResult scan = MainClasses.scanMembers()) {
            Set<String> configTypes = configTypes(scan);
            scan.getAllClasses().stream()
                    .filter(type -> !configTypes.contains(type.getName()) && takesAConfigThroughASetter(type, configTypes))
                    .forEach(type -> {
                        stores.add(type.getName());
                        plain.addAll(plainConfigFields(type, configTypes));
                    });
        }
        Assertions.assertThat(stores)
                .as("the classes the registry stores menu configs in")
                .map(name -> name.substring(name.lastIndexOf('.') + 1))
                .contains("InvestigationMenuConfigProvider", "JailMenuConfigProvider");
        Assertions.assertThat(plain)
                .as("""
                        These fields hold a config that a setter stores, and are not a final AtomicReference.

                        The registry stores a config on the main thread and other threads read it, and a plain \
                        field is not safely published between them. Make it an AtomicReference and set it.""")
                .isEmpty();
    }

    /** Whether {@code type} declares a {@code setX} method that takes one config. */
    private static boolean takesAConfigThroughASetter(ClassInfo type, Set<String> configTypes) {
        return type.getDeclaredMethodInfo().stream()
                .filter(method -> method.getName().startsWith("set") && method.getParameterInfo().length == 1)
                .anyMatch(method -> mentionsAny(method.getParameterInfo()[0].getTypeSignatureOrTypeDescriptor().toString(),
                        configTypes));
    }

    /** The fields of {@code type} that hold a config other than in a final AtomicReference. */
    private static List<String> plainConfigFields(ClassInfo type, Set<String> configTypes) {
        return type.getDeclaredFieldInfo().stream()
                .filter(field -> !field.isStatic() && mentionsAny(signatureOf(field), configTypes))
                .filter(field -> !field.isFinal() || !signatureOf(field).startsWith("java.util.concurrent.atomic.AtomicReference<"))
                .map(field -> type.getName() + "." + field.getName() + " is " + signatureOf(field))
                .toList();
    }

    /** A field's type as written, without its annotations. */
    private static String signatureOf(FieldInfo field) {
        return field.getTypeSignatureOrTypeDescriptor().toString().replaceAll("@[\\w.]+\\s+", "");
    }

    @Test
    @DisplayName("a field typed as an interface a config implements counts as holding the config")
    void anInterfaceAConfigImplementsIsAConfig() {
        try (ScanResult scan = MainClasses.scanMembers()) {
            // The compass display's settings are read through an interface the two guide configs implement.
            Assertions.assertThat(configTypes(scan))
                    .contains("com.minecraftcitiesnetwork.homelandsecurity.guide.CompassDisplaySettings");
        }
    }

    /**
     * What a config is: a serialisable settings type, the class a screen's or a service's settings are wrapped in,
     * and every interface of the plugin's that one of those implements, since a field typed as the interface holds
     * the same config.
     */
    static Set<String> configTypes(ScanResult scan) {
        Set<String> types = new TreeSet<>();
        for (ClassInfo type : scan.getAllClasses()) {
            boolean serialisable = type.hasAnnotation("org.spongepowered.configurate.objectmapping.ConfigSerializable");
            if (serialisable || isSettingsWrapper(type)) {
                types.add(type.getName());
                types.addAll(pluginInterfacesOf(type));
            }
        }
        return types;
    }

    /**
     * The interfaces of the plugin's own, named for a config, that {@code type} implements, inherited ones included.
     * A marker such as {@code Dto} is not a config, so a field typed as one is not reported.
     */
    private static List<String> pluginInterfacesOf(ClassInfo type) {
        return type.getInterfaces().stream()
                .filter(implemented -> !implemented.isExternalClass())
                .filter(implemented -> implemented.getSimpleName().endsWith("Config") || implemented.getSimpleName().endsWith("Settings"))
                .map(ClassInfo::getName)
                .toList();
    }

    /**
     * A class a screen's or a service's settings are wrapped in. Settings live with their feature, so a wrapper is
     * found by its name: a class, not an interface, named for what it wraps.
     */
    private static boolean isSettingsWrapper(ClassInfo type) {
        return type != null && !type.isInterface()
                && (type.getSimpleName().endsWith("Config") || type.getSimpleName().endsWith("Settings"));
    }

    private static boolean mentionsAny(String signature, Set<String> types) {
        Matcher names = Pattern.compile("[a-z][\\w.]*\\.[A-Z][\\w$]*").matcher(signature);
        while (names.find()) {
            if (types.contains(names.group())) {
                return true;
            }
        }
        return false;
    }

    /** The methods of config types that this class's constructors call. */
    private static List<String> constructorCallsOn(ClassInfo type, Set<String> configTypes) throws IOException {
        List<String> calls = new ArrayList<>();
        try (InputStream in = type.getResource().open()) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!name.equals("<init>")) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee, String calleeDescriptor, boolean isInterface) {
                            String dotted = owner.replace('/', '.');
                            if (configTypes.contains(dotted) && !callee.equals("<init>")) {
                                calls.add(dotted.substring(dotted.lastIndexOf('.') + 1) + "." + callee + "()");
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return calls;
    }

    @Test
    @DisplayName("every concrete listener class is final")
    void everyConcreteListenerIsFinal() {
        List<String> offenders = new ArrayList<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo type : listeners(scan)) {
                if (!type.isAbstract() && !type.isFinal()) {
                    offenders.add(type.getName());
                }
            }
        }

        Assertions.assertThat(offenders)
                .as("a listener is a dedicated final class that nothing extends")
                .isEmpty();
    }

    @Test
    @DisplayName("a listener is only a listener")
    void aListenerIsOnlyAListener() {
        List<String> offenders = new ArrayList<>();
        try (ScanResult scan = MainClasses.scan()) {
            // Reads the interfaces of the classes scanned: the packetevents listeners extend a base
            // class, which is not scanned, so they pass.
            for (ClassInfo type : listeners(scan)) {
                boolean otherInterface = type.getInterfaces().stream()
                        .anyMatch(face -> !face.getName().equals(BUKKIT_LISTENER));
                if (!type.getSimpleName().endsWith("Listener") || otherInterface) {
                    offenders.add(type.getName());
                }
            }
        }

        Assertions.assertThat(offenders)
                .as("a listener's name ends in Listener and it implements no other interface. A "
                        + "service that also handles events should have a small listener split out "
                        + "of it that calls the service.")
                .isEmpty();
    }

    /**
     * The concrete listeners there are, Bukkit's and packetevents' together, as of this writing. A
     * floor, so a new listener needs no edit here, but a scan that finds fewer has stopped seeing
     * some of them.
     */
    private static final int LISTENERS_AT_LEAST = 61;

    /**
     * Registered by something other than the plugin class, each for the reason given. The plugin's
     * own registration list does not name them, so they are proven registered where they are, and
     * the class that registers each is proven to be one the plugin class builds.
     */
    private static final Map<String, String> REGISTERED_ELSEWHERE = Map.of(
            // Built and registered only once WeaponMechanics is found, so the class never loads without it.
            "com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms.WeaponMechanicsShotListener",
            "com/minecraftcitiesnetwork/homelandsecurity/investigation/fight/firearms/WeaponMechanicsFirearmIntegrationImp");

    private static final String PLUGIN_CLASS_NAME = PLUGIN_CLASS_FILE.substring(0, PLUGIN_CLASS_FILE.length() - ".class".length());
    private static final String REGISTER_LISTENERS = "registerListeners";
    private static final String REGISTER_LISTENERS_DESCRIPTOR = "([Lorg/bukkit/event/Listener;)V";
    private static final String REGISTER_PACKET_LISTENERS = "registerPacketListeners";
    private static final String REGISTER_PACKET_LISTENERS_DESCRIPTOR = "([Lcom/github/retrooper/packetevents/event/PacketListenerAbstract;)V";
    private static final String REGISTER_EVENTS = "registerEvents";
    private static final String REGISTER_EVENTS_DESCRIPTOR = "(Lorg/bukkit/event/Listener;Lorg/bukkit/plugin/Plugin;)V";
    private static final String PACKET_REGISTER = "registerListener";
    private static final String PACKETEVENTS = "com/github/retrooper/packetevents/";

    @Test
    @DisplayName("every concrete listener is handed to the plugin's registration")
    void everyListenerIsRegistered() throws Exception {
        List<String> concrete;
        List<String> pluginNest;
        try (ScanResult scan = MainClasses.scan()) {
            concrete = listeners(scan).stream().filter(type -> !type.isAbstract()).map(ClassInfo::getName).toList();
            pluginNest = scan.getAllClasses().stream()
                    .map(type -> type.getName().replace('.', '/'))
                    .filter(name -> name.equals(PLUGIN_CLASS_NAME) || name.startsWith(PLUGIN_CLASS_NAME + "$"))
                    .toList();
        }
        Assertions.assertThat(pluginNest).as("the plugin class and its nested and anonymous classes").contains(PLUGIN_CLASS_NAME);

        Registrations registrations = Registrations.none();
        for (String type : pluginNest) {
            registrations = registrations.and(registeredBy(type));
        }
        Set<String> registered = new TreeSet<>(registrations.types());
        Registrations pluginRegistrations = registrations;
        REGISTERED_ELSEWHERE.forEach((listener, registrar) -> {
            Assertions.assertThat(pluginRegistrations.built())
                    .as("%s is allowed to register %s, but the plugin class never builds it", registrar, listener)
                    .contains(registrar);
            Assertions.assertThat(registeredByOrFail(registrar).types())
                    .as("%s is allowed to be registered by %s, which does not register it", listener, registrar)
                    .contains(listener);
        });
        registered.addAll(REGISTERED_ELSEWHERE.keySet());

        Assertions.assertThat(concrete)
                .as("concrete listeners found by kind")
                .hasSizeGreaterThanOrEqualTo(LISTENERS_AT_LEAST);
        Assertions.assertThat(concrete.stream().filter(name -> !registered.contains(name)).toList())
                .as("""
                        these listeners exist and nothing hands them to registerListeners(...) or \
                        registerPacketListeners(...) in the plugin class and its nested classes, or to registerEvents, so \
                        the events they handle are not handled at all. An array of listeners counts only when it reaches \
                        one of those calls. %s""", registrations.unseenNote())
                .isEmpty();
        Assertions.assertThat(REGISTERED_ELSEWHERE.keySet())
                .as("an entry of REGISTERED_ELSEWHERE that is no longer a listener")
                .isSubsetOf(concrete);
    }

    @Test
    @DisplayName("the plugin's two registration helpers register every listener they are handed")
    void theRegistrationHelpersRegisterEveryElement() throws Exception {
        ClassNode plugin = classNode(PLUGIN_CLASS_NAME);

        Assertions.assertThat(registersEachElement(plugin, REGISTER_LISTENERS, REGISTER_LISTENERS_DESCRIPTOR,
                        call -> call.name.equals(REGISTER_EVENTS) && call.desc.equals(REGISTER_EVENTS_DESCRIPTOR)))
                .as("registerListeners(Listener...) loops over its listeners and hands each to registerEvents")
                .isTrue();
        Assertions.assertThat(registersEachElement(plugin, REGISTER_PACKET_LISTENERS, REGISTER_PACKET_LISTENERS_DESCRIPTOR,
                        call -> call.name.equals(PACKET_REGISTER) && call.owner.startsWith(PACKETEVENTS)))
                .as("registerPacketListeners(PacketListenerAbstract...) loops over its listeners and hands each to "
                        + "packetevents' registerListener")
                .isTrue();
    }

    /**
     * Whether {@code name} with {@code descriptor} on {@code type} has a loop, and in it a call that
     * {@code registers} is handed an element of the method's array parameter.
     */
    private static boolean registersEachElement(ClassNode type, String name, String descriptor,
                                                Predicate<MethodInsnNode> registers) throws AnalyzerException {
        MethodNode helper = type.methods.stream()
                .filter(method -> method.name.equals(name) && method.desc.equals(descriptor))
                .findFirst()
                .orElseThrow(() -> new AssertionError(type.name + " has no " + name + descriptor + " to hand listeners to"));
        Frame<BasicValue>[] frames = new Analyzer<>(new TrackedValues()).analyze(type.name, helper);
        boolean loops = IntStream.range(0, helper.instructions.size())
                .mapToObj(helper.instructions::get)
                .anyMatch(instruction -> instruction instanceof JumpInsnNode jump
                        && helper.instructions.indexOf(jump.label) < helper.instructions.indexOf(jump));
        boolean handsEachElement = IntStream.range(0, helper.instructions.size())
                .filter(at -> frames[at] != null && helper.instructions.get(at) instanceof MethodInsnNode call && registers.test(call))
                .anyMatch(at -> listenerArgument(helper.instructions.get(at), frames[at]) instanceof ElementOfParameter);
        return loops && handsEachElement;
    }

    /** The listener a registering call is handed: the one argument of packetevents', the first of {@code registerEvents}. */
    private static BasicValue listenerArgument(AbstractInsnNode call, Frame<BasicValue> frame) {
        int arguments = Type.getArgumentCount(((MethodInsnNode) call).desc);
        return frame.getStack(frame.getStackSize() - arguments);
    }

    private static Registrations registeredByOrFail(String internalName) {
        try {
            return registeredBy(internalName);
        } catch (IOException | AnalyzerException e) {
            throw new IllegalStateException("could not read " + internalName, e);
        }
    }

    /**
     * What a class registers, read from its bytecode: each element of an array of Bukkit or
     * packetevents listeners it builds that reaches a call to the plugin's {@code registerListeners(...)}
     * or {@code registerPacketListeners(...)}, and the listener of each {@code registerEvents} call, each
     * by its static type. An array built and never handed on registers nothing, wherever its {@code new}
     * is written. Lambdas are methods of the class that writes them, so they are read too.
     */
    private static Registrations registeredBy(String internalName) throws IOException, AnalyzerException {
        ClassNode type = classNode(internalName);
        Registrations found = Registrations.none();
        for (MethodNode method : type.methods) {
            if (!isRegistrationHelper(type, method)) {
                found = found.and(registeredIn(type, method));
            }
        }
        return found;
    }

    /** The plugin's {@code registerListeners(...)} and {@code registerPacketListeners(...)}, which register what they are handed, held on their own. */
    private static boolean isRegistrationHelper(ClassNode type, MethodNode method) {
        return type.name.equals(PLUGIN_CLASS_NAME)
                && (method.name.equals(REGISTER_LISTENERS) && method.desc.equals(REGISTER_LISTENERS_DESCRIPTOR)
                || method.name.equals(REGISTER_PACKET_LISTENERS) && method.desc.equals(REGISTER_PACKET_LISTENERS_DESCRIPTOR));
    }

    private static ClassNode classNode(String internalName) throws IOException {
        ClassNode type = new ClassNode();
        try (InputStream in = ConventionTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("no bytecode for " + internalName);
            }
            new ClassReader(in).accept(type, ClassReader.SKIP_FRAMES);
        }
        return type;
    }

    private static Registrations registeredIn(ClassNode type, MethodNode method) throws AnalyzerException {
        Frame<BasicValue>[] frames = new Analyzer<>(new TrackedValues()).analyze(type.name, method);
        String where = type.name.substring(type.name.lastIndexOf('/') + 1) + "#" + method.name;
        Map<AbstractInsnNode, List<BasicValue>> elements = new HashMap<>();
        Set<AbstractInsnNode> handed = new HashSet<>();
        List<String> unseen = new ArrayList<>();
        Set<String> direct = new TreeSet<>();
        Set<String> built = new TreeSet<>();
        for (int at = 0; at < method.instructions.size(); at++) {
            AbstractInsnNode instruction = method.instructions.get(at);
            Frame<BasicValue> frame = frames[at];
            if (frame == null) {
                continue;
            }
            int top = frame.getStackSize() - 1;
            if (instruction.getOpcode() == Opcodes.NEW) {
                built.add(((TypeInsnNode) instruction).desc);
            } else if (instruction.getOpcode() == Opcodes.AASTORE && frame.getStack(top - 2) instanceof MadeArray array) {
                elements.computeIfAbsent(array.made(), _ -> new ArrayList<>()).add(frame.getStack(top));
            } else if (instruction instanceof MethodInsnNode call && handsAnArray(call)) {
                if (frame.getStack(top) instanceof MadeArray array) {
                    handed.add(array.made());
                } else {
                    unseen.add(where + " hands " + call.name + " an array it did not build there");
                }
            } else if (instruction instanceof MethodInsnNode call && call.name.equals(REGISTER_EVENTS)
                    && call.desc.equals(REGISTER_EVENTS_DESCRIPTOR)) {
                direct.add(staticType(frame.getStack(top - 1)));
            }
        }
        Set<String> types = new TreeSet<>(direct);
        handed.stream().flatMap(array -> elements.getOrDefault(array, List.of()).stream())
                .map(ConventionTest::staticType)
                .forEach(types::add);
        return new Registrations(types, unseen, built).withUnseenTypes(where);
    }

    /** A call to the plugin's own {@code registerListeners(...)} or {@code registerPacketListeners(...)}. */
    private static boolean handsAnArray(MethodInsnNode call) {
        return call.owner.equals(PLUGIN_CLASS_NAME)
                && (call.name.equals(REGISTER_LISTENERS) && call.desc.equals(REGISTER_LISTENERS_DESCRIPTOR)
                || call.name.equals(REGISTER_PACKET_LISTENERS) && call.desc.equals(REGISTER_PACKET_LISTENERS_DESCRIPTOR));
    }

    /** The class name a value is known by, or {@code java.lang.Object} when two paths into it disagree. */
    private static String staticType(BasicValue value) {
        Type type = value.getType();
        return type == null ? "java.lang.Object" : type.getClassName();
    }

    /**
     * What some classes register, by static type; what they hand on that this test cannot see as a
     * listener class; and what they build.
     */
    private record Registrations(Set<String> types, List<String> unseen, Set<String> built) {

        static Registrations none() {
            return new Registrations(Set.of(), List.of(), Set.of());
        }

        Registrations and(Registrations more) {
            Set<String> allTypes = new TreeSet<>(types);
            allTypes.addAll(more.types);
            List<String> allUnseen = new ArrayList<>(unseen);
            allUnseen.addAll(more.unseen);
            Set<String> allBuilt = new TreeSet<>(built);
            allBuilt.addAll(more.built);
            return new Registrations(allTypes, allUnseen, allBuilt);
        }

        /** Notes each registered static type that is not a class of the plugin's, such as a ternary's or a helper's {@code Listener}. */
        Registrations withUnseenTypes(String where) {
            List<String> allUnseen = new ArrayList<>(unseen);
            types.stream()
                    .filter(type -> !type.startsWith("com.minecraftcitiesnetwork.homelandsecurity."))
                    .forEach(type -> allUnseen.add(where + " registers a listener known only as " + type
                            + " (a ternary, or a helper that returns a listener interface), so which class it is cannot be read"));
            return new Registrations(types, allUnseen, built);
        }

        String unseenNote() {
            return unseen.isEmpty()
                    ? "Every listener registered is known by its own class."
                    : "These registrations do not show which listener class they register, and may be the missing one: " + unseen;
        }
    }

    /** An array of references, and the instruction that made it, so it can be followed to where it is handed. */
    private static final class MadeArray extends BasicValue {

        private final AbstractInsnNode made;

        MadeArray(Type type, AbstractInsnNode made) {
            super(type);
            this.made = made;
        }

        AbstractInsnNode made() {
            return made;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof MadeArray array && array.made == made && super.equals(other);
        }

        @Override
        public int hashCode() {
            return 31 * super.hashCode() + System.identityHashCode(made);
        }
    }

    /** A method's array parameter. */
    private static final class ArrayParameter extends BasicValue {

        ArrayParameter(Type type) {
            super(type);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ArrayParameter && super.equals(other);
        }

        @Override
        public int hashCode() {
            return 7 * super.hashCode();
        }
    }

    /** An element read out of a method's array parameter. */
    private static final class ElementOfParameter extends BasicValue {

        ElementOfParameter(Type type) {
            super(type);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ElementOfParameter && super.equals(other);
        }

        @Override
        public int hashCode() {
            return 11 * super.hashCode();
        }
    }

    /**
     * Values that keep the type they were made with, so a listener reads as its own class and not as an
     * object; arrays that keep where they were made; and a method's array parameter and its elements.
     */
    private static final class TrackedValues extends BasicInterpreter {

        TrackedValues() {
            super(Opcodes.ASM9);
        }

        @Override
        public BasicValue newValue(Type type) {
            if (type != null && (type.getSort() == Type.OBJECT || type.getSort() == Type.ARRAY)) {
                return new BasicValue(type);
            }
            return super.newValue(type);
        }

        @Override
        public BasicValue newParameterValue(boolean isInstanceMethod, int local, Type type) {
            if (type.getSort() == Type.ARRAY) {
                return new ArrayParameter(type);
            }
            return newValue(type);
        }

        @Override
        public BasicValue unaryOperation(AbstractInsnNode insn, BasicValue value) throws AnalyzerException {
            if (insn.getOpcode() == Opcodes.ANEWARRAY) {
                return new MadeArray(Type.getType("[" + Type.getObjectType(((TypeInsnNode) insn).desc).getDescriptor()), insn);
            }
            return super.unaryOperation(insn, value);
        }

        @Override
        public BasicValue binaryOperation(AbstractInsnNode insn, BasicValue value1, BasicValue value2) throws AnalyzerException {
            if (insn.getOpcode() == Opcodes.AALOAD && value1 instanceof ArrayParameter array) {
                return new ElementOfParameter(array.getType().getElementType());
            }
            if (insn.getOpcode() == Opcodes.AALOAD && value1.getType() != null && value1.getType().getSort() == Type.ARRAY) {
                return newValue(Type.getType(value1.getType().getDescriptor().substring(1)));
            }
            return super.binaryOperation(insn, value1, value2);
        }

        @Override
        public BasicValue merge(BasicValue value1, BasicValue value2) {
            return value1.equals(value2) ? value1 : BasicValue.REFERENCE_VALUE;
        }
    }

    /**
     * Two blind spots, both on purpose. The pattern reads one statement, so a message first read into a
     * local variable and logged on the next line is not seen. And it scans the main sources only, so a
     * test that logs a message is not held to it.
     */
    @Test
    @DisplayName("a failure is logged with its exception, never with its message in the text")
    void aLoggedFailureCarriesItsException() throws IOException {
        List<String> offenders = mainSources().entrySet().stream()
                .filter(entry -> !entry.getKey().endsWith("StyledLog.java"))
                .flatMap(entry -> MESSAGE_IN_LOG.matcher(entry.getValue()).results()
                        .map(found -> entry.getKey() + ":" + lineOf(entry.getValue(), found.end())))
                .toList();

        Assertions.assertThat(offenders)
                .as("""
                        These StyledLog statements put an exception's text into the log line.

                        Pass the Throwable, as StyledLog.error(logger, prefix, message, throwable) \
                        does, so the logger prints its stack trace and cause. For an expected outcome \
                        on a path that repeats, use StyledLog.warnExpected.""")
                .isEmpty();
    }

    private static int lineOf(String source, int offset) {
        return (int) source.substring(0, offset).chars().filter(character -> character == '\n').count() + 1;
    }

    /** Every class of the plugin that handles Bukkit or packetevents events, directly or by inheritance. */
    private static List<ClassInfo> listeners(ScanResult scan) {
        List<ClassInfo> found = new ArrayList<>();
        for (ClassInfo type : scan.getAllClasses()) {
            if (type.isInterface() || !isMainClass(type)) {
                continue;
            }
            boolean listens = type.implementsInterface(BUKKIT_LISTENER)
                    || type.getSuperclasses().stream().anyMatch(parent -> PACKET_LISTENER.equals(parent.getName()));
            if (listens) {
                found.add(type);
            }
        }
        return found;
    }

    /** Whether the class is declared in a module's {@code src/main/java}, which leaves out the fixtures of the tests. */
    private static boolean isMainClass(ClassInfo type) {
        String source = type.getName().split("\\$")[0].replace('.', '/') + ".java";
        return Modules.mainJava().stream().anyMatch(sources -> Files.exists(sources.resolve(source)));
    }

    private static Set<String> usedPermissions() throws IOException {
        return mainSources().values().stream()
                .flatMap(source -> matches(PERMISSION.matcher(source), 1, ""))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** The names of the files under {@code src/main/java} whose text matches {@code pattern}. */
    private static List<String> sourcesMatching(Pattern pattern) throws IOException {
        List<String> matching = new ArrayList<>();
        mainSources().forEach((file, source) -> {
            if (pattern.matcher(source).find()) {
                matching.add(file.getFileName().toString());
            }
        });
        return matching;
    }

    /** Read once for the whole class: every test only reads it. */
    private static Map<Path, String> mainSourcesRead;

    /** Every {@code .java} file under each module's {@code src/main/java}, with its text. */
    private static synchronized Map<Path, String> mainSources() throws IOException {
        if (mainSourcesRead == null) {
            Map<Path, String> sources = new TreeMap<>();
            for (Path root : Modules.mainJava()) {
                sources.putAll(sourcesUnder(root));
            }
            mainSourcesRead = Collections.unmodifiableMap(sources);
        }
        return mainSourcesRead;
    }

    /** The {@code .java} files under one source folder, with their text. Fails on a folder with none. */
    private static Map<Path, String> sourcesUnder(Path root) throws IOException {
        Map<Path, String> sources = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                sources.put(file, Files.readString(file));
            }
        }
        Assertions.assertThat(sources).as("main sources under %s", root).isNotEmpty();
        return sources;
    }

    private static Set<String> declaredPermissions() throws IOException {
        Set<String> declared = new TreeSet<>();
        for (String line : Files.readAllLines(Modules.mainResource("paper-plugin.yml"))) {
            String trimmed = line.trim();
            if (trimmed.startsWith("homelandsecurity.") && trimmed.endsWith(":")) {
                declared.add(trimmed.substring(0, trimmed.length() - 1));
            }
        }
        return declared;
    }
}
