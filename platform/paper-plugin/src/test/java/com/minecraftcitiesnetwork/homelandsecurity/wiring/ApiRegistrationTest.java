package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import com.minecraftcitiesnetwork.homelandsecurity.api.HomelandSecurityApi;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Keeps the api from being handed out before the plugin has finished starting.
 * <p>
 * Another plugin finds {@code HomelandSecurityApi} in the server's services. Registered in
 * {@code onEnable}, it was there five ticks before the boot chain built the jailing manager, the
 * investigations and the records, so a plugin that found it was handed getters that threw. The
 * registration is {@code registerApi}, and only a step at the end of the boot chain, which
 * {@code runBootChain} builds, calls it. No server runs here, so this reads the bytecode: of every
 * module's classes for who registers it, and of the plugin class and the classes nested in it for who
 * calls {@code registerApi}.
 */
class ApiRegistrationTest {

    private static final String PLUGIN = Modules.pluginClassInternalName();
    private static final String SERVICES_MANAGER = "org/bukkit/plugin/ServicesManager";
    private static final String REGISTER_API = "registerApi";
    /** The method that builds the boot chain, five ticks after onEnable. */
    private static final String BOOT_CHAIN = "runBootChain";

    @Test
    @DisplayName("the api is registered by registerApi alone, and unregistered on disable")
    void onlyRegisterApiRegisters() throws IOException {
        List<Call> calls = callsInEveryModule();

        Assertions.assertThat(calls)
                .filteredOn(call -> call.owner().equals(SERVICES_MANAGER) && call.callee().equals("register"))
                .extracting(Call::caller)
                .as("only registerApi registers a service, in any module; it checks every getter of the api first")
                .containsExactly(PLUGIN + "." + REGISTER_API);
        Assertions.assertThat(calls)
                .filteredOn(call -> call.owner().equals(SERVICES_MANAGER) && call.callee().equals("unregister"))
                .extracting(Call::caller)
                .as("onDisable takes the api out of the server's services, so nobody is handed managers being torn down")
                .containsExactly(PLUGIN + ".onDisable");
    }

    @Test
    @DisplayName("every method of the api is a getter that takes no argument, since registerApi asks each one")
    void everyApiMethodIsAGetter() {
        List<String> takingArguments = Stream.of(HomelandSecurityApi.class.getMethods())
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .filter(method -> method.getParameterCount() != 0)
                .map(Method::getName)
                .toList();

        Assertions.assertThat(takingArguments)
                .as("registerApi asks every getter before it registers the api, and cannot ask one that takes an argument")
                .isEmpty();
    }

    @Test
    @DisplayName("registerApi is called only from a step of the boot chain, never from onEnable")
    void registerApiRunsAtTheEndOfTheBootChain() throws IOException {
        List<Path> classFiles = pluginClassFiles();
        Assertions.assertThat(classFiles).as("the plugin class and the boot chain's anonymous classes").hasSizeGreaterThan(2);
        List<String> callers = callsIn(classFiles).stream()
                .filter(call -> call.owner().equals(PLUGIN) && call.callee().equals(REGISTER_API))
                .map(Call::caller)
                .toList();

        // lateInit schedules runBootChain, which builds the chain; javac names each of its lambdas,
        // nested ones too, lambda$runBootChain$N.
        Assertions.assertThat(callers)
                .as("registerApi is called from one lambda, the last step of the boot chain runBootChain builds")
                .hasSize(1)
                .allMatch(caller -> caller.startsWith(PLUGIN + ".lambda$" + BOOT_CHAIN + "$"),
                        "a lambda of " + BOOT_CHAIN);
        Assertions.assertThat(callers)
                .as("onEnable runs before the boot chain has built the managers the api hands out")
                .noneMatch(caller -> caller.endsWith(".onEnable") || caller.endsWith(".lateInit") || caller.endsWith("." + BOOT_CHAIN));
    }

    @Test
    @DisplayName("a failed boot never registers the api: nothing bootFailed or startDespiteErrors reaches does")
    void aFailedBootRegistersNothing() throws IOException {
        List<Call> calls = callsIn(pluginClassFiles());

        // Each named method is there, so a rename cannot leave the check reading nothing.
        Assertions.assertThat(calls).as("bootFailed exists and calls something")
                .anyMatch(call -> call.caller().equals(PLUGIN + ".bootFailed"));
        Assertions.assertThat(calls).as("startDespiteErrors exists and calls something")
                .anyMatch(call -> call.caller().equals(PLUGIN + ".startDespiteErrors"));
        Assertions.assertThat(reaches(calls, PLUGIN + ".bootFailed", REGISTER_API))
                .as("bootFailed, with the lambdas and methods it goes on to, registers no api: the managers are missing").isFalse();
        Assertions.assertThat(reaches(calls, PLUGIN + ".startDespiteErrors", REGISTER_API))
                .as("startDespiteErrors, with what it goes on to, registers no api").isFalse();
    }

