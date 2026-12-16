package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Keeps an optional plugin's classes from being resolved on a server that does not have it.
 * <p>
 * Naming a type is enough to make the JVM resolve it once the code that names it runs, and a lambda
 * is linked, its types with it, before the method it is handed to has run: {@code
 * optional.ifPresent(navigation -> ...)} resolves the type of {@code navigation} even when the
 * optional is empty. None of this is a compile error, and it fails only on a server nobody testing it
 * has, with a {@link NoClassDefFoundError} that a {@code catch (Exception)} does not catch. Hence tests
 * that read the bytecode, and that load the classes which are always built with the optional plugins
 * hidden.
 * <p>
 * {@code registerPlaceholders()} is a separate method purely so that PlaceholderAPI's classes are
 * never named inside {@code initIntegrations()}, which runs on every server. Inlining it compiles, passes
 * review as a simplification, and breaks every server without PlaceholderAPI.
 */
class SoftDependencyLoadingTest {

    private static final String GUARDED_METHOD = "initIntegrations";

    /**
     * Asked of {@code Modules}, not written here as {@code HomelandSecurity.class}. Naming the class
     * makes javac read it to compile this test, and its signatures mention packetevents - a
     * compileOnly dependency that is deliberately absent here. Which is the same class of problem
     * this test is about.
     */
    private static final String PLUGIN_CLASS = Modules.pluginClassInternalName();

    private static final String BASE = "com/minecraftcitiesnetwork/homelandsecurity/";

    /**
     * Package prefixes belonging to plugins that may legitimately be absent at runtime: one or more
     * for each soft dependency in {@code paper-plugin.yml}.
     */
    static final List<String> OPTIONAL_PACKAGES = List.of(
            "me/clip/",          // PlaceholderAPI
            "net/milkbowl/",     // Vault
            "net/essentialsx/",  // EssentialsX
            "net/ess3/",         // EssentialsX, its older api
            "com/nexomc/",       // Nexo
            "org/geysermc/",     // Floodgate
            "com/minecraftcitiesnetwork/namebook/", // Namebook
            "com/minecraftcitiesnetwork/directions/", // Directions
            "io/paradaux/treasury/", // Treasury
            "net/luckperms/",    // LuckPerms
            "io/github/md5sha256/playernotifications/", // PlayerNotifications
            "me/deecaad/");      // WeaponMechanics and MechanicsCore

    /**
     * Classes that name an optional plugin's types and are built only once that plugin is known to be
     * there, each with the gate and the methods that build or call it. A class reached only from other
     * classes on this list has no method of its own here. The test holds that nothing else in the
     * plugin builds or calls them.
     */
    private static final Map<String, Gate> GATED = Map.ofEntries(
            // initIntegrations, payoutBacking() is TREASURY.
            gate("economy/TreasuryPayoutServiceImp", "paper/HomelandSecurity#initIntegrations"),
            // initIntegrations, fineCollectionBacking() is TREASURY.
            gate("economy/TreasuryFineCollection", "paper/HomelandSecurity#initIntegrations"),
            // Called only by the two Treasury classes above.
            gate("economy/TreasuryGovernmentAccounts"),
            // initIntegrations, payoutBacking() is VAULT.
            gate("economy/VaultPayoutServiceImp", "paper/HomelandSecurity#initIntegrations"),
            // initIntegrations, economyBacking() is VAULT.
            gate("economy/VaultEconomyServiceImp", "paper/HomelandSecurity#initIntegrations"),
            // initIntegrations, fallbackOfflineMessageBacking() is ESSENTIALS.
            gate("notification/EssentialsOfflineMessageServiceImp", "paper/HomelandSecurity#initIntegrations"),
            // initIntegrations, preferredOfflineMessageBacking() is PLAYER_NOTIFICATIONS, through its register(...).
            gate("notification/PlayerNotificationsOfflineMessageServiceImp", "paper/HomelandSecurity#initIntegrations"),
            // initNexoService, when the server has a plugin named Nexo.
            gate("nexo/NexoServiceImp", "paper/HomelandSecurity#initNexoService"),
            // registerPlaceholders, which initIntegrations calls when shouldRegisterPlaceholders().
            gate("record/wanted/WantedStarsPlaceholders", "paper/HomelandSecurity#registerPlaceholders"),
            // findNamebook, which initIntegrations calls when preferredNameBacking() is NAMEBOOK.
            gate("profile/NamebookNameSource", "paper/HomelandSecurity#findNamebook"),
            // registerWeaponMechanics, which initIntegrations calls when firearmBacking() is WEAPON_MECHANICS.
            gate("investigation/fight/firearms/WeaponMechanicsFirearmIntegrationImp", "paper/HomelandSecurity#registerWeaponMechanics"),
            // Built only by WeaponMechanicsFirearmIntegrationImp, above.
            gate("investigation/fight/firearms/WeaponMechanicsShotListener"));

