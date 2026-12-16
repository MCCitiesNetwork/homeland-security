package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Holds each class to its own feature's host.
 * <p>
 * A host is an interface that lists what one feature's classes ask of the plugin: {@code JailHost} for
 * {@code jail} and its sub-packages. The plugin class implements every host, so a host keeps a class off
 * the plugin and says what the feature reads. It says so only while each class takes its own feature's
 * host. A jail screen handed a {@code ConfigHost} could reload the plugin, and one that called through
 * {@code recordHost().investigationHost().adminHost()} could reach anything the admin tools can.
 * <p>
 * So a class takes, in a field or a parameter or a return, only its feature's host and the hosts that
 * host extends, and {@code DialogHost} and {@code CommandHost}, which the menu engine and the command
 * registration take from every feature. A class calls methods only on those same
 * hosts, and casts to no other. It reaches another feature only through an {@code xHost()} accessor on
 * its own host, and only hands that host on: every such crossing is in {@link #CROSSINGS} with its
 * reason, a new one fails until it is listed, and a listed one nothing uses any more fails too.
 * <p>
 * A class never names the plugin class or {@code HomelandSecurityApi} either: the api hands out every
 * published manager, so a host that gave it out would be a way round the host. {@link #WHOLE_PLUGIN_ALLOWED}
 * lists the classes that do, with why. A field read ({@code GETFIELD}, {@code GETSTATIC}) counts as a
 * reach as a call does, and a host's {@code default} methods are held to the same rule as any class.
 * <p>
 * Read from the bytecode, so a lambda, a method reference, a nested class and an inline qualified name
 * all count.
 */
class HostReachTest {

    private static final String BASE = "com/minecraftcitiesnetwork/homelandsecurity/";
    private static final String PLUGIN = BASE + "paper/HomelandSecurity";
    private static final String API = BASE + "api/HomelandSecurityApi";
    private static final Set<String> WHOLE_PLUGIN = Set.of(PLUGIN, API);
    private static final String DIALOG_HOST = BASE + "dialog/DialogHost";
    private static final String COMMAND_HOST = BASE + "command/CommandHost";
    private static final Pattern NAMED_TYPE = Pattern.compile("L([\\w/$]+)[;<]");

    /** Hosts that are not their package's feature host, each with the one class allowed to take it. */
    private static final Map<String, String> EXTRA_HOSTS = Map.of(
            BASE + "command/CommandTreeHost", BASE + "command/HomelandSecurityCommands");

    /**
     * Each place one feature reaches another's host by name, as "feature -> Host", with why. The two
     * features open each other's screens, and interfaces cannot extend in a circle.
     */
    private static final Map<String, String> CROSSINGS = Map.ofEntries(
            Map.entry("admin -> InvestigationHost", "the case and search admin commands run Case Admin's actions and open Admin Search"),
            Map.entry("admin -> JailHost", "/hs admin jail opens the jail list"),
            Map.entry("fine -> JailHost", "a debt opens the jailing its fine was levied at"),
            Map.entry("fine -> RecordHost", "a debt opens its debtor's player file"),
            Map.entry("home -> FineHost", "Home opens My Debts and Outstanding Debts"),
            Map.entry("investigation -> RecordHost", "a case opens a voiding, a record's summary of it, and the Voided list"),
            Map.entry("jail -> RecordHost", "a jailing opens the criminal record and the audit it is part of"),
            Map.entry("record -> FineHost", "My Status and the player file open the debt screens"),
            Map.entry("record -> InvestigationHost", "a record, a player file and a void open the cases they list"),
            Map.entry("record -> JailHost", "a record, My Status and the player file open the jail history, Surrender and the jail list"));

    /**
     * The classes allowed to name the whole plugin, the plugin class or the published
     * {@code HomelandSecurityApi}, which hands out every manager. A host keeps a class off both, so a
     * class here is one the CLAUDE.md Wiring section names as still taking the whole plugin. Each is
     * matched with its nested classes. A listed class nothing names it in any more fails.
     */
    private static final Map<String, String> WHOLE_PLUGIN_ALLOWED = Map.ofEntries(
            Map.entry(BASE + "investigation/clue/driven/DrivenItemDtoImp",
                    "a value type the config loader builds, which resolves its own Nexo item through HomelandSecurity.instance()"));

    private static Map<String, ClassNode> classes;
    private static Map<String, Set<String>> hosts;

    @BeforeAll
    static void scanOnce() throws IOException {
        classes = new TreeMap<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                classes.put(type.getName().replace('.', '/'), read(type));
            }
        }
        Assertions.assertThat(classes).as("the scan found the plugin's classes").hasSizeGreaterThan(1000);
        hosts = hostsOf(classes.get(PLUGIN));
        Assertions.assertThat(hosts).as("the hosts the plugin class implements").hasSizeGreaterThan(10);
    }

    @Test
    @DisplayName("each host is the host of the feature whose package holds it")
    void eachHostIsItsFeaturesHost() {
        Set<String> misnamed = new TreeSet<>(hosts.keySet());
        misnamed.removeIf(host -> featureHost(feature(host)).filter(host::equals).isPresent());
        misnamed.removeAll(EXTRA_HOSTS.keySet());
        Assertions.assertThat(misnamed)
                .as("a host is named for its feature and sits in the feature's top package, as jail.JailHost does")
                .isEmpty();
        EXTRA_HOSTS.forEach((host, taker) -> Assertions.assertThat(classes.get(taker).methods.stream()
                        .anyMatch(method -> method.desc.contains("L" + host + ";")))
                .as("%s no longer takes %s; take it out of EXTRA_HOSTS", simple(taker), simple(host))
                .isTrue());
    }

    @Test
    @DisplayName("a class takes, calls and casts to only its own feature's host and the hosts it extends")
    void eachClassStaysOnItsOwnHost() {
        Set<String> found = new TreeSet<>();
        featureClasses().forEach(type -> found.addAll(strayReach(type)));
        Assertions.assertThat(String.join("\n", found))
                .as("""
                        These classes reach a host that is not their feature's.

                        Take the host of the feature the class is in, and add to it the method the class needs. \
                        To open another feature's screen, hand on the host its own host reaches by name, and \
                        call nothing on it.""")
                .isEmpty();
    }

    @Test
    @DisplayName("only the listed classes name the plugin class or HomelandSecurityApi, and every listed one does")
    void onlyTheListedClassesNameTheWholePlugin() {
        Map<String, Set<String>> named = new TreeMap<>();
        featureClasses().forEach(type -> {
            Set<String> found = wholePluginReach(type);
            if (!found.isEmpty()) {
                named.put(type.name, found);
            }
        });
        Map<String, Set<String>> unlisted = new TreeMap<>(named);
        unlisted.keySet().removeIf(this::wholePluginAllowed);
        Assertions.assertThat(unlisted.toString())
                .as("""
                        These classes name the plugin class or HomelandSecurityApi, which reaches every manager.

                        Take the feature's host, and add to it the method the class needs. Only a class in \
                        WHOLE_PLUGIN_ALLOWED may, with its reason.""")
                .isEqualTo("{}");
        Set<String> stale = new TreeSet<>(WHOLE_PLUGIN_ALLOWED.keySet());
        stale.removeIf(listed -> named.keySet().stream().anyMatch(type -> type.equals(listed) || type.startsWith(listed + "$")));
        Assertions.assertThat(stale).as("nothing names the whole plugin in these any more; remove them from WHOLE_PLUGIN_ALLOWED").isEmpty();
    }

    private boolean wholePluginAllowed(String type) {
        return WHOLE_PLUGIN_ALLOWED.keySet().stream().anyMatch(listed -> type.equals(listed) || type.startsWith(listed + "$"));
    }

    @Test
    @DisplayName("every crossing to another feature's host is listed, and every listed one is used")
    void everyCrossingIsListed() {
        Map<String, Set<String>> used = new TreeMap<>();
        featureClasses().forEach(type -> crossings(type).forEach(crossing ->
                used.computeIfAbsent(crossing, key -> new TreeSet<>()).add(type.name)));
        Set<String> unlisted = new TreeSet<>(used.keySet());
        unlisted.removeAll(CROSSINGS.keySet());
        Assertions.assertThat(unlisted.stream().map(crossing -> crossing + " by " + used.get(crossing)).toList())
                .as("these reach another feature's host by name and are not in CROSSINGS; add one with its reason, "
                        + "or add the method to the class's own host")
                .isEmpty();
        Set<String> stale = new TreeSet<>(CROSSINGS.keySet());
        stale.removeAll(used.keySet());
        Assertions.assertThat(stale).as("nothing makes these crossings any more; remove them from CROSSINGS").isEmpty();
    }

    /**
     * Every class of a feature, a host included, and not the plugin class, which implements them all, nor
     * the published api interface. A host is checked by what it does: its abstract methods are what it
     * lists, and only a default method has a body.
     */
    private static Stream<ClassNode> featureClasses() {
        return classes.values().stream()
                .filter(type -> !type.name.startsWith(BASE + "paper/") && !type.name.equals(API));
    }

    private static boolean isHost(ClassNode type) {
        return hosts.containsKey(type.name);
    }

    /** What the host lists is not checked, as every host lists others' accessors; what a class does is. */
    private static boolean isChecked(ClassNode type, MethodNode method) {
        return !isHost(type) || method.instructions.size() > 0;
    }

    /** The hosts a class of this feature may take and call: its feature's host and what it extends, and the two engine hosts. */
    private static Set<String> allowed(String type) {
        Set<String> allowed = new HashSet<>();
        featureHost(feature(type)).ifPresent(host -> allowed.addAll(hosts.get(host)));
        allowed.addAll(hosts.get(DIALOG_HOST));
        allowed.addAll(hosts.get(COMMAND_HOST));
        EXTRA_HOSTS.forEach((host, taker) -> {
            if (type.equals(taker) || type.startsWith(taker + "$")) {
                allowed.addAll(hosts.get(host));
            }
        });
        return allowed;
    }

    private static Set<String> strayReach(ClassNode type) {
        Set<String> allowed = allowed(type.name);
        Stream<String> fields = isHost(type)
                ? Stream.empty()
                : type.fields.stream().flatMap(field -> strayField(type, field, allowed));
        Stream<String> methods = type.methods.stream()
                .filter(method -> isChecked(type, method))
                .flatMap(method -> Stream.concat(straySignature(type, method, allowed), strayInstructions(type, method, allowed)));
        return Stream.concat(fields, methods).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Stream<String> strayField(ClassNode type, FieldNode field, Set<String> allowed) {
        return namedHosts(field.desc, field.signature).filter(host -> !allowed.contains(host))
                .map(host -> type.name + "." + field.name + " is a " + simple(host));
    }

    private static Stream<String> straySignature(ClassNode type, MethodNode method, Set<String> allowed) {
        return namedHosts(method.desc, method.signature).filter(host -> !allowed.contains(host))
                .map(host -> type.name + "." + method.name + " takes or returns a " + simple(host));
    }

    private static Stream<String> strayInstructions(ClassNode type, MethodNode method, Set<String> allowed) {
        String where = type.name + "." + method.name;
        return instructions(method).flatMap(instruction -> strayInstruction(where, instruction, allowed));
    }

    /** What one instruction reaches outside {@code allowed}. */
    private static Stream<String> strayInstruction(String where, AbstractInsnNode instruction, Set<String> allowed) {
        if (instruction instanceof MethodInsnNode call) {
            return hosts.containsKey(call.owner) && !allowed.contains(call.owner)
                    ? Stream.of(where + " calls " + simple(call.owner) + "." + call.name)
                    : Stream.empty();
        }
        if (instruction instanceof FieldInsnNode access) {
            return Stream.concat(Stream.of(access.owner).filter(hosts::containsKey), namedHosts(access.desc, null))
                    .filter(host -> !allowed.contains(host))
                    .map(host -> where + " reads " + simple(access.owner) + "." + access.name + " of " + simple(host));
        }
        if (instruction instanceof InvokeDynamicInsnNode dynamic) {
            return handles(dynamic).filter(handle -> hosts.containsKey(handle.getOwner()) && !allowed.contains(handle.getOwner()))
                    .map(handle -> where + " refers to " + simple(handle.getOwner()) + "::" + handle.getName());
        }
        if (instruction instanceof TypeInsnNode cast && hosts.containsKey(cast.desc) && !allowed.contains(cast.desc)) {
            return Stream.of(where + " casts to " + simple(cast.desc));
        }
        return Stream.empty();
    }

    /** Where a class names the plugin class or the published api: a type, a call, a field, a cast or a method reference. */
    private static Set<String> wholePluginReach(ClassNode type) {
        Stream<String> fields = type.fields.stream().flatMap(field -> namesWhole(field.desc, field.signature)
                .map(name -> type.name + "." + field.name + " is a " + simple(name)));
        Stream<String> methods = type.methods.stream().flatMap(method -> wholePluginReachOfMethod(type, method));
        return Stream.concat(fields, methods).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Stream<String> wholePluginReachOfMethod(ClassNode type, MethodNode method) {
        String where = type.name + "." + method.name;
        return Stream.concat(
                namesWhole(method.desc, method.signature).map(name -> where + " takes or returns a " + simple(name)),
                instructions(method).flatMap(instruction -> wholeNamedBy(instruction).map(name -> where + " uses " + simple(name))));
    }

    /** A method's instructions, in order. */
    private static Stream<AbstractInsnNode> instructions(MethodNode method) {
        return StreamSupport.stream(method.instructions.spliterator(), false);
    }

    private static Stream<String> wholeNamedBy(AbstractInsnNode instruction) {
        Stream<String> named = Stream.empty();
        if (instruction instanceof MethodInsnNode call) {
            named = Stream.concat(Stream.of(call.owner), namesWhole(call.desc, null));
        } else if (instruction instanceof FieldInsnNode access) {
            named = Stream.concat(Stream.of(access.owner), namesWhole(access.desc, null));
        } else if (instruction instanceof TypeInsnNode cast) {
            named = Stream.of(cast.desc);
        } else if (instruction instanceof InvokeDynamicInsnNode dynamic) {
            named = handles(dynamic).flatMap(handle -> Stream.concat(Stream.of(handle.getOwner()), namesWhole(handle.getDesc(), null)));
        }
        return named.filter(WHOLE_PLUGIN::contains);
    }

    private static Stream<String> namesWhole(String descriptor, String signature) {
        return typeNames(descriptor, signature).filter(WHOLE_PLUGIN::contains);
    }

    /** Each class a descriptor and a signature name, once. */
    private static Stream<String> typeNames(String descriptor, String signature) {
        return Stream.of(descriptor, signature == null ? "" : signature)
                .flatMap(text -> NAMED_TYPE.matcher(text).results())
                .map(match -> match.group(1))
                .distinct();
    }

    /** Each "feature -> Host" this class makes: a call on its own host that answers another feature's. */
    private static Set<String> crossings(ClassNode type) {
        Set<String> allowed = allowed(type.name);
        String feature = feature(type.name);
        Set<String> found = new TreeSet<>();
        type.methods.forEach(method -> calledHostMethods(method).filter(call -> allowed.contains(call.getOwner()))
                .map(call -> Type.getReturnType(call.getDesc()))
                .filter(answer -> answer.getSort() == Type.OBJECT && hosts.containsKey(answer.getInternalName()))
                .filter(answer -> !allowed.contains(answer.getInternalName()))
                .forEach(answer -> found.add(feature + " -> " + simple(answer.getInternalName()))));
        return found;
    }

    /** Every host method a method calls or refers to, as a handle. */
    private static Stream<Handle> calledHostMethods(MethodNode method) {
        return instructions(method).flatMap(HostReachTest::hostHandlesOf);
    }

    private static Stream<Handle> hostHandlesOf(AbstractInsnNode instruction) {
        if (instruction instanceof MethodInsnNode call && hosts.containsKey(call.owner)) {
            return Stream.of(new Handle(Opcodes.H_INVOKEINTERFACE, call.owner, call.name, call.desc, call.itf));
        }
        if (instruction instanceof InvokeDynamicInsnNode dynamic) {
            return handles(dynamic).filter(handle -> hosts.containsKey(handle.getOwner()));
        }
        return Stream.empty();
    }

    private static Stream<Handle> handles(InvokeDynamicInsnNode dynamic) {
        return Stream.of(dynamic.bsmArgs).filter(Handle.class::isInstance).map(Handle.class::cast);
    }

    private static Stream<String> namedHosts(String descriptor, String signature) {
        return typeNames(descriptor, signature).filter(hosts::containsKey);
    }

    /** Each host the plugin class implements, with every host it extends, itself included. */
    private static Map<String, Set<String>> hostsOf(ClassNode plugin) {
        Map<String, Set<String>> found = new HashMap<>();
        Deque<String> waiting = new ArrayDeque<>(plugin.interfaces);
        while (!waiting.isEmpty()) {
            String name = waiting.pop();
            ClassNode face = classes.get(name);
            if (face == null || found.containsKey(name) || !name.endsWith("Host")) {
                continue;
            }
            found.put(name, new HashSet<>());
            waiting.addAll(face.interfaces);
        }
        found.keySet().forEach(host -> found.get(host).addAll(ancestors(host, found.keySet())));
        return found;
    }

    private static Set<String> ancestors(String host, Set<String> all) {
        Set<String> found = new HashSet<>();
        Deque<String> waiting = new ArrayDeque<>(List.of(host));
        while (!waiting.isEmpty()) {
            String name = waiting.pop();
            if (all.contains(name) && found.add(name)) {
                waiting.addAll(classes.get(name).interfaces);
            }
        }
        return found;
    }

    /** The first package under the base package: {@code jail} for {@code jail.bail.BailMenu}. */
    private static String feature(String internalName) {
        String rest = internalName.substring(BASE.length());
        int slash = rest.indexOf('/');
        return slash < 0 ? "" : rest.substring(0, slash);
    }

    private static Optional<String> featureHost(String feature) {
        if (feature.isEmpty()) {
            return Optional.empty();
        }
        String name = BASE + feature + "/" + Character.toUpperCase(feature.charAt(0)) + feature.substring(1) + "Host";
        return hosts.containsKey(name) ? Optional.of(name) : Optional.empty();
    }

    private static String simple(String internalName) {
        return internalName.substring(internalName.lastIndexOf('/') + 1);
    }

    private static ClassNode read(ClassInfo type) throws IOException {
        try (InputStream in = type.getResource().open()) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES);
            return node;
        }
    }
}
