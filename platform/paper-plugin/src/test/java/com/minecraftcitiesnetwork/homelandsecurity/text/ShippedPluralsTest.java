package com.minecraftcitiesnetwork.homelandsecurity.text;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import org.assertj.core.api.Assertions;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A count in a shipped line has the s of its plural beside it, so no line reads "1 clues": a word
 * ending in s just after a count's placeholder must come with that count's {@code %name_s%} or
 * {@code <name_s>} in the same line. A Discord template cannot have one, since it is not rendered
 * through MiniMessage, so a count there is worded without a plural.
 */
class ShippedPluralsTest {

    /**
     * The counts a line may name besides those some line already gives an s. Written by hand, so a new
     * placeholder that counts something ({@code %fines%}, {@code %matches%}) is not checked until it is
     * added here or some line gives it an s.
     */
    private static final Set<String> COUNTS = Set.of("count", "total", "charges", "clues", "players", "jailings",
            "released", "minutes", "points", "seconds", "distance", "blocks", "voids", "range", "detectives", "hours",
            "days", "items", "cases", "item_count", "stacks", "judged");

    /** Words that end in s and are no plural: "+3 progress". */
    private static final Set<String> NOT_PLURALS = Set.of("progress");

    /** The plural s a line already gives a count, which makes that count's name one to check everywhere. */
    private static final Pattern PLURAL = Pattern.compile("[%<]([a-z0-9_]+?)_s[%>]");

    /** A placeholder, then the up to three words after it, tags and spaces between them ("3 wanted points"). */
    private static final Pattern COUNTED = Pattern.compile(
            "(?=(?:%([a-z0-9_]+)%|<([a-z0-9_]+)>)((?:\\s?(?:</?[a-z_:#0-9]+>)*\\s?[A-Za-z]+\\b){1,3}))");

    private static final String DISCORD = "game-config/notification-config/discord-webhooks-config.yml";

    private record Line(String file, int number, String text) {

        @Override
        public String toString() {
            return file + ':' + number + ": " + text.strip();
        }
    }

    private static Path resources() {
        return Modules.plugin().resolve("src/main/resources");
    }

    private static List<Line> shippedLines() {
        try (Stream<Path> files = Files.walk(resources())) {
            return files.filter(file -> file.toString().endsWith(".yml"))
                    .flatMap(ShippedPluralsTest::linesOf)
                    .filter(line -> !line.text().stripLeading().startsWith("#"))
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Stream<Line> linesOf(Path file) {
        try {
            List<String> lines = Files.readAllLines(file);
            String name = resources().relativize(file).toString().replace('\\', '/');
            return IntStream.range(0, lines.size()).mapToObj(index -> new Line(name, index + 1, lines.get(index)));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Set<String> countNames(List<Line> lines) {
        Set<String> given = lines.stream()
                .flatMap(line -> PLURAL.matcher(line.text()).results().map(result -> result.group(1)))
                .collect(Collectors.toSet());
        return Stream.concat(given.stream(), COUNTS.stream()).collect(Collectors.toSet());
    }

    /**
     * Whether a word after a count reads as a plural. Four letters at least, since "has" and "was" end
     * in s and are no plurals; a plural of three letters after a count is not caught, and none ships.
     */
    private static boolean isPlural(@NotNull String word) {
        return word.length() >= 4 && word.endsWith("s") && !NOT_PLURALS.contains(word);
    }

    private static boolean countsWithoutItsPlural(Line line, Set<String> counts) {
        Matcher matcher = COUNTED.matcher(line.text());
        return matcher.results().anyMatch(result -> {
            String name = result.group(1) != null ? result.group(1) : result.group(2);
            return counts.contains(name)
                    && Arrays.stream(result.group(3).split("[^A-Za-z]+")).anyMatch(ShippedPluralsTest::isPlural)
                    && !line.text().contains('%' + name + "_s%")
                    && !line.text().contains('<' + name + "_s>");
        });
    }

    /** Whether a line asks for a count's s without naming the count, which no screen then binds. */
    private static boolean pluralWithoutItsCount(Line line) {
        return PLURAL.matcher(line.text()).results().map(result -> result.group(1)).anyMatch(name ->
                !line.text().contains('%' + name + '%') && !line.text().contains('<' + name + '>'));
    }

    @Test
    @DisplayName("every count in a shipped line has the s of its plural beside it")
    void everyCountHasItsPlural() {
        List<Line> lines = shippedLines();
        Set<String> counts = countNames(lines);

        List<Line> without = lines.stream().filter(line -> countsWithoutItsPlural(line, counts)).toList();

        Assertions.assertThat(without)
                .as("a count followed by a plural word with no %s beside it: \"1 clues\" when the count is 1", "%name_s%")
                .isEmpty();
    }

    @Test
    @DisplayName("a line that asks for a count's s names the count too, so the s is bound")
    void everyPluralHasItsCount() {
        Assertions.assertThat(shippedLines())
                .filteredOn(ShippedPluralsTest::pluralWithoutItsCount)
                .as("a line with %s and no %s: the plural is bound only beside its count, so the player reads %s",
                        "%name_s%", "%name%", "%name_s%")
                .isEmpty();
    }

    @Test
    @DisplayName("a Discord template has no plural s, since nothing there binds one")
    void discordHasNoPlural() {
        List<Line> discord = shippedLines().stream().filter(line -> line.file().equals(DISCORD)).toList();
        Assertions.assertThat(discord).as("the Discord file is read").isNotEmpty();

        Assertions.assertThat(discord)
                .filteredOn(line -> PLURAL.matcher(line.text()).find())
                .as("Discord would show %s as written: word the line without a plural", "%name_s%")
                .isEmpty();
    }

    @Test
    @DisplayName("the check finds a count with no plural")
    void theCheckFindsOne() {
        Set<String> counts = Set.of("clues");

        Assertions.assertThat(countsWithoutItsPlural(new Line("x.yml", 1, "line: '%clues% clues registered.'"), counts)).isTrue();
        Assertions.assertThat(countsWithoutItsPlural(new Line("x.yml", 1, "line: '%clues% clue%clues_s% registered.'"), counts)).isFalse();
        Assertions.assertThat(countsWithoutItsPlural(new Line("x.yml", 1, "line: '<clues> <gray>clues</gray>'"), counts)).isTrue();
        Assertions.assertThat(countsWithoutItsPlural(new Line("x.yml", 1, "line: '%clues% wanted points'"), counts)).isTrue();
    }

    @Test
    @DisplayName("the check finds a plural with no count")
    void theCheckFindsAPluralWithNoCount() {
        Assertions.assertThat(pluralWithoutItsCount(new Line("x.yml", 1, "line: 'clue%clues_s% registered.'"))).isTrue();
        Assertions.assertThat(pluralWithoutItsCount(new Line("x.yml", 1, "line: '<gray>clue<clues_s>'"))).isTrue();
        Assertions.assertThat(pluralWithoutItsCount(new Line("x.yml", 1, "line: '%clues% clue%clues_s% registered.'"))).isFalse();
        Assertions.assertThat(pluralWithoutItsCount(new Line("x.yml", 1, "line: '<clues> clue<clues_s>'"))).isFalse();
    }
}