    /**
     * Classes built on every server that name an optional plugin's types, each with the one nested
     * class those types are confined to and the exercise that proves it: the class is loaded with every
     * optional plugin hidden, built, and each of its public methods called, with the plugin absent and
     * with a plugin of that name enabled whose classes cannot be loaded.
     */
    private static final Map<String, Bridged> BRIDGED = Map.of(
            BASE + "guide/DirectionServiceImp",
            new Bridged("DirectionsBridge", SoftDependencyLoadingTest::guidesWithoutDirections),
            BASE + "permission/PermissionServiceImp",
            new Bridged("LuckPermsBridge", SoftDependencyLoadingTest::changesPermissionsWithoutLuckPerms),
            BASE + "profile/ProfileServiceImp",
            new Bridged("FloodgateBridge", SoftDependencyLoadingTest::looksUpProfilesWithoutFloodgate));

    @Test
    @DisplayName("initIntegrations names no optional plugin's classes, in its lambdas and anonymous classes either")
    void initIntegrationsNamesNoOptionalClasses() throws IOException {
        ClassNode plugin = read(PLUGIN_CLASS);
        List<MethodNode> guarded = plugin.methods.stream().filter(method -> method.name.equals(GUARDED_METHOD)).toList();
        Assertions.assertThat(guarded)
                .as("%s has no method %s, so this test would read nothing. Point GUARDED_METHOD at the method "
                        + "that resolves the integrations.", PLUGIN_CLASS, GUARDED_METHOD)
                .isNotEmpty();

        Set<String> named = new TreeSet<>();
        Set<String> readClasses = new HashSet<>();
        Deque<MethodNode> toRead = new ArrayDeque<>(guarded);
        Set<MethodNode> read = new HashSet<>();
        while (!toRead.isEmpty()) {
            MethodNode method = toRead.pop();
            if (read.add(method)) {
                named.addAll(TypeReferences.inMethod(method));
                toRead.addAll(lambdaBodies(plugin, method));
                named.addAll(anonymousClassReferences(plugin, method, readClasses));
            }
        }

        Assertions.assertThat(optionalOnly(named))
                .as("""
                        %s refers to these types directly, and they belong to plugins that may not \
                        be installed.

                        This method runs on every server, so naming one is enough to make the JVM \
                        resolve a class that is not there. Keep the reference behind a small method \
                        of its own - registerPlaceholders() is the pattern - so it is resolved only \
                        when the branch that guards it actually runs.""", GUARDED_METHOD)
                .isEmpty();
    }

    @Test
    @DisplayName("every class naming an optional plugin is built behind its gate, or keeps it in a bridge")
    void everyClassNamingAnOptionalPluginIsGatedOrBridged() throws IOException {
        Map<String, ClassNode> classes = mainClasses();
        Map<String, Set<String>> optionalByClass = new TreeMap<>();
        classes.forEach((name, type) -> {
            Set<String> optional = optionalOnly(TypeReferences.inClass(type));
            if (!optional.isEmpty()) {
                optionalByClass.put(name, optional);
            }
        });
        Set<String> naming = optionalByClass.keySet().stream().map(SoftDependencyLoadingTest::topLevel)
                .collect(Collectors.toCollection(TreeSet::new));

        Assertions.assertThat(naming)
                .as("""
                        these classes name an optional plugin's types (%s) and are on neither list. Build one only \
                        behind that plugin's gate and add it to GATED, naming the gate; or, for a class every \
                        server builds, move every such reference, lambdas included, into a private static nested \
                        bridge touched only once the plugin is known to be enabled, and add it to BRIDGED with an \
                        exercise, as PermissionServiceImp's LuckPermsBridge is""", optionalByClass)
                .isSubsetOf(union(GATED.keySet(), BRIDGED.keySet()));

        BRIDGED.forEach((outer, bridged) -> Assertions.assertThat(nestOf(outer, optionalByClass.keySet()))
                .as("%s is built on every server, so only its bridge may name an optional plugin's types. Found: %s",
                        outer, slice(optionalByClass, nestOf(outer, optionalByClass.keySet())))
                .containsExactly(outer + "$" + bridged.bridge()));

        GATED.forEach((gated, gate) -> Assertions.assertThat(callersOf(gated, classes))
                .as("%s may only be built or called behind its gate, from %s. Anything else that reaches it resolves "
                        + "the optional plugin's classes on a server without it", gated, gate.callers())
                .containsExactlyInAnyOrderElementsOf(gate.callers()));

        Assertions.assertThat(GATED.keySet())
                .as("an entry of GATED that neither names an optional plugin nor builds a class that does is stale")
                .allSatisfy(gated -> Assertions.assertThat(naming.contains(gated) || referencesAnotherGated(gated, classes))
                        .as(gated).isTrue());
    }

