package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Configuration for the celebration played to a detective when they close a case as
 * {@code SOLVED}: a sound, an action bar and a burst of fireworks.
 * <p>
 * Every part is independently switchable from YAML — a blank sound key or action bar template
 * disables that part, and a firework count of zero or less disables the fireworks. Colors, shapes
 * and the sound key are parsed and validated <strong>once</strong> here, so a typo costs one console
 * warning at load instead of an exception on every solve.
 * <p>
 * Placeholders accepted by {@code solve-actionbar-minimessage}:
 * <ul>
 *   <li>{@code %investigation_title%} — the investigation title, plain-text serialized</li>
 *   <li>{@code %victim_name%} — the victim's resolved player name</li>
 *   <li>{@code %progress%} — the solving detective's progress on the investigation</li>
 * </ul>
 * <p>
 * The two firework lists are cycled independently by index: firework {@code i} takes
 * {@code colors[i % colors.size()]} and {@code types[i % types.size()]}, so the lists neither need
 * to match each other nor the firework count. When every entry of a list is invalid (or the list is
 * missing) the celebration falls back to white {@link FireworkEffect.Type#BALL} fireworks rather
 * than failing.
 */
public class InvestigationCelebrationConfig {

    /** Lowest flight duration a firework may be given. */
    public static final int MINIMUM_FIREWORK_POWER = 0;

    /** Highest flight duration Bukkit accepts on a {@code FireworkMeta}. */
    public static final int MAXIMUM_FIREWORK_POWER = 3;

    /** Used for both the sound volume and the pitch when the configured value is unusable. */
    private static final float DEFAULT_SOUND_LEVEL = 1.0f;

    /** Matches a {@code #RRGGBB} colour entry. */
    private static final @NotNull Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([0-9a-fA-F]{6})$");

    private static final @NotNull String LOG_PREFIX = "InvestigationCelebration";

    private final double solveSoundVolume;

    private final double solveSoundPitch;

    private final @NotNull String solveActionBarMiniMessage;

    private final int fireworkCount;

    private final @NotNull List<String> fireworkColors;

    private final @NotNull List<String> fireworkTypes;

    private final int fireworkPower;

    /**
     * The solve sound as written; blank when it is off. Read through {@link #solveSound()}.
     */
    private final @NotNull String solveSound;

    /**
     * Parsed colors; never empty (white when nothing valid was configured).
     */
    private final @NotNull List<Color> parsedFireworkColors;

    /**
     * Parsed shapes; never empty ({@code BALL} when nothing valid was configured).
     */
    private final @NotNull List<FireworkEffect.Type> parsedFireworkTypes;

    public InvestigationCelebrationConfig(
            @NotNull String solveSound,
            double solveSoundVolume,
            double solveSoundPitch,
            @NotNull String solveActionBarMiniMessage,
            int fireworkCount,
            @NotNull List<String> fireworkColors,
            @NotNull List<String> fireworkTypes,
            int fireworkPower,
            @NotNull Logger logger
    ) {
        this.solveSoundVolume = solveSoundVolume;
        this.solveSoundPitch = solveSoundPitch;
        this.solveActionBarMiniMessage = solveActionBarMiniMessage;
        this.fireworkCount = fireworkCount;
        this.fireworkColors = List.copyOf(fireworkColors);
        this.fireworkTypes = List.copyOf(fireworkTypes);
        this.fireworkPower = fireworkPower;

        this.solveSound = solveSound;
        this.parsedFireworkColors = parseColors(this.fireworkColors, logger);
        this.parsedFireworkTypes = parseTypes(this.fireworkTypes, logger);

        // An empty list would quietly turn every firework white. Say so instead.
        if (fireworkCount > 0) {
            warnAboutUnreadableList(fireworkColors, "firework-colors", "every firework will be white", logger);
            warnAboutUnreadableList(fireworkTypes, "firework-types", "every firework will be a BALL", logger);
        }
    }

    /**
     * Warns when a firework list holds nothing, as opposed to holding entries that individually
     * failed to parse - those are reported one by one where they are parsed.
     */
    private static void warnAboutUnreadableList(
            @NotNull List<String> raw,
            @NotNull String key,
            @NotNull String consequence,
            @NotNull Logger logger
    ) {
        if (!raw.isEmpty()) {
            return;
        }

        StyledLog.warn(logger, LOG_PREFIX, key + " lists nothing, so " + consequence
                + ". List one entry per line, a dash and a space before each, like: - RED");
    }

    public InvestigationCelebrationConfig(@NotNull InvestigationCelebrationSettings settings, @NotNull Logger logger) {
        this(
                settings.solveSound(),
                settings.solveSoundVolume(),
                settings.solveSoundPitch(),
                settings.solveActionBarMiniMessage(),
                settings.fireworkCount(),
                settings.fireworkColors(),
                settings.fireworkTypes(),
                settings.fireworkPower(),
                logger
        );
    }

    /**
     * Gets the sound key played to the detective on a solve.
     *
     * @return the parsed key, empty when the sound is disabled or misconfigured
     */
    public @NotNull Optional<Key> solveSound() {
        return SoundKeys.of(solveSound);
    }

    /**
     * Gets the solve sound volume, floored so an unset key cannot produce a silent sound.
     *
     * @return the volume, never below 1.0 when unconfigured
     */
    public float solveSoundVolume() {
        return solveSoundVolume > 0.0d ? (float) solveSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    /**
     * Gets the solve sound pitch, floored so an unset key cannot produce an inaudible pitch.
     *
     * @return the pitch, never below 1.0 when unconfigured
     */
    public float solveSoundPitch() {
        return solveSoundPitch > 0.0d ? (float) solveSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    /**
     * Resolves the solve action bar.
     *
     * @param placeholders placeholder map to resolve, see the class Javadoc for the accepted keys
     * @return the resolved action bar, empty when the template is blank (disabled)
     */
    public @NotNull Optional<Component> getSolveActionBar(@NotNull Map<String, String> placeholders) {
        if (solveActionBarMiniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(solveActionBarMiniMessage, placeholders));
    }

    /**
     * Gets how many fireworks to launch.
     *
     * @return the firework count, or 0 when fireworks are disabled
     */
    public int fireworkCount() {
        return Math.max(0, fireworkCount);
    }

    /**
     * Gets the parsed firework colors, cycled by index at the call site.
     *
     * @return the colors, never empty
     */
    public @NotNull List<Color> fireworkColors() {
        return parsedFireworkColors;
    }

    /**
     * Gets the parsed firework shapes, cycled by index at the call site.
     *
     * @return the shapes, never empty
     */
    public @NotNull List<FireworkEffect.Type> fireworkTypes() {
        return parsedFireworkTypes;
    }

    /**
     * Gets the firework flight duration, clamped to what Bukkit accepts.
     *
     * @return the power between 0 and 3
     */
    public int fireworkPower() {
        return Math.clamp(fireworkPower, MINIMUM_FIREWORK_POWER, MAXIMUM_FIREWORK_POWER);
    }

    /**
     * Parses the color list, skipping (and warning about) each unusable entry. An empty result
     * falls back to a single white color so the celebration degrades instead of crashing.
     */
    private static @NotNull List<Color> parseColors(@NotNull List<String> raw, @NotNull Logger logger) {
        List<Color> parsed = new ArrayList<>(raw.size());
        for (int index = 0; index < raw.size(); index++) {
            parseColor(raw.get(index), logger, index + 1).ifPresent(parsed::add);
        }

        if (parsed.isEmpty()) {
            return List.of(Color.WHITE);
        }
        return List.copyOf(parsed);
    }

    private static @NotNull Optional<Color> parseColor(@NotNull String raw, @NotNull Logger logger, int entryNumber) {
        if (raw.isBlank()) {
            StyledLog.warn(logger, LOG_PREFIX, "Empty firework-colors entry " + entryNumber + " - entry skipped.");
            return Optional.empty();
        }

        String value = raw.trim();
        if (HEX_COLOR_PATTERN.matcher(value).matches()) {
            return Optional.of(Color.fromRGB(Integer.parseInt(value.substring(1), 16)));
        }

        try {
            return Optional.of(DyeColor.valueOf(value.toUpperCase(Locale.ROOT)).getFireworkColor());
        } catch (IllegalArgumentException unknownColor) {
            StyledLog.warn(logger, LOG_PREFIX, "Unknown firework colour '" + value + "' (entry " + entryNumber
                    + "). Use a DyeColor name (RED, LIME, LIGHT_BLUE, ...) or a #RRGGBB hex value - entry skipped.");
            return Optional.empty();
        }
    }

    /**
     * Parses the shape list, skipping (and warning about) each unusable entry. An empty result falls
     * back to a single {@code BALL} so the celebration degrades instead of crashing.
     */
    private static @NotNull List<FireworkEffect.Type> parseTypes(@NotNull List<String> raw, @NotNull Logger logger) {
        List<FireworkEffect.Type> parsed = new ArrayList<>(raw.size());
        for (int index = 0; index < raw.size(); index++) {
            parseType(raw.get(index), logger, index + 1).ifPresent(parsed::add);
        }

        if (parsed.isEmpty()) {
            return List.of(FireworkEffect.Type.BALL);
        }
        return List.copyOf(parsed);
    }

    private static @NotNull Optional<FireworkEffect.Type> parseType(@NotNull String raw, @NotNull Logger logger, int entryNumber) {
        if (raw.isBlank()) {
            StyledLog.warn(logger, LOG_PREFIX, "Empty firework-types entry " + entryNumber + " - entry skipped.");
            return Optional.empty();
        }

        try {
            return Optional.of(FireworkEffect.Type.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException unknownType) {
            StyledLog.warn(logger, LOG_PREFIX, "Unknown firework type '" + raw + "' (entry " + entryNumber
                    + "). Use BALL, BALL_LARGE, STAR, BURST or CREEPER - entry skipped.");
            return Optional.empty();
        }
    }
}
