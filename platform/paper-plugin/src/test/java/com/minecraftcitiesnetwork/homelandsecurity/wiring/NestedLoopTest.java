package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** No loop inside a loop, in any module's main or test sources. */
class NestedLoopTest {

    /** Source roots a scan certainly finds, and files it certainly holds: a scan that read nothing must not pass. */
    private static final int MIN_ROOTS = 4;
    private static final int MIN_FILES = 850;

    /** Sources parsed in one compiler task: each task's trees are let go before the next, so the heap holds one batch. */
    private static final int BATCH = 300;

    /** A source root is at most this many folders below the repository: platform, paper-plugin, src, main, java. */
    private static final int MAX_ROOT_DEPTH = 5;

    @Test
    @DisplayName("no loop is written inside another loop")
    void noNestedLoops() throws IOException {
        Path root = Modules.root();
        List<Path> roots = sourceRoots(root);
        Assertions.assertThat(roots.size()).as("source roots found: " + roots).isGreaterThanOrEqualTo(MIN_ROOTS);
        List<Path> files = javaFilesUnder(roots);
        Assertions.assertThat(files.size()).as("source files scanned").isGreaterThan(MIN_FILES);

        List<String> found = IntStream.range(0, (files.size() + BATCH - 1) / BATCH)
                .mapToObj(batch -> files.subList(batch * BATCH, Math.min(files.size(), (batch + 1) * BATCH)))
                .flatMap(batch -> innerLoopsOf(root, batch))
                .toList();
        Assertions.assertThat(found)
                .as("""
                        These loops are inside another loop. Give the inner one a method with a name, or a stream.""")
                .isEmpty();
    }

    /** Each inner loop of these files, as {@code file:line}, from one compiler task. */
    private static Stream<String> innerLoopsOf(Path root, List<Path> batch) {
        Map<String, String> sources = new TreeMap<>();
        batch.forEach(file -> sources.put(root.relativize(file).toString(), read(file)));
        return NestedLoopScanner.innerLoopLines(sources).entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(line -> entry.getKey() + ":" + line));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Every module's main and test Java folder: one or two folders below the repository root, then src, then main or test,
     * then java. A folder {@link #isScanned} leaves out is not walked into at all, so the build output, the server folder and
     * the repository's own history cost nothing and a server running in {@code run} cannot fail the walk.
     */
    private static List<Path> sourceRoots(Path root) throws IOException {
        List<Path> roots = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes attributes) {
                Path relative = root.relativize(folder);
                if (relative.getNameCount() > MAX_ROOT_DEPTH || !isScanned(relative)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (isSourceRoot(relative)) {
                    roots.add(folder);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return roots.stream().sorted().toList();
    }

    /** Whether a folder, relative to the repository, is a {@code java} folder two below a {@code src}. */
    private static boolean isSourceRoot(Path relative) {
        int count = relative.getNameCount();
        return count >= 3 && relative.getName(count - 1).toString().equals("java") && relative.getName(count - 3).toString().equals("src");
    }

    /**
     * Whether a folder, relative to the repository, may hold a module's own sources: not inside a build output folder, and not
     * the server folder {@code run} or the repository's {@code .git}. Whole path segments are compared, so a module named
     * {@code build-logic} or {@code runner} is still read.
     */
    static boolean isScanned(Path relative) {
        boolean inBuild = StreamSupport.stream(relative.spliterator(), false).anyMatch(segment -> segment.toString().equals("build"));
        return !inBuild && !relative.startsWith("run") && !relative.startsWith(".git");
    }

    @Test
    @DisplayName("a source root is left out only for a whole segment named build, or run or .git at the top")
    void sourceRootsMatchWholeSegments() {
        Assertions.assertThat(isScanned(Path.of("build-logic", "src", "main", "java"))).isTrue();
        Assertions.assertThat(isScanned(Path.of("runner", "src", "main", "java"))).isTrue();
        Assertions.assertThat(isScanned(Path.of("platform", "paper-plugin", "src", "test", "java"))).isTrue();
        Assertions.assertThat(isScanned(Path.of("platform", "paper-plugin", "build", "generated", "src", "main", "java"))).isFalse();
        Assertions.assertThat(isScanned(Path.of("run", "plugins", "src", "main", "java"))).isFalse();
        Assertions.assertThat(isScanned(Path.of(".git", "modules"))).isFalse();
    }

    private static List<Path> javaFilesUnder(List<Path> folders) throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path folder : folders) {
            try (Stream<Path> walk = Files.walk(folder)) {
                files.addAll(walk.filter(path -> path.toString().endsWith(".java")).sorted().toList());
            }
        }
        return files;
    }
}
