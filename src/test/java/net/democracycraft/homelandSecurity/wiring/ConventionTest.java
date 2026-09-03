package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Conventions the compiler cannot enforce, each standing in for a real failure mode. */
class ConventionTest {

    private static final Pattern PERMISSION = Pattern.compile("\"(homelandsecurity\\.[a-z0-9._]+)\"");

    @Test
    @DisplayName("every permission checked in code is declared in paper-plugin.yml")
    void everyCheckedPermissionIsDeclared() throws IOException {
        Set<String> declared = declaredPermissions();
        Set<String> undeclared = new TreeSet<>(usedPermissions());
        undeclared.removeAll(declared);

        assertThat(undeclared)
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

        assertThat(unused)
                .as("these permissions are declared and nothing checks them, so granting one has "
                        + "no effect - either the check was removed or it was never written")
                .isEmpty();
    }

    @Test
    @DisplayName("no config comment contains a double quote")
    void noConfigCommentContainsADoubleQuote() throws IOException {
        // DemocracyLib's annotation processor writes each @ConfigValue comment straight into the
        // generated loader as a Java string literal, without re-escaping it. A double quote in the
        // comment therefore closes that literal and the generated file does not compile - with the
        // error reported against generated code, several steps from the comment that caused it.
        //
        // Single quotes read the same in a config file and cost nothing.
        Pattern comment = Pattern.compile(
                "@ConfigValue\\([^)]*?comment\\s*=\\s*\"((?:[^\"\\\\]|\\\\.)*)\"", Pattern.DOTALL);

        List<String> offenders = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(Path.of("src/main/java"))) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = comment.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (matcher.group(1).contains("\\\"")) {
                        offenders.add(file.getFileName() + ": " + matcher.group(1));
                    }
                }
            }
        }

        assertThat(offenders)
                .as("these @ConfigValue comments contain a double quote, which breaks the generated "
                        + "config loader - use single quotes instead")
                .isEmpty();
    }

    @Test
    @DisplayName("every Imp class implements an api interface")
    void everyImpImplementsAnApiInterface() {
        List<String> offenders = new ArrayList<>();
        // Read from the scanned metadata rather than loading. Several classes here extend types
        // from compileOnly dependencies that are deliberately absent at test time - packetevents,
        // Nexo - and loading one throws NoClassDefFoundError before the check even runs.
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableClassInfo()
                .scan()) {
            for (ClassInfo type : scan.getAllClasses()) {
                if (!type.getSimpleName().endsWith("Imp") || type.isInterface()) {
                    continue;
                }
                boolean implementsApi = type.getInterfaces().stream()
                        .anyMatch(face -> face.getName().contains(".api."));
                for (ClassInfo parent : type.getSuperclasses()) {
                    implementsApi = implementsApi || parent.getInterfaces().stream()
                            .anyMatch(face -> face.getName().contains(".api."));
                }
                if (!implementsApi) {
                    offenders.add(type.getName());
                }
            }
        }

        assertThat(offenders)
                .as("the Imp suffix means 'implementation of an api interface' throughout this "
                        + "codebase. A class named Imp that implements nothing from api is either "
                        + "misnamed or has lost the contract it was written against.")
                .isEmpty();
    }

    @Test
    @DisplayName("every listener is registered somewhere")
    void everyListenerIsRegistered() throws IOException {
        String pluginSource = Files.readString(Path.of(
                "src/main/java/net/democracycraft/homelandSecurity/HomelandSecurity.java"));

        List<String> unregistered = new ArrayList<>();
        Path listeners = Path.of(
                "src/main/java/net/democracycraft/homelandSecurity/internal/gameplay/engine/listener");
        try (Stream<Path> walk = Files.walk(listeners)) {
            for (Path file : walk.filter(path -> path.toString().endsWith("Listener.java")).toList()) {
                String name = file.getFileName().toString().replace(".java", "");
                if (Files.readString(file).contains("abstract class")) {
                    continue;
                }
                if (!pluginSource.contains(name)) {
                    unregistered.add(name);
                }
            }
        }

        assertThat(unregistered)
                .as("these listeners exist and the plugin never registers them, so the events they "
                        + "handle are not handled at all")
                .isEmpty();
    }

    private static Set<String> usedPermissions() throws IOException {
        Set<String> used = new TreeSet<>();
        try (Stream<Path> walk = Files.walk(Path.of("src/main/java"))) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = PERMISSION.matcher(Files.readString(file));
                while (matcher.find()) {
                    used.add(matcher.group(1));
                }
            }
        }
        return used;
    }

    private static Set<String> declaredPermissions() throws IOException {
        Set<String> declared = new TreeSet<>();
        for (String line : Files.readAllLines(Path.of("src/main/resources/paper-plugin.yml"))) {
            String trimmed = line.trim();
            if (trimmed.startsWith("homelandsecurity.") && trimmed.endsWith(":")) {
                declared.add(trimmed.substring(0, trimmed.length() - 1));
            }
        }
        return declared;
    }
}
