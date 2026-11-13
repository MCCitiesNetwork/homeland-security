package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Keeps an optional plugin's classes out of a method that runs on every server.
 * <p>
 * {@code registerPlaceholders()} is a separate method purely so that PlaceholderAPI's classes are
 * never named inside {@code initIntegrations()}. Naming a type is enough to make the JVM resolve it,
 * and {@code initIntegrations} runs on every server - including the ones without PlaceholderAPI,
 * which is exactly who the guard is for.
 * <p>
 * Inlining that call would break every such server, and no compiler would say a word: it compiles,
 * it passes review as a simplification, and it fails only on a server nobody testing it has. Hence a
 * test that reads the bytecode.
 */
class SoftDependencyLoadingTest {

    private static final String GUARDED_METHOD = "initIntegrations";

    /**
     * Named as a string, not as {@code HomelandSecurity.class}. Naming the class makes javac read it
     * to compile this test, and its signatures mention packetevents - a compileOnly dependency that
     * is deliberately absent here. Which is the same class of problem this test is about.
     */
    private static final String PLUGIN_CLASS = "net/democracycraft/homelandSecurity/HomelandSecurity.class";

    /** Package prefixes belonging to plugins that may legitimately be absent at runtime. */
    private static final List<String> OPTIONAL_PACKAGES = List.of(
            "me/clip/",          // PlaceholderAPI
            "net/milkbowl/",     // Vault
            "net/essentialsx/",  // EssentialsX
            "com/nexomc/",       // Nexo
            "org/geysermc/",     // Floodgate
            "com/minecraftcitiesnetwork/namebook/", // Namebook
            "me/deecaad/");      // WeaponMechanics and MechanicsCore

    @Test
    @DisplayName("initIntegrations names no optional plugin's classes")
    void initIntegrationsNamesNoOptionalClasses() throws Exception {
        List<String> offenders = referencesIn(GUARDED_METHOD);

        assertThat(offenders)
                .as("""
                        %s refers to these types directly, and they belong to plugins that may not \
                        be installed.

                        This method runs on every server, so naming one is enough to make the JVM \
                        resolve a class that is not there. Keep the reference behind a small method \
                        of its own - registerPlaceholders() is the pattern - so it is resolved only \
                        when the branch that guards it actually runs.""", GUARDED_METHOD)
                .isEmpty();
    }

    private static List<String> referencesIn(String methodName) throws Exception {
        List<String> offenders = new ArrayList<>();

        try (InputStream in = SoftDependencyLoadingTest.class.getClassLoader().getResourceAsStream(PLUGIN_CLASS)) {
            if (in == null) {
                throw new IllegalStateException("no bytecode at " + PLUGIN_CLASS);
            }
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    if (!name.equals(methodName)) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            record(type);
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee,
                                                    String calleeDescriptor, boolean isInterface) {
                            record(owner);
                            for (Type argument : Type.getArgumentTypes(calleeDescriptor)) {
                                record(argument.getInternalName());
                            }
                            record(Type.getReturnType(calleeDescriptor).getInternalName());
                        }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String field, String fieldDescriptor) {
                            record(owner);
                            record(Type.getType(fieldDescriptor).getInternalName());
                        }

                        private void record(String internalName) {
                            OPTIONAL_PACKAGES.stream()
                                    .filter(internalName::startsWith)
                                    .findFirst()
                                    .ifPresent(_ -> offenders.add(internalName));
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return offenders;
    }
}