    @Test
    @DisplayName("the step that registers the api is handed to thenRun, and the failure handler to exceptionally")
    void theApiStepIsASuccessStep() throws IOException {
        List<Call> calls = callsIn(pluginClassFiles());
        List<String> steps = new ArrayList<>();
        String lastLambda = "";
        for (String entry : bootChainOrder()) {
            if (entry.startsWith("lambda:")) {
                lastLambda = entry.substring("lambda:".length());
            } else if (!lastLambda.isEmpty()) {
                if (reaches(calls, PLUGIN + "." + lastLambda, REGISTER_API)) {
                    steps.add(entry.substring("call:".length()));
                }
                lastLambda = "";
            }
        }
        Assertions.assertThat(steps)
                .as("exactly one lambda of " + BOOT_CHAIN + " reaches registerApi, and its chain step is thenRun, the success path")
                .containsExactly("thenRun");
    }

    /**
     * Whether {@code from} reaches a call of {@code target} on the plugin class, by calls and lambdas
     * within the plugin class and the classes nested in it.
     */
    private static boolean reaches(List<Call> calls, String from, String target) {
        Set<String> seen = new HashSet<>();
        Deque<String> waiting = new ArrayDeque<>(List.of(from));
        while (!waiting.isEmpty()) {
            String caller = waiting.pop();
            if (!seen.add(caller)) {
                continue;
            }
            if (queueCallsFrom(calls, caller, target, waiting)) {
                return true;
            }
        }
        return false;
    }

    /** Queues what {@code caller} calls; true when one of its calls is the target. */
    private static boolean queueCallsFrom(List<Call> calls, String caller, String target, Deque<String> waiting) {
        for (Call call : calls) {
            if (!call.caller().equals(caller)) {
                continue;
            }
            if (call.owner().equals(PLUGIN) && call.callee().equals(target)) {
                return true;
            }
            waiting.add(call.owner() + "." + call.callee());
        }
        return false;
    }

    /**
     * The lambdas and calls of {@code runBootChain}, in the order the code makes them: a lambda is
     * {@code lambda:name} and a call is {@code call:name}. A lambda handed to a chain step is followed
     * by the call of that step, since the lambda is built just before the call that takes it.
     */
    private static List<String> bootChainOrder() throws IOException {
        List<String> order = new ArrayList<>();
        try (InputStream in = Files.newInputStream(pluginClassFiles().stream()
                .filter(file -> file.getFileName().toString().equals("HomelandSecurity.class")).findFirst().orElseThrow())) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!name.equals(BOOT_CHAIN)) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee, String calleeDescriptor, boolean isInterface) {
                            order.add("call:" + callee);
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String callee, String calleeDescriptor, Handle bootstrap, Object... arguments) {
                            Stream.of(arguments).filter(Handle.class::isInstance).map(Handle.class::cast)
                                    .filter(handle -> handle.getName().startsWith("lambda$"))
                                    .forEach(handle -> order.add("lambda:" + handle.getName()));
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return order;
    }

    /** One call, by the method that makes it, of {@code owner.callee}. A method reference counts as a call. */
    private record Call(String caller, String owner, String callee) {
    }

    /** Every call made by the given classes. */
    private static List<Call> callsIn(List<Path> classFiles) throws IOException {
        List<Call> calls = new ArrayList<>();
        for (Path classFile : classFiles) {
            calls.addAll(callsIn(classFile));
        }
        return calls;
    }

    /** Every call made by the classes of api, core and the plugin, each read from its folder or its jar. */
    private static List<Call> callsInEveryModule() throws IOException {
        List<Call> calls = new ArrayList<>();
        int classFiles = 0;
        for (Path output : Modules.mainClasses()) {
            if (Files.isDirectory(output)) {
                List<Path> files = classFilesUnder(output);
                classFiles += files.size();
                calls.addAll(callsIn(files));
                continue;
            }
            try (FileSystem jar = FileSystems.newFileSystem(output)) {
                List<Path> files = classFilesUnder(jar.getPath("/"));
                classFiles += files.size();
                calls.addAll(callsIn(files));
            }
        }
        Assertions.assertThat(classFiles).as("the classes of all three modules").isGreaterThan(100);
        return calls;
    }

    private static List<Path> classFilesUnder(Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> file.toString().endsWith(".class")).toList();
        }
    }

    private static List<Path> pluginClassFiles() throws IOException {
        Path classes = Modules.mainClasses().getLast();
        Assertions.assertThat(classes).as("the plugin module's classes are a folder").isDirectory();
        Path folder = classes.resolve(PLUGIN).getParent();
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> {
                String name = file.getFileName().toString();
                return name.equals("HomelandSecurity.class") || name.startsWith("HomelandSecurity$");
            }).toList();
        }
    }

    private static List<Call> callsIn(Path classFile) throws IOException {
        List<Call> calls = new ArrayList<>();
        try (InputStream in = Files.newInputStream(classFile)) {
            ClassReader reader = new ClassReader(in);
            String type = reader.getClassName();
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    String caller = type + "." + name;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee, String calleeDescriptor, boolean isInterface) {
                            calls.add(new Call(caller, owner, callee));
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String callee, String calleeDescriptor, Handle bootstrap, Object... arguments) {
                            Stream.of(arguments)
                                    .filter(Handle.class::isInstance)
                                    .map(Handle.class::cast)
                                    .forEach(handle -> calls.add(new Call(caller, handle.getOwner(), handle.getName())));
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return calls;
    }
}
