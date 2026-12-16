package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import org.assertj.core.api.Assertions;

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

import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialog;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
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
 * {@link NavigableMenu}, since Back is the trail's to answer. And no menu reads a box or a choice off
 * the dialog response with {@code getText}: a box is read with {@code MenuDialogs.typed} and a choice
 * with {@code MenuDialogs.chosen}, so what a modified client sends is held to what was offered.
 * <p>
 * Nothing but {@code MenuDialogs} makes a dialog at all, in any class of the plugin. What a screen leaves
 * out, {@code MenuDialogs.noLine()} and {@code noInput()}, is a stand-in that only {@code MenuDialogs}
 * drops; a dialog made anywhere else would show it.
 */
class DialogWiringTest {

    private static final String ACTION_BUTTON_BUILDER = "io/papermc/paper/registry/data/dialog/ActionButton$Builder";
    private static final String DIALOG_ACTION = "io/papermc/paper/registry/data/dialog/action/DialogAction";
    private static final String DIALOG_TYPE = "io/papermc/paper/registry/data/dialog/type/DialogType";
    private static final String DIALOG = "io/papermc/paper/dialog/Dialog";
    private static final String DIALOG_BASE = "io/papermc/paper/registry/data/dialog/DialogBase";
    private static final String DIALOG_BASE_BUILDER = "io/papermc/paper/registry/data/dialog/DialogBase$Builder";
    private static final String DIALOG_RESPONSE = "io/papermc/paper/dialog/DialogResponseView";
    private static final String MENU_DIALOGS = MenuDialogs.class.getName().replace('.', '/');

