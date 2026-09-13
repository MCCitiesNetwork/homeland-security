package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds keys to a YAML file as text, so everything already in the file stays exactly as written.
 * <p>
 * Configurate cannot do this itself. Its YAML loader reads with comments switched off, so loading a
 * file and saving it back keeps the header and drops every other comment - and re-indents nested
 * sections while it is at it. Realty re-saves on every boot and accepts that; here every setting in
 * {@code game-config/} is documented by the comment above it, and an operator's file must not lose
 * that the first time the plugin starts after an upgrade. So a missing key is copied from the shipped
 * file together with the comment that explains it and inserted where it belongs, and a file that is
 * missing nothing is never written at all.
 * <p>
 * Understands the block-style YAML this plugin ships: keys at a consistent indent, scalar values,
 * and lists written either flow-style or as {@code -} items. A parent written as a flow map or a
 * scalar cannot take a child line, and {@link #insert} refuses rather than guessing.
 */
public final class YamlKeyInserter {

    /** A bare or quoted mapping key at the start of a line, followed by a colon and a space or the end. */
    private static final Pattern KEY = Pattern.compile(
            "^(?:'((?:[^']|'')*)'|\"((?:[^\"\\\\]|\\\\.)*)\"|([^'\"\\s#\\-][^:]*?|-[^\\s:][^:]*?))\\s*:(?:\\s+(.*))?$");

    private YamlKeyInserter() {
    }

    /** One line of a YAML file, classified. */
    record Line(@NotNull String text, int indent, boolean blank, boolean comment, boolean listItem,
                @Nullable String key, boolean inlineValue) {

        static @NotNull Line of(@NotNull String text) {
            int indent = 0;
            while (indent < text.length() && text.charAt(indent) == ' ') {
                indent++;
            }
            String body = text.substring(indent).stripTrailing();
            if (body.isEmpty()) {
                return new Line(text, indent, true, false, false, null, false);
            }
            if (body.startsWith("#")) {
                return new Line(text, indent, false, true, false, null, false);
            }
            if (body.equals("-") || body.startsWith("- ")) {
                return new Line(text, indent, false, false, true, null, false);
            }
            Matcher matcher = KEY.matcher(body);
            if (!matcher.matches()) {
                return new Line(text, indent, false, false, false, null, false);
            }
            String key = matcher.group(1) != null ? matcher.group(1).replace("''", "'")
                    : matcher.group(2) != null ? matcher.group(2)
                    : matcher.group(3).strip();
            String rest = matcher.group(4);
            boolean inline = rest != null && !rest.isBlank() && !rest.stripLeading().startsWith("#");
            return new Line(text, indent, false, false, false, key, inline);
        }

        boolean content() {
            return !blank && !comment;
        }
    }

    static @NotNull List<Line> lines(@NotNull String text) {
        List<Line> lines = new ArrayList<>();
        for (String raw : text.split("\r?\n", -1)) {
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
     * The comment written directly above a top-level key, without the {@code #} markers, or an
     * empty string. What {@code /hs admin config} shows an operator as the key's description.
     */
    public static @NotNull String commentFor(@NotNull String text, @NotNull String key) {
        List<Line> lines = lines(text);
        int index = find(lines, List.of(key));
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

    /**
     * Inserts every missing key path into {@code live}, each copied from {@code bundled} with the
     * comment above it. A top-level key is appended after a blank line; a nested key goes at the end
     * of its parent section, re-indented to match the section it joins. A path the live text already
     * defines is skipped, so running this twice changes nothing the second time.
     *
     * @param paths shallowest-missing paths; each one's parent must already be in {@code live}
     * @throws IllegalArgumentException when a path is not in {@code bundled}, its parent is not in
     *                                  {@code live}, or the parent is written inline and cannot take a child line
     */
    public static @NotNull String insert(@NotNull String live, @NotNull String bundled, @NotNull List<List<String>> paths) {
        String newline = live.contains("\r\n") ? "\r\n" : "\n";
        List<Line> shipped = lines(bundled);
        List<String> out = new ArrayList<>();
        for (Line line : lines(live)) {
            out.add(line.text());
        }

        for (List<String> path : paths) {
            List<Line> current = new ArrayList<>(out.size());
            for (String text : out) {
                current.add(Line.of(text));
            }
            if (find(current, path) >= 0) {
                continue;
            }

            int shippedKey = find(shipped, path);
            if (shippedKey < 0) {
                throw new IllegalArgumentException("'" + String.join(".", path) + "' is not in the shipped file");
            }
            List<String> block = new ArrayList<>();
            for (int i = leadingCommentStart(shipped, shippedKey); i < valueEnd(shipped, shippedKey); i++) {
                block.add(shipped.get(i).text());
            }

            if (path.size() == 1) {
                while (!out.isEmpty() && out.getLast().isBlank()) {
                    out.removeLast();
                }
                if (!out.isEmpty()) {
                    out.add("");
                }
                out.addAll(reindent(block, -shipped.get(shippedKey).indent()));
                continue;
            }

            List<String> parentPath = path.subList(0, path.size() - 1);
            int parent = find(current, parentPath);
            if (parent < 0) {
                throw new IllegalArgumentException("'" + String.join(".", parentPath) + "' is not in the file");
            }
            if (current.get(parent).inlineValue()) {
                throw new IllegalArgumentException("'" + String.join(".", parentPath)
                        + "' is written on one line, so '" + path.getLast() + "' cannot be added under it");
            }
            int insertAt = valueEnd(current, parent);
            int childIndent = -1;
            for (int i = parent + 1; i < insertAt; i++) {
                if (current.get(i).content()) {
                    childIndent = current.get(i).indent();
                    break;
                }
            }
            if (childIndent < 0) {
                int shippedParent = find(shipped, parentPath);
                childIndent = current.get(parent).indent()
                        + (shipped.get(shippedKey).indent() - shipped.get(shippedParent).indent());
            }
            out.addAll(insertAt, reindent(block, childIndent - shipped.get(shippedKey).indent()));
        }

        StringBuilder result = new StringBuilder();
        for (String line : out) {
            result.append(line).append(newline);
        }
        return result.toString();
    }

    /** The index of the line defining this key path, or -1. */
    static int find(@NotNull List<Line> lines, @NotNull List<String> path) {
        int start = 0;
        int end = lines.size();
        int found = -1;
        for (String key : path) {
            found = -1;
            int levelIndent = -1;
            for (int i = start; i < end; i++) {
                Line line = lines.get(i);
                if (!line.content()) {
                    continue;
                }
                if (levelIndent < 0) {
                    levelIndent = line.indent();
                }
                if (line.indent() == levelIndent && key.equals(line.key())) {
                    found = i;
                    break;
                }
            }
            if (found < 0) {
                return -1;
            }
            start = found + 1;
            end = valueEnd(lines, found);
        }
        return found;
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

    private static @NotNull List<String> reindent(@NotNull List<String> block, int shift) {
        List<String> shifted = new ArrayList<>(block.size());
        for (String line : block) {
            if (shift >= 0) {
                shifted.add(line.isBlank() ? line : " ".repeat(shift) + line);
            } else {
                int remove = 0;
                while (remove < -shift && remove < line.length() && line.charAt(remove) == ' ') {
                    remove++;
                }
                shifted.add(line.substring(remove));
            }
        }
        return shifted;
    }
}