    @Test
    @DisplayName("each class every server builds works with its optional plugin hidden")
    void eachBridgedClassWorksWithItsPluginHidden() throws Exception {
        for (Map.Entry<String, Bridged> entry : BRIDGED.entrySet()) {
            Class<?> hidden = new WithoutOptionalPlugins(entry.getKey()).loadClass(entry.getKey().replace('/', '.'));
            Assertions.assertThatCode(() -> entry.getValue().exercise().run(hidden))
                    .as("%s with every optional plugin hidden", entry.getKey())
                    .doesNotThrowAnyException();
        }
    }

    // --- The exercises: each builds its class with the plugin absent, and calls every public method.

    private static void guidesWithoutDirections(Class<?> hidden) throws Exception {
        PluginManager plugins = Mockito.mock(PluginManager.class);
        Plugin plugin = pluginWith(plugins);
        DirectionService service = (DirectionService) hidden.getConstructor(Plugin.class, Logger.class)
                .newInstance(plugin, Loggers.quiet("SoftDependencyLoadingTest"));
        Player player = player();
        Location destination = new Location(null, 10.5, 64, -20.5);

        guide(service, player, destination);
        // A plugin of that name, enabled, that is not the Directions this plugin was built against.
        enabledPluginNamed("Directions", plugins);
        guide(service, player, destination);
    }

    private static void guide(DirectionService service, Player player, Location destination) {
        service.startGuidance(player, destination);
        Assertions.assertThat(service.isGuiding(player)).isFalse();
        Assertions.assertThat(service.getGuidanceDestination(player)).isEmpty();
        Assertions.assertThat(service.stopGuidanceTo(player, destination)).isFalse();
        Assertions.assertThat(service.stopGuidance(player)).isFalse();
        service.stopAll();
    }

    private static void changesPermissionsWithoutLuckPerms(Class<?> hidden) throws Exception {
        PluginManager plugins = Mockito.mock(PluginManager.class);
        Plugin plugin = pluginWith(plugins);
        PermissionService service = (PermissionService) hidden.getConstructor(Plugin.class, Logger.class)
                .newInstance(plugin, Loggers.quiet("SoftDependencyLoadingTest"));

        Assertions.assertThat(service.isAvailable()).isFalse();
        changePermissions(service);
        enabledPluginNamed("LuckPerms", plugins);
        Assertions.assertThat(service.isAvailable()).isTrue();
        changePermissions(service);
    }

    private static void changePermissions(PermissionService service) {
        UUID player = UUID.fromString("5f1c1d7e-3a8b-4c2d-9e0f-1a2b3c4d5e6f");
        List<String> names = List.of("prisoner");
        service.addToGroups(player, names).join();
        service.removeFromGroups(player, names).join();
        service.addPermissions(player, names).join();
        service.removePermissions(player, names).join();
    }

