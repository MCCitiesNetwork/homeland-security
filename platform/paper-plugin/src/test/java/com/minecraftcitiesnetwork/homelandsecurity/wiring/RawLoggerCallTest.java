package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import org.assertj.core.api.Assertions;

import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.TreeSet;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Nothing logs but {@code StyledLog}, so the {@code logging.level} gate covers every line. */
class RawLoggerCallTest {

    private static final String LOGGER = "java/util/logging/Logger";
    private static final String STYLED_LOG = "com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog";
    private static final Set<String> LOGGING_METHODS =
            Set.of("info", "warning", "severe", "config", "fine", "finer", "finest", "log", "logp", "logrb");

    @Test
    @DisplayName("no class but StyledLog calls a logging method of the JDK Logger")
    void noRawLoggerCall() throws IOException {
        Set<String> offending = new TreeSet<>();
        Set<String> mainClasses = new TreeSet<>();
        try (ScanResult scan = MainClasses.scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                mainClasses.add(type.getName());
                if (!type.getName().startsWith(STYLED_LOG)) {
                    offending.addAll(rawCallsIn(type));
                }
            }
        }

        // Read nothing, and the rule would pass on any tree.
        Assertions.assertThat(mainClasses).as("the main classes the scan read").contains(STYLED_LOG);

        Assertions.assertThat(offending)
                .as("""
                        These methods call Logger directly.

                        A raw call skips the logging.level gate, so logging.level: none leaves it \
                        talking. Log through StyledLog with the server's logger.""")
                .isEmpty();
    }

    private static Set<String> rawCallsIn(ClassInfo type) throws IOException {
        Set<String> found = new TreeSet<>();
        try (InputStream in = type.getResource().open()) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callee,
                                                    String calleeDescriptor, boolean isInterface) {
                            if (LOGGER.equals(owner) && LOGGING_METHODS.contains(callee)) {
                                found.add(type.getName() + "#" + name + " calls Logger." + callee);
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        }
        return found;
    }
}