    @TestFactory
    @DisplayName("every button a menu makes goes through MenuDialogs")
    List<DynamicTest> everyButtonGoesThroughMenuDialogs() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> {
                Set<String> offending = callsAlongHierarchy(menu, DialogWiringTest::rawButtonCall);

                Assertions.assertThat(offending)
                        .as("""
                                %s makes a button without MenuDialogs, in these methods.

                                ActionButton.Builder.build() with no action gives a live button that \
                                does nothing but close the screen, and a dialog covers the chat box, \
                                so there is nowhere for an explanation to appear either - the failure \
                                CLAUDE.md's dialog rule exists to prevent. A raw DialogAction.customClick \
                                skips the exception logging and the click lifetime MenuDialogs gives \
                                every button. Use MenuDialogs.button for a button that does something, \
                                MenuDialogs.exit, backExit or cancelExit for the exit slot, or pass \
                                MenuButton.none() so it is not rendered.""",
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

    @Test
    @DisplayName("nothing but MenuDialogs reads a box or a choice off the response itself")
    void nothingButMenuDialogsReadsTheResponseRaw() throws Exception {
        Set<String> offending = new TreeSet<>();
        for (String className : pluginClassNames()) {
            if (className.equals(MENU_DIALOGS) || className.startsWith(MENU_DIALOGS + "$")) {
                continue;
            }
            offending.addAll(callsInOne(className, DialogWiringTest::rawResponseRead));
        }

        Assertions.assertThat(offending)
                .as("""
                        These read what a player typed or chose straight off the dialog response.

                        A client can send any text, of any length, in any box. Read a text box with \
                        MenuDialogs.typed, which holds it to the box's length, and a choice with \
                        MenuDialogs.chosen, which holds it to the options that were offered.""")
                .isEmpty();
    }

    @TestFactory
    @DisplayName("every menu is a NavigableMenu")
    List<DynamicTest> everyMenuIsNavigable() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> Assertions.assertThat(NavigableMenu.class)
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

    @Test
    @DisplayName("nothing but MenuDialogs makes a dialog")
    void nothingButMenuDialogsMakesADialog() throws Exception {
        Set<String> offending = new TreeSet<>();
        for (String className : pluginClassNames()) {
            if (className.equals(MENU_DIALOGS) || className.startsWith(MENU_DIALOGS + "$")) {
                continue;
            }
            offending.addAll(callsInOne(className, DialogWiringTest::dialogCall));
        }

        Assertions.assertThat(offending)
                .as("""
                        These make a dialog, or its body and inputs, outside MenuDialogs.

                        A screen leaves out a line or an input with MenuDialogs.noLine() or noInput(), \
                        stand-ins that MenuDialogs drops before Paper sees them. A dialog made anywhere \
                        else would show them. Build the screen with MenuDialogs.screen.""")
                .isEmpty();
    }

    /** One test per menu, failing on any call {@code check} names, with {@code message} as its reason. */
    private static List<DynamicTest> everyMenuAvoids(
            BiFunction<String, String, String> check, String message) {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<?> menu : builtMenus()) {
            tests.add(DynamicTest.dynamicTest(menu.getSimpleName(), () -> {
                Set<String> offending = callsAlongHierarchy(menu, check);
                Assertions.assertThat(offending).as(message, menu.getSimpleName()).isEmpty();
            }));
        }
        return tests;
    }

    /** The calls {@code check} names in {@code menu} and each of its superclasses below Object. */
    private static Set<String> callsAlongHierarchy(Class<?> menu, BiFunction<String, String, String> check)
            throws Exception {
        Set<String> offending = new TreeSet<>();
        for (Class<?> type = menu; type != null && type != Object.class; type = type.getSuperclass()) {
            offending.addAll(callsIn(type, check));
        }
        return offending;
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

    private static String rawResponseRead(String owner, String callee) {
        return owner.equals(DIALOG_RESPONSE) && callee.equals("getText") ? "DialogResponseView.getText" : null;
    }

    private static String widthCall(String owner, String callee) {
        return owner.equals(ACTION_BUTTON_BUILDER) && callee.equals("width") ? "ActionButton.Builder.width" : null;
    }

    private static String multiActionCall(String owner, String callee) {
        return owner.equals(DIALOG_TYPE) && callee.equals("multiAction") ? "DialogType.multiAction" : null;
    }

    private static String dialogCall(String owner, String callee) {
        if (owner.equals(DIALOG) && callee.equals("create")) {
            return "Dialog.create";
        }
        if (owner.equals(DIALOG_BASE) && (callee.equals("builder") || callee.equals("create"))) {
            return "DialogBase." + callee;
        }
        if (owner.equals(DIALOG_BASE_BUILDER) && (callee.equals("body") || callee.equals("inputs"))) {
            return "DialogBase.Builder." + callee;
        }
        return null;
    }

    // ------------------------------------------------------------------ machinery

    /** The internal name of every class of the plugin, read without loading any of them. */
    private static List<String> pluginClassNames() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("com.minecraftcitiesnetwork.homelandsecurity")
                .enableClassInfo()
                .scan()) {
            List<String> names = scan.getAllClasses().getNames().stream()
                    .map(name -> name.replace('.', '/'))
                    .sorted()
                    .toList();
            if (names.isEmpty()) {
                throw new IllegalStateException("no classes found - the scan is not working");
            }
            return names;
        }
    }

    /** The methods of the one class {@code className} that make a call {@code check} names. */
    private static Set<String> callsInOne(String className, BiFunction<String, String, String> check) throws Exception {
        Set<String> offending = new TreeSet<>();
        try (InputStream in = DialogWiringTest.class.getClassLoader().getResourceAsStream(className + ".class")) {
            if (in == null) {
                throw new IllegalStateException("no bytecode for " + className);
            }
            String simpleName = className.substring(className.lastIndexOf('/') + 1);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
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
        return offending;
    }

    /** The concrete menus there are, as of this writing: a floor, so a new screen needs no edit here. */
    private static final int MENUS_AT_LEAST = 73;

    /** Every concrete menu that builds its own dialog. */
    private static List<Class<?>> builtMenus() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("com.minecraftcitiesnetwork.homelandsecurity")
                .enableClassInfo()
                .scan()) {
            // Loaded only once matched: loading every class in the plugin would initialise ones
            // that need a running server.
            List<Class<?>> found = new ArrayList<>(
                    scan.getClassesImplementing(MenuDialog.class.getName())
                            .filter(info -> !info.isAbstract() && !info.isInterface())
                            .loadClasses());
            Assertions.assertThat(found)
                    .as("concrete menus found; fewer than there are means the scan has stopped seeing some")
                    .hasSizeGreaterThanOrEqualTo(MENUS_AT_LEAST);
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
