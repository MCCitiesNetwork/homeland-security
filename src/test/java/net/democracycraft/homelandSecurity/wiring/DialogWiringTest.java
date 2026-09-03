package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;

import net.democracycraft.democracyLib.internal.dialog.factory.DialogDefinition;
import net.democracycraft.democracyLib.internal.dialog.factory.DialogFactoryImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Checks every dialog controller without opening one.
 * <p>
 * {@code DialogFactory} reflects lazily, when a screen is opened. Nothing runs at startup, so a
 * malformed menu is discovered by the first player to click through to it, in production. This runs
 * the same validation at build time.
 * <p>
 * {@code DialogFactoryImp.parse} is the seam: its own documentation says it "must not touch Paper
 * registries and is safe to call in unit tests". It raises wrong return types, non-void handlers,
 * duplicate ids and duplicate handlers. The two things it does <em>not</em> check are the two this
 * class adds, because both are silent - not even a warning.
 */
class DialogWiringTest {

    /**
     * Ids allowed to carry no action at all.
     * <p>
     * A builder with no action produces a button with a null action, and the dialog is built with
     * {@code afterAction(CLOSE)}, so clicking it closes the screen. That is the ordinary cancel
     * button, and it is correct. Keep this list short: everything on it is a button whose label
     * promises nothing but dismissal.
     * <p>
     * Six buttons across the 36 controllers rely on this, all of them named exactly "cancel" or
     * "close". Every other button in the tree either has a handler or wires {@code .action(...)}
     * itself, so adding an id here should be rare and should be argued for.
     */
    private static final Set<String> CLOSE_ONLY = Set.of("cancel", "close");

    @TestFactory
    @DisplayName("every dialog controller is structurally valid")
    List<DynamicTest> everyControllerParses() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> controller : controllers()) {
            tests.add(DynamicTest.dynamicTest(controller.getSimpleName(), () -> parse(controller)));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every button handler has a button")
    List<DynamicTest> everyHandlerHasAButton() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> controller : controllers()) {
            tests.add(DynamicTest.dynamicTest(controller.getSimpleName(), () -> {
                DialogDefinition definition = parse(controller);
                Set<String> buttonIds = new TreeSet<>();
                definition.buttons().forEach(button -> buttonIds.add(button.id()));

                Set<String> orphans = new TreeSet<>();
                definition.handlers().stream()
                        .map(DialogDefinition.ButtonHandlerMethod::buttonId)
                        .filter(id -> !buttonIds.contains(id))
                        .forEach(orphans::add);

                assertThat(orphans)
                        .as("""
                                %s declares @DialogButtonHandler for these ids and has no \
                                @DialogButton with them.

                                The factory keys handlers by button id and only ever looks one up \
                                while building a button, so a handler nobody looks up is discarded \
                                without a word. The method reads as live code and never runs.""",
                                controller.getSimpleName())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("no button is dead")
    List<DynamicTest> noButtonIsDead() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> controller : controllers()) {
            tests.add(DynamicTest.dynamicTest(controller.getSimpleName(), () -> {
                DialogDefinition definition = parse(controller);
                Set<String> handled = new TreeSet<>();
                definition.handlers().forEach(handler -> handled.add(handler.buttonId()));

                Set<String> dead = new TreeSet<>();
                for (DialogDefinition.ButtonMethod button : definition.buttons()) {
                    if (handled.contains(button.id())
                            || CLOSE_ONLY.contains(button.id())
                            || wiresItsOwnAction(controller, button.method())) {
                        continue;
                    }
                    dead.add(button.id() + " (" + button.method().getName() + ")");
                }

                assertThat(dead)
                        .as("""
                                %s renders these buttons with no handler and no inline .action(...).

                                They are live and clickable and do nothing. A dialog covers the chat \
                                box, so there is nowhere for an explanation to appear either - which \
                                is the failure CLAUDE.md's dialog rule exists to prevent. Give the \
                                button a @DialogButtonHandler, wire .action(...) on the builder, or \
                                return null from the provider so it is not rendered at all.""",
                                controller.getSimpleName())
                        .isEmpty();
            }));
        }
        return tests;
    }

    // ------------------------------------------------------------------ machinery

    private static List<Class<?>> controllers() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableAnnotationInfo()
                .scan()) {
            // Found from bytecode and loaded only once matched. A blind walk would run the static
            // initialisers of all 600-odd classes, several of which call HomelandSecurity.getInstance().
            List<Class<?>> found = new ArrayList<>(
                    scan.getClassesWithAnnotation("net.democracycraft.democracyLib.api.dialog.Dialog")
                            .loadClasses());
            found.sort(Comparator.comparing(Class::getSimpleName));
            if (found.isEmpty()) {
                throw new IllegalStateException("no @Dialog controllers found - the scan is not working");
            }
            return found;
        }
    }

    /**
     * Allocates without running a constructor. Every menu's constructor wants the plugin, and
     * {@code parse} never calls a provider method - it only reads the {@code @DialogConfigProvider}
     * field, and tolerates that being null.
     */
    private static DialogDefinition parse(Class<?> controller) throws Exception {
        Constructor<Object> objectConstructor = Object.class.getDeclaredConstructor();
        Constructor<?> allocator = sun.reflect.ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(controller, objectConstructor);
        allocator.setAccessible(true);
        return DialogFactoryImp.parse(allocator.newInstance());
    }

    /**
     * Whether the button's own method calls {@code .action(...)} on the builder.
     * <p>
     * Deliberately shallow: it reads the declaring method and nothing it calls. Factoring button
     * construction into a shared helper would therefore read as a dead button. Nothing in the tree
     * does that today; when something does, give it a handler or add it to the allowlist rather than
     * building call-graph analysis for this.
     */
    private static boolean wiresItsOwnAction(Class<?> controller, Method method) throws Exception {
        String resource = controller.getName().replace('.', '/') + ".class";
        AtomicBoolean found = new AtomicBoolean();

        try (InputStream in = controller.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("no bytecode for " + controller.getName());
            }
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    if (!name.equals(method.getName())) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee,
                                                    String calleeDescriptor, boolean isInterface) {
                            if (callee.equals("action")) {
                                found.set(true);
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return found.get();
    }
}
