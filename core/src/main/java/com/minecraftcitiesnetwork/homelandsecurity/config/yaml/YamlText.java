package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a YAML file as text, for what a parser cannot say: whether a key is written in the file
 * at all, and the comment above it.
 * <p>
 * A key written with nothing after it parses as absent, yet the operator put it there. Blank is how
 * a sound or a message is switched off, so the plugin has to tell the two apart before it treats a
 * key as missing. The comment above a shipped key is its documentation, shown by the config
 * inspector.
 * <p>
 * Understands the block-style YAML this plugin ships: keys at a consistent indent, scalar values,
 * and lists written either flow-style or as {@code -} items.
 */
public final class YamlText {

    /** A bare or quoted mapping key at the start of a line, followed by a colon and a space or the end. */
    private static final @NotNull Pattern KEY = Pattern.compile(
            "^(?:'((?:[^']|'')*)'|\"((?:[^\"\\\\]|\\\\.)*)\"|([^'\"\\s#\\-][^:]*?|-[^\\s:][^:]*?))\\s*:(?:\\s+(.*))?$");

    private YamlText() {
    }

    /** One line of a YAML file, classified. */
    record Line(@NotNull String text, int indent, boolean blank, boolean comment, boolean listItem,
                @NotNull Optional<String> key, boolean inlineValue) {

        static @NotNull Line of(@NotNull String text) {
            int indent = 0;
            while (indent < text.length() && text.charAt(indent) == ' ') {
                indent++;
            }
            String body = text.substring(indent).stripTrailing();
            if (body.isEmpty()) {
                return new Line(text, indent, true, false, false, Optional.empty(), false);
            }
            if (body.startsWith("#")) {
                return new Line(text, indent, false, true, false, Optional.empty(), false);
            }
            if (body.equals("-") || body.startsWith("- ")) {
                return new Line(text, indent, false, false, true, Optional.empty(), false);
            }
            Matcher matcher = KEY.matcher(body);
            if (!matcher.matches()) {
                return new Line(text, indent, false, false, false, Optional.empty(), false);
            }
            String key = matcher.group(1) != null ? matcher.group(1).replace("''", "'")
                    : matcher.group(2) != null ? matcher.group(2)
                    : matcher.group(3).strip();
            String rest = matcher.group(4);
            boolean inline = rest != null && !rest.isBlank() && !rest.stripLeading().startsWith("#");
            return new Line(text, indent, false, false, false, Optional.of(key), inline);
        }

        boolean content() {
            return !blank && !comment;
        }
    }

    static @NotNull List<Line> lines(@NotNull String text) {
        List<Line> lines = new ArrayList<>();
        // A file saved with a byte-order mark would otherwise hide its first key.
        String body = text.startsWith("\uFEFF") ? text.substring(1) : text;
        for (String raw : body.split("\r?\n", -1)) {
            lines.add(Line.of(raw));
        }
        // split(-1) leaves one empty element after a trailing newline; it is not a line of the file.
        if (!lines.isEmpty() && text.endsWith("\n")) {
            lines.removeLast();
        }
        return lines;
    }

    /** Whether the text defines this key path, whatever its value - a bare {@code key:} counts. */
    public static boolean contains(@NotNull String text, @NotNull List<String> path) {
        return find(lines(text), path) >= 0;
    }

    /**
     * The path of every mapping key written in the text, in file order, whatever its value. A key
     * inside a list item, or in the lines of a value written on its own line, has no path here.
     */
    public static @NotNull List<List<String>> keyPaths(@NotNull String text) {
        List<List<String>> paths = new ArrayList<>();
        List<Open> open = new ArrayList<>();
        for (Line line : lines(text)) {
            if (!line.content()) {
                continue;
            }
            closeTo(open, line.indent());
            boolean inside = open.stream().anyMatch(Open::opaque);
            if (line.key().isEmpty()) {
                open.add(new Open(line.indent(), "", true));
                continue;
            }
            String key = line.key().orElseThrow();
            if (!inside) {
                List<String> path = new ArrayList<>(open.stream().map(Open::key).toList());
                path.add(key);
                paths.add(List.copyOf(path));
            }
            open.add(new Open(line.indent(), key, inside || line.inlineValue()));
        }
        return paths;
    }

    /** Closes every key a line at this indent is no longer inside. */
    private static void closeTo(@NotNull List<Open> open, int indent) {
        while (!open.isEmpty() && open.getLast().indent() >= indent) {
            open.removeLast();
        }
    }

    /** A key whose value the lines after it are part of; opaque when those lines are not its keys. */
    private record Open(int indent, @NotNull String key, boolean opaque) {
    }

    /**
     * The comment written directly above a top-level key, without the {@code #} markers, or an
     * empty string. What {@code /hs admin config} shows an operator as the key's description.
     */
    public static @NotNull String commentFor(@NotNull String text, @NotNull String key) {
        return commentFor(text, List.of(key));
    }

    /** The comment written directly above the key at this path, without the {@code #} markers, or an empty string. */
    public static @NotNull String commentFor(@NotNull String text, @NotNull List<String> path) {
        List<Line> lines = lines(text);
        int index = find(lines, path);
        if (index < 0) {
            return "";
        }
        StringBuilder comment = new StringBuilder();
        for (int i = leadingCommentStart(lines, index); i < index; i++) {
            String line = lines.get(i).text().strip().substring(1).strip();
            if (!comment.isEmpty()) {
                comment.append(' ');
            }
            comment.append(line);
        }
        return comment.toString();
    }

    /** The index of the line defining this key path, or -1. */
    static int find(@NotNull List<Line> lines, @NotNull List<String> path) {
        int start = 0;
        int end = lines.size();
        int found = -1;
        for (String key : path) {
            found = indexOfKeyAtFirstLevel(lines, start, end, key);
            if (found < 0) {
                return -1;
            }
            start = found + 1;
            end = valueEnd(lines, found);
        }
        return found;
    }

    /** The line in {@code [start, end)} that defines {@code key} at the indent the first line there sits at, or -1. */
    private static int indexOfKeyAtFirstLevel(@NotNull List<Line> lines, int start, int end, @NotNull String key) {
        int levelIndent = -1;
        for (int i = start; i < end; i++) {
            Line line = lines.get(i);
            if (!line.content()) {
                continue;
            }
            if (levelIndent < 0) {
                levelIndent = line.indent();
            }
            if (line.indent() == levelIndent && line.key().filter(key::equals).isPresent()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * One past the last line of a key's value. Blank and comment lines after the value are left
     * out: they describe whatever comes next.
     */
    static int valueEnd(@NotNull List<Line> lines, int keyIndex) {
        Line key = lines.get(keyIndex);
        boolean sequenceAtSameIndent = !key.inlineValue();
        int last = keyIndex;
        for (int i = keyIndex + 1; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (!line.content()) {
                continue;
            }
            if (line.indent() > key.indent()) {
                last = i;
            } else if (line.indent() == key.indent() && line.listItem() && sequenceAtSameIndent) {
                last = i;
            } else {
                break;
            }
        }
        return last + 1;
    }

    /** The first line of the comment block written directly above a key, with no blank line between. */
    static int leadingCommentStart(@NotNull List<Line> lines, int keyIndex) {
        int start = keyIndex;
        while (start > 0 && lines.get(start - 1).comment()) {
            start--;
        }
        return start;
    }
}