    /** Floodgate is off: the plugin passes true only once Floodgate's API has loaded. Every lookup is a Java one, so none goes to the network. */
    private static void looksUpProfilesWithoutFloodgate(Class<?> hidden) throws Exception {
        UUID javaPlayer = UUID.fromString("0f8e7d6c-5b4a-4392-8170-6e5d4c3b2a19");
        ClassLoader loader = hidden.getClassLoader();
        Class<?> nameSource = loader.loadClass("com.minecraftcitiesnetwork.homelandsecurity.profile.NameSource");
        Class<?> paperProfiles = loader.loadClass("com.minecraftcitiesnetwork.homelandsecurity.profile.PaperProfileNameSource");
        Constructor<?> forTests = hidden.getDeclaredConstructor(nameSource, paperProfiles, Function.class, InstantSource.class, boolean.class);
        forTests.setAccessible(true);
        Function<UUID, Optional<String>> knownNames = _ -> Optional.empty();
        ProfileService service = (ProfileService) forTests.newInstance(
                Mockito.mock(nameSource, (InvocationOnMock call) -> foundOnlyByName(call, javaPlayer)),
                Mockito.mock(paperProfiles, (InvocationOnMock call) -> foundOnlyByName(call, javaPlayer)),
                knownNames,
                InstantSource.fixed(Instant.parse("2031-04-17T09:21:43Z")),
                false);

        Method isBedrockId = hidden.getMethod("isBedrockId", UUID.class);
        Assertions.assertThat(isBedrockId.invoke(null, javaPlayer)).isEqualTo(false);
        Assertions.assertThat(service.getName(javaPlayer).join()).isEmpty();
        Assertions.assertThat(service.getUUID("Steve").join()).contains(javaPlayer);
        Assertions.assertThat(service.getSkin(javaPlayer).join()).isEmpty();
    }

    /** A name source that knows one player by name and nobody's name or profile. */
    private static Object foundOnlyByName(InvocationOnMock call, UUID player) {
        if (!call.getMethod().getReturnType().equals(CompletableFuture.class)) {
            return null;
        }
        return CompletableFuture.completedFuture(call.getMethod().getName().equals("uuidOf") ? Optional.of(player) : Optional.empty());
    }

    private static Plugin pluginWith(PluginManager plugins) {
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPluginManager()).thenReturn(plugins);
        Plugin plugin = Mockito.mock(Plugin.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        return plugin;
    }

    private static void enabledPluginNamed(String name, PluginManager plugins) {
        Plugin named = Mockito.mock(Plugin.class);
        Mockito.when(named.getName()).thenReturn(name);
        Mockito.when(named.isEnabled()).thenReturn(true);
        Mockito.when(plugins.getPlugin(name)).thenReturn(named);
    }

