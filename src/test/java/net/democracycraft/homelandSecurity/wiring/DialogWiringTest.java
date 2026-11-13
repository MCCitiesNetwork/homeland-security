package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialog;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Checks every menu without opening one.
 * <p>
 * A {@link MenuDialog} builds its own Paper dialog, and each button carries its handler inline, so a
 * handler can no longer point at a button that does not exist. What is still silent is a live button
 * built with no action: clicking it only closes the screen, and a dialog covers the chat box, so the
 * player is told nothing.
 * <p>
 * So a menu makes a button only through {@code MenuDialogs}: {@code button} for one that does
 * something and {@code exit}, {@code backExit} or {@code cancelExit} for the exit slot. This reads each
 * menu's bytecode - its superclasses, lambdas and nested classes included - and fails on any call to
 * {@code ActionButton.Builder.build()} or {@code DialogAction.customClick}, since either one is a
 * button made some other way. Building a dialog needs a running server, so the bytecode is what there
 * is to read.
 * <p>
 * The same reading keeps every screen on the shared layout. No menu sets a button's width, since
 * every button is the style's width. No menu builds its own {@code DialogType.multiAction}, since
 * {@code MenuDialogs.screen} builds the one column and the exit slot. And every menu is a
 * {@link NavigableMenu}, since Back is the trail's to answer.
 */
class DialogWiringTest {

    private static final String ACTION_BUTTON_BUILDER = "io/papermc/paper/registry/data/dialog/ActionButton$Builder";
    private static final String DIALOG_ACTION = "io/papermc/paper/registry/data/dialog/action/DialogAction";
    private static final String DIALOG_TYPE = "io/papermc/paper/registry/data/dialog/type/DialogType";

