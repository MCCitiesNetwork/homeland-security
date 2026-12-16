package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.LongestJailTime;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * The longest jail time somebody may type for one thing: a wanted point, a jailing. It is
 * {@code max-jail-time-hours} in jailing-config.yml, and staff with the admin tools are not held to
 * it: the admin commands that take a length of time have none, and a form is no stricter with the
 * same person.
 *
 * @param longest      the longest they may type, or {@link LongestJailTime#NONE}
 * @param longestTyped the longest as it would be typed, such as {@code 72h}; empty for no limit
 * @param noteTemplate {@code max-jail-time-note} as it was read with the limit; empty for no limit
 */
public record JailTimeLimit(@NotNull LongestJailTime longest, @NotNull String longestTyped, @NotNull String noteTemplate) {

    /** No limit: what staff with the admin tools are held to, and every form where none is set. */
    public static final @NotNull JailTimeLimit NONE = new JailTimeLimit(LongestJailTime.NONE, "", "");

    /** Where a refusal line has the note. */
    private static final @NotNull String NOTE = "%max_note%";

    /** Where the note and a capped label have the longest. */
    private static final @NotNull String MAX = "%max%";

    /**
     * The limit on one thing for whoever holds {@code hasPermission}'s nodes. Worked out each time a
     * form is drawn or sent, so {@code /hs reload} lands.
     *
     * A limit longer than {@link TypedAmounts#LONGEST_READABLE_MINUTES} is held to that, the longest
     * the box can read, so the limit named is one that can be typed.
     *
     * @param settings      the jail settings, for {@code max-jail-time-hours}
     * @param hasPermission whether the person typing holds a permission node
     */
    public static @NotNull JailTimeLimit of(@NotNull JailingSettings settings, @NotNull Predicate<String> hasPermission) {
        int hours = settings.maxJailTimeHours();
        if (hours <= 0 || hasPermission.test(HomelandSecurityPermission.ADMIN_TOOLS.permission())) {
            return NONE;
        }
        long configured = TimeUnit.HOURS.toMinutes(hours);
        long minutes = JailTimeBox.readable(configured);
        String typed = minutes == configured ? hours + "h" : JailTimeBox.prefill(minutes);
        return new JailTimeLimit(LongestJailTime.upTo(Duration.ofMinutes(minutes)), typed, settings.maxJailTimeNote());
    }

    /**
     * The limit on a jailing form, for the charges it settles. With no record read ({@code openedMinutes}
     * empty) the box opens empty, so it is {@link #of}'s limit and nothing more. Otherwise it covers
     * the larger of what the box opened with and what the charges add up to now ({@code nowMinutes},
     * empty when they cannot be read again), so charges filed while the form sat open count and the
     * box's own value is never refused.
     *
     * @param settings      the jail settings
     * @param hasPermission whether the officer holds a permission node
     * @param openedMinutes the minutes the charges added up to when the form was built, or empty
     * @param nowMinutes    the minutes they add up to now, when known
     */
    public static @NotNull JailTimeLimit forJailing(
            @NotNull JailingSettings settings, @NotNull Predicate<String> hasPermission,
            @NotNull OptionalLong openedMinutes, @NotNull OptionalLong nowMinutes) {
        if (openedMinutes.isEmpty()) {
            return of(settings, hasPermission);
        }
        long opened = openedMinutes.getAsLong();
        return of(settings, hasPermission).coveringCharges(Math.max(opened, nowMinutes.orElse(opened)));
    }

    /**
     * This limit on a jailing for charges that add up to {@code chargedMinutes}. The jailing form
     * starts at that total, and a form never refuses what it put in the box itself, so the limit is
     * never below it: each charge was within the limit when it was filed, and several can add up to
     * more. An officer is still held to the limit for a longer time they type on their own.
     *
     * A total longer than {@link TypedAmounts#LONGEST_READABLE_MINUTES} is held to that, the longest
     * the box can read, so the limit named is one that can be typed.
     *
     * @param chargedMinutes the minutes the suspect's outstanding charges add up to
     */
    public @NotNull JailTimeLimit coveringCharges(long chargedMinutes) {
        long covered = JailTimeBox.readable(chargedMinutes);
        if (!(longest instanceof LongestJailTime.UpTo(Duration cap)) || covered <= cap.toMinutes()) {
            return this;
        }
        return new JailTimeLimit(LongestJailTime.upTo(Duration.ofMinutes(covered)), JailTimeBox.prefill(chargedMinutes), noteTemplate);
    }

    /** Whether there is a limit to say, on a label and in a refusal. */
    public boolean isCapped() {
        return longest instanceof LongestJailTime.UpTo;
    }

    /** The placeholders of a label or note that names the limit: {@code %max%}. */
    public @NotNull Map<String, String> placeholders() {
        return Map.of(MAX, longestTyped);
    }

    /**
     * The note, bound where a refusal line asks for it: {@code max-jail-time-note} with the limit in
     * it, as it was read with the limit, or nothing for somebody with no limit.
     */
    public @NotNull Map<String, Component> tags() {
        Component note = isCapped()
                ? MiniMessageUtil.parseOrPlain(noteTemplate, placeholders())
                : Component.empty();
        return Map.of(NOTE, note);
    }
}
