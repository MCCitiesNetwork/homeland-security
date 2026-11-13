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
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
        assertThat(found)
                .as("DemocracyLib is on the classpath again; see CLAUDE.md for what replaced each part of it")
                .isEmpty();

        assertThat(Files.readString(Path.of("build.gradle.kts")).toLowerCase())
                .as("build.gradle.kts names DemocracyLib, which this plugin no longer depends on")
                .doesNotContain("democracylib");
    }

    @Test
    @DisplayName("the Bukkit scheduler is only used to get back to the main thread")
    void noAsyncSchedulerTasks() throws IOException {
        // Each async Bukkit task holds a scheduler thread for as long as it runs or waits. DemocracyLib
        // sent every query that way, and one boot made over 10,000 of them. Work off the main thread
        // goes on an executor of its own - HomelandDatabase's for the database - and comes back with
        // runTask.
        assertThat(sourcesMatching(Pattern.compile("\\b(run\\w*Asynchronously|getAsyncScheduler)\\s*\\(")))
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
        assertThat(sourcesMatching(Pattern.compile("\\b(delayedExecutor|orTimeout|completeOnTimeout)\\s*\\(")))
                .as("these wait on CompletableFuture's JVM-wide timer, which outlives the plugin; wait with "
                        + "HomelandDatabase.after before database work, Delays.within for a time limit, or "
                        + "runTaskLater before main-thread work")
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
        for (String source : mainSources().values()) {
            Matcher matcher = PERMISSION.matcher(source);
            while (matcher.find()) {
                used.add(matcher.group(1));
            }
        }
        return used;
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

    /** Every {@code .java} file under {@code src/main/java}, with its text. */
    private static Map<Path, String> mainSources() throws IOException {
        Map<Path, String> sources = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(Path.of("src/main/java"))) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                sources.put(file, Files.readString(file));
            }
        }
        return sources;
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
