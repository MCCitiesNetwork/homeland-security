package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.LineMap;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.tools.Diagnostic;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.jetbrains.annotations.NotNull;

/**
 * Finds a loop written inside the body of another loop, by parsing the source with the JDK's own compiler, so comments, strings,
 * text blocks and braceless bodies are read as the language reads them. A loop in a lambda or a local class inside a loop is
 * inside it in the source, and counts.
 */
final class NestedLoopScanner {

    private NestedLoopScanner() {
    }

    /** The line of each loop that is inside another loop's body, in source order. */
    static @NotNull List<Integer> innerLoopLines(@NotNull String source) {
        return innerLoopLines(Map.of("Source.java", source)).getOrDefault("Source.java", List.of());
    }

    /**
     * The lines of the inner loops of each source, by its name, in one compiler task for all of them. A source with none is
     * left out. The sources are read at the compiler's own language level, the running JDK's, which is what the plugin is built
     * with and what a lambda's unnamed parameter needs.
     */
    static @NotNull Map<String, List<Integer>> innerLoopLines(@NotNull Map<String, String> sources) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        List<JavaFileObject> files = sources.entrySet().stream().map(entry -> asFile(entry.getKey(), entry.getValue())).toList();
        try {
            List<String> errors = new ArrayList<>();
            JavacTask task = (JavacTask) compiler.getTask(null, null, diagnostic -> {
                if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                    String name = diagnostic.getSource() == null ? "?" : diagnostic.getSource().getName();
                    errors.add(name + " line " + diagnostic.getLineNumber() + ": " + diagnostic.getMessage(Locale.ROOT));
                }
            }, List.of("-proc:none"), null, files);
            Map<String, List<Integer>> found = new TreeMap<>();
            SourcePositions positions = Trees.instance(task).getSourcePositions();
            for (CompilationUnitTree unit : task.parse()) {
                List<Integer> lines = new ArrayList<>();
                new Finder(unit, positions, lines).scan(unit, null);
                if (!lines.isEmpty()) {
                    found.put(unit.getSourceFile().getName(), lines);
                }
            }
            // The parser recovers from an error and hands back part of a tree. Loops in the lost part would go unread.
            if (!errors.isEmpty()) {
                throw new IllegalStateException("Could not parse the source: " + errors);
            }
            return found;
        } catch (IOException e) {
            throw new IllegalStateException("Could not parse the source", e);
        }
    }

    private static JavaFileObject asFile(String name, String source) {
        return new SimpleJavaFileObject(uriOf(name), JavaFileObject.Kind.SOURCE) {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
    }

    /**
     * The name as a URI path, with {@code /} between its parts whatever the platform's separator, and quoted where a character
     * may not stand in a URI. A Windows path's backslashes would otherwise be refused. The name itself is kept for the report.
     */
    private static URI uriOf(String name) {
        try {
            return new URI("string", null, "/" + name.replace('\\', '/'), null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Not a usable source name: " + name, e);
        }
    }

    private static final class Finder extends TreePathScanner<Void, Void> {
        private final CompilationUnitTree unit;
        private final SourcePositions positions;
        private final List<Integer> lines;
        private int depth;

        Finder(CompilationUnitTree unit, SourcePositions positions, List<Integer> lines) {
            this.unit = unit;
            this.positions = positions;
            this.lines = lines;
        }

        @Override
        public Void visitForLoop(ForLoopTree node, Void unused) {
            return loop(node, () -> super.visitForLoop(node, unused));
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree node, Void unused) {
            return loop(node, () -> super.visitEnhancedForLoop(node, unused));
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree node, Void unused) {
            return loop(node, () -> super.visitWhileLoop(node, unused));
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree node, Void unused) {
            return loop(node, () -> super.visitDoWhileLoop(node, unused));
        }

        private Void loop(Tree node, Runnable visitChildren) {
            if (depth > 0) {
                LineMap map = unit.getLineMap();
                lines.add((int) map.getLineNumber(positions.getStartPosition(unit, node)));
            }
            depth++;
            visitChildren.run();
            depth--;
            return null;
        }
    }
}