    private static Player player() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(UUID.fromString("9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d"));
        Mockito.when(player.getName()).thenReturn("Steve");
        return player;
    }

    // --- Reading the bytecode.

    /** The synthetic methods of {@code owner} that {@code method} makes lambdas or method references of. */
    private static List<MethodNode> lambdaBodies(ClassNode owner, MethodNode method) {
        Set<String> handles = new HashSet<>();
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                handles.addAll(handlesOn(owner.name, dynamic.bsmArgs));
            }
        }
        return owner.methods.stream()
                .filter(candidate -> (candidate.access & Opcodes.ACC_SYNTHETIC) != 0)
                .filter(candidate -> handles.contains(candidate.name + candidate.desc))
                .toList();
    }

    private static Set<String> handlesOn(String owner, Object[] arguments) {
        return Stream.of(arguments)
                .filter(Handle.class::isInstance)
                .map(Handle.class::cast)
                .filter(handle -> handle.getOwner().equals(owner))
                .map(handle -> handle.getName() + handle.getDesc())
                .collect(Collectors.toSet());
    }

    /** Every type named by the anonymous classes of {@code owner} that {@code method} builds, each class read once. */
    private static Set<String> anonymousClassReferences(ClassNode owner, MethodNode method, Set<String> alreadyRead) throws IOException {
        Set<String> named = new TreeSet<>();
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW
                    && type.desc.matches(Pattern.quote(owner.name) + "\\$\\d+") && alreadyRead.add(type.desc)) {
                named.addAll(TypeReferences.inClass(read(type.desc)));
            }
        }
        return named;
    }

    /** The classes outside {@code gated}'s nest and every gated nest that name it in a method, each as {@code Class#method}. */
    private static Set<String> callersOf(String gated, Map<String, ClassNode> classes) {
        Set<String> callers = new TreeSet<>();
        classes.forEach((name, type) -> {
            if (!GATED.containsKey(topLevel(name))) {
                callers.addAll(methodsNaming(type, gated));
            }
        });
        return callers;
    }

    private static Set<String> methodsNaming(ClassNode type, String target) {
        String where = type.name.substring(BASE.length());
        return type.methods.stream()
                .filter(method -> TypeReferences.inMethod(method).stream().anyMatch(named -> topLevel(named).equals(target)))
                .map(method -> where + "#" + enclosing(method.name))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean referencesAnotherGated(String gated, Map<String, ClassNode> classes) {
        return classes.entrySet().stream()
                .filter(entry -> topLevel(entry.getKey()).equals(gated))
                .flatMap(entry -> TypeReferences.inClass(entry.getValue()).stream())
                .map(SoftDependencyLoadingTest::topLevel)
                .anyMatch(named -> !named.equals(gated) && GATED.containsKey(named));
    }

    /** A lambda's body is named for the method it was written in: {@code lambda$initIntegrations$3}. */
    private static String enclosing(String methodName) {
        if (methodName.startsWith("lambda$")) {
            String rest = methodName.substring("lambda$".length());
            return rest.substring(0, Math.max(rest.indexOf('$'), 0));
        }
        return methodName;
    }

    private static String topLevel(String internalName) {
        int nested = internalName.indexOf('$');
        return nested < 0 ? internalName : internalName.substring(0, nested);
    }

    private static Set<String> nestOf(String outer, Set<String> names) {
        return names.stream().filter(name -> topLevel(name).equals(outer)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Map<String, Set<String>> slice(Map<String, Set<String>> map, Set<String> keys) {
        Map<String, Set<String>> slice = new TreeMap<>(map);
        slice.keySet().retainAll(keys);
        return slice;
    }

    private static Set<String> optionalOnly(Set<String> named) {
        return named.stream()
                .filter(name -> OPTIONAL_PACKAGES.stream().anyMatch(name::startsWith))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> union(Set<String> one, Set<String> two) {
        Set<String> both = new TreeSet<>(one);
        both.addAll(two);
        return both;
    }

    private static Map<String, ClassNode> mainClasses() throws IOException {
        Map<String, ClassNode> classes = new TreeMap<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo info : scan.getAllClasses()) {
                classes.put(info.getName().replace('.', '/'), parse(info.getResource().load()));
            }
        }
        Assertions.assertThat(classes).as("main classes read").hasSizeGreaterThan(100);
        return classes;
    }

    private static ClassNode read(String internalName) throws IOException {
        return parse(bytesOf(internalName));
    }

    private static byte[] bytesOf(String internalName) throws IOException {
        try (InputStream in = SoftDependencyLoadingTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("no bytecode for " + internalName);
            }
            return in.readAllBytes();
        }
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, ClassReader.SKIP_FRAMES);
        return type;
    }

    private static Map.Entry<String, Gate> gate(String gated, String... callers) {
        return Map.entry(BASE + gated, new Gate(Set.of(callers)));
    }

    /** What builds or calls a gated class, each as {@code package/Class#method} under the plugin's package. */
    private record Gate(Set<String> callers) {
    }

    /** The nested class a bridged class keeps the optional types in, and the exercise that loads it without them. */
    private record Bridged(String bridge, Exercise exercise) {
    }

    @FunctionalInterface
    private interface Exercise {
        void run(Class<?> hidden) throws Exception;
    }

    /**
     * Every type a class or method names in its bytecode: its supertypes, field and method descriptors,
     * declared exceptions and annotations, and in each method body the owners and descriptors of every
     * field and method instruction, the types of {@code new}, casts, {@code instanceof} and arrays,
     * class constants, catch types, local variables, and each {@code invokedynamic}'s descriptor,
     * bootstrap method and bootstrap arguments. A lambda's body is a method of the class that makes it,
     * so a class read whole reads its lambdas.
     */
    private static final class TypeReferences {

        private TypeReferences() {
        }

        static Set<String> inClass(ClassNode type) {
            Set<String> named = new TreeSet<>();
            addInternal(named, type.superName);
            type.interfaces.forEach(face -> addInternal(named, face));
            addAnnotations(named, type.visibleAnnotations);
            addAnnotations(named, type.invisibleAnnotations);
            for (FieldNode field : type.fields) {
                addDescriptor(named, field.desc);
                addAnnotations(named, field.visibleAnnotations);
                addAnnotations(named, field.invisibleAnnotations);
            }
            for (MethodNode method : type.methods) {
                named.addAll(inMethod(method));
            }
            return named;
        }

        static Set<String> inMethod(MethodNode method) {
            Set<String> named = new TreeSet<>();
            addDescriptor(named, method.desc);
            method.exceptions.forEach(thrown -> addInternal(named, thrown));
            addAnnotations(named, method.visibleAnnotations);
            addAnnotations(named, method.invisibleAnnotations);
            for (TryCatchBlockNode handler : method.tryCatchBlocks) {
                addInternal(named, handler.type);
            }
            if (method.localVariables != null) {
                method.localVariables.stream().map((LocalVariableNode local) -> local.desc).forEach(desc -> addDescriptor(named, desc));
            }
            for (AbstractInsnNode instruction : method.instructions) {
                addInstruction(named, instruction);
            }
            return named;
        }

        private static void addInstruction(Set<String> named, AbstractInsnNode instruction) {
            switch (instruction) {
                case TypeInsnNode type -> addInternal(named, type.desc);
                case FieldInsnNode field -> {
                    addInternal(named, field.owner);
                    addDescriptor(named, field.desc);
                }
                case MethodInsnNode call -> {
                    addInternal(named, call.owner);
                    addDescriptor(named, call.desc);
                }
                case InvokeDynamicInsnNode dynamic -> {
                    addDescriptor(named, dynamic.desc);
                    addConstant(named, dynamic.bsm);
                    Stream.of(dynamic.bsmArgs).forEach(argument -> addConstant(named, argument));
                }
                case LdcInsnNode constant -> addConstant(named, constant.cst);
                case MultiANewArrayInsnNode array -> addDescriptor(named, array.desc);
                default -> {
                }
            }
        }

        private static void addConstant(Set<String> named, Object constant) {
            switch (constant) {
                case Type type -> addType(named, type);
                case Handle handle -> {
                    addInternal(named, handle.getOwner());
                    addDescriptor(named, handle.getDesc());
                }
                case ConstantDynamic dynamic -> {
                    addDescriptor(named, dynamic.getDescriptor());
                    addConstant(named, dynamic.getBootstrapMethod());
                    for (int at = 0; at < dynamic.getBootstrapMethodArgumentCount(); at++) {
                        addConstant(named, dynamic.getBootstrapMethodArgument(at));
                    }
                }
                default -> {
                }
            }
        }

        private static void addAnnotations(Set<String> named, List<AnnotationNode> annotations) {
            if (annotations != null) {
                annotations.forEach(annotation -> addDescriptor(named, annotation.desc));
            }
        }

        /** An internal name, or an array descriptor where an instruction takes one ({@code anewarray}, {@code checkcast}). */
        private static void addInternal(Set<String> named, String internalName) {
            if (internalName != null) {
                addType(named, internalName.startsWith("[") ? Type.getType(internalName) : Type.getObjectType(internalName));
            }
        }

        private static void addDescriptor(Set<String> named, String descriptor) {
            if (descriptor != null) {
                addType(named, descriptor.startsWith("(") ? Type.getMethodType(descriptor) : Type.getType(descriptor));
            }
        }

        private static void addType(Set<String> named, Type type) {
            switch (type.getSort()) {
                case Type.ARRAY -> addType(named, type.getElementType());
                case Type.OBJECT -> named.add(type.getInternalName());
                case Type.METHOD -> {
                    Stream.of(type.getArgumentTypes()).forEach(argument -> addType(named, argument));
                    addType(named, type.getReturnType());
                }
                default -> {
                }
            }
        }
    }

    /**
     * Loads one class, and the rest of its package, as a server without any optional plugin would: an
     * optional plugin's class is not found, and everything else comes from the tests' own class path, so
     * the mocks and the api interfaces are the ones the test holds.
     */
    private static final class WithoutOptionalPlugins extends ClassLoader {

        private final String packagePrefix;

        WithoutOptionalPlugins(String subject) {
            super(SoftDependencyLoadingTest.class.getClassLoader());
            this.packagePrefix = subject.substring(0, subject.lastIndexOf('/') + 1);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            String internal = name.replace('.', '/');
            if (OPTIONAL_PACKAGES.stream().anyMatch(internal::startsWith)) {
                throw new ClassNotFoundException(name + " belongs to an optional plugin, which this server does not have");
            }
            boolean inPackage = internal.startsWith(packagePrefix) && internal.indexOf('/', packagePrefix.length()) < 0;
            if (!inPackage) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    loaded = define(name, internal);
                }
                if (resolve) {
                    resolveClass(loaded);
                }
                return loaded;
            }
        }

        private Class<?> define(String name, String internal) throws ClassNotFoundException {
            try {
                byte[] bytes = bytesOf(internal);
                return defineClass(name, bytes, 0, bytes.length);
            } catch (IOException | IllegalStateException missing) {
                throw new ClassNotFoundException(name, missing);
            }
        }
    }
}