    @TestFactory
    @DisplayName("every button a menu makes goes through MenuDialogs")
    List<DynamicTest> everyButtonGoesThroughMenuDialogs() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> {
                Set<String> offending = new TreeSet<>();
                for (Class<?> type = menu; type != null && type != Object.class; type = type.getSuperclass()) {
                    offending.addAll(callsIn(type, DialogWiringTest::rawButtonCall));
                }

                assertThat(offending)
                        .as("""
                                %s makes a button without MenuDialogs, in these methods.

                                ActionButton.Builder.build() with no action gives a live button that \
                                does nothing but close the screen, and a dialog covers the chat box, \
                                so there is nowhere for an explanation to appear either - the failure \
                                CLAUDE.md's dialog rule exists to prevent. A raw DialogAction.customClick \
                                skips the exception logging and the click lifetime MenuDialogs gives \
                                every button. Use MenuDialogs.button for a button that does something, \
                                MenuDialogs.exit, backExit or cancelExit for the exit slot, or pass \
                                null so it is not rendered.""",
                                menu.getSimpleName())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("no menu sets a button's width")
    List<DynamicTest> noMenuSetsAButtonWidth() {
        return everyMenuAvoids(DialogWiringTest::widthCall, """
                %s sets a button's width itself, in these methods.

                Every button is the button-width in dialog-style.yml, so the buttons of one screen \
                line up. Make the button with MenuDialogs.button or MenuDialogs.exit, which set the \
                width, and remove the menu's own width setting.""");
    }

    @TestFactory
    @DisplayName("no menu builds its own multi-action dialog")
    List<DynamicTest> noMenuBuildsItsOwnMultiAction() {
        return everyMenuAvoids(DialogWiringTest::multiActionCall, """
                %s builds a DialogType.multiAction itself, in these methods.

                Every screen has its buttons in one column and its Back, Cancel or Close in the exit \
                slot. Build the dialog with MenuDialogs.screen, which lays it out that way.""");
    }

    @TestFactory
    @DisplayName("every menu is a NavigableMenu")
    List<DynamicTest> everyMenuIsNavigable() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> assertThat(NavigableMenu.class)
                    .as("""
                            %s is a MenuDialog but not a NavigableMenu.

                            A screen that is not on the trail cannot be gone back to, and its own \
                            Back has to guess where the player came from. Implement NavigableMenu, \
                            open it with MenuNavigator.open or openRoot, and use MenuDialogs.backExit \
                            or cancelExit for its exit.""", menu.getSimpleName())
                    .isAssignableFrom(menu)));
        }
        return tests;
    }

    /** One test per menu, failing on any call {@code check} names, with {@code message} as its reason. */
    private static List<DynamicTest> everyMenuAvoids(
            BiFunction<String, String, String> check, String message) {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> {
                Set<String> offending = new TreeSet<>();
                for (Class<?> type = menu; type != null && type != Object.class; type = type.getSuperclass()) {
                    offending.addAll(callsIn(type, check));
                }
                assertThat(offending).as(message, menu.getSimpleName()).isEmpty();
            }));
        }
        return tests;
    }

    // ------------------------------------------------------------------ the calls each check refuses

    private static String rawButtonCall(String owner, String callee) {
        if (owner.equals(ACTION_BUTTON_BUILDER) && callee.equals("build")) {
            return "ActionButton.Builder.build()";
        }
        if (owner.equals(DIALOG_ACTION) && callee.equals("customClick")) {
            return "DialogAction.customClick";
        }
        return null;
    }

    private static String widthCall(String owner, String callee) {
        return owner.equals(ACTION_BUTTON_BUILDER) && callee.equals("width") ? "ActionButton.Builder.width" : null;
    }

    private static String multiActionCall(String owner, String callee) {
        return owner.equals(DIALOG_TYPE) && callee.equals("multiAction") ? "DialogType.multiAction" : null;
    }

    // ------------------------------------------------------------------ machinery

    /** Every concrete menu that builds its own dialog. */
    private static List<Class<?>> builtMenus() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableClassInfo()
                .scan()) {
            // Loaded only once matched: loading every class in the plugin would initialise ones
            // that need a running server.
            List<Class<?>> found = new ArrayList<>(
                    scan.getClassesImplementing(MenuDialog.class.getName())
                            .filter(info -> !info.isAbstract() && !info.isInterface())
                            .loadClasses());
            if (found.isEmpty()) {
                throw new IllegalStateException("no menus found - the scan is not working");
            }
            found.sort(Comparator.comparing(Class::getSimpleName));
            return found;
        }
    }

    /**
     * The methods of {@code type} and of the classes nested in it that make a call {@code check}
     * names. {@code check} takes the call's owner and method name, and gives what to report or null.
     * A lambda is a method of the class it is written in, so it is read with the rest; an anonymous
     * or inner class is a class file of its own, and is followed.
     */
    private static Set<String> callsIn(Class<?> type, BiFunction<String, String, String> check) throws Exception {
        String outer = type.getName().replace('.', '/');
        Set<String> offending = new TreeSet<>();
        Set<String> seen = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>(List.of(outer));

        while (!pending.isEmpty()) {
            String className = pending.pop();
            if (!seen.add(className)) {
                continue;
            }
            try (InputStream in = type.getClassLoader().getResourceAsStream(className + ".class")) {
                if (in == null) {
                    throw new IllegalStateException("no bytecode for " + className);
                }
                String simpleName = className.substring(className.lastIndexOf('/') + 1);
                new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitInnerClass(String name, String outerName, String innerName, int access) {
                        if (name.startsWith(outer + "$")) {
                            pending.push(name);
                        }
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                     String signature, String[] exceptions) {
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitMethodInsn(int opcode, String owner, String callee,
                                                        String calleeDescriptor, boolean isInterface) {
                                String found = check.apply(owner, callee);
                                if (found != null) {
                                    offending.add(simpleName + "#" + name + " calls " + found);
                                }
                            }
                        };
                    }
                }, ClassReader.SKIP_FRAMES);
            }
        }
        return offending;
    }
}
