package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
@Configurable(name = "GeneratedInvestigationCelebrationConfig")
public class InvestigationCelebrationConfig {

    /** Lowest flight duration a firework may be given. */
    public static final int MINIMUM_FIREWORK_POWER = 0;

    /** Highest flight duration Bukkit accepts on a {@code FireworkMeta}. */
    public static final int MAXIMUM_FIREWORK_POWER = 3;

    /** Used for both the sound volume and the pitch when the configured value is unusable. */
    private static final float DEFAULT_SOUND_LEVEL = 1.0f;

    /** Matches a {@code #RRGGBB} colour entry. */
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([0-9a-fA-F]{6})$");

    private static final String LOG_PREFIX = "InvestigationCelebration";

    @ConfigValue(fieldName = "solve-sound", comment = "Sound key played to the detective who closes a case as SOLVED, e.g. minecraft:entity.player.levelup. Leave empty to play no sound. A malformed key is warned in console and disables the sound.")
    private final String solveSound;

    @ConfigValue(fieldName = "solve-sound-volume", comment = "Volume of the solve sound. A value of 0 or less, or a missing key, falls back to 1.0.")
    private final double solveSoundVolume;

    @ConfigValue(fieldName = "solve-sound-pitch", comment = "Pitch of the solve sound. A value of 0 or less, or a missing key, falls back to 1.0.")
    private final double solveSoundPitch;

    @ConfigValue(fieldName = "solve-actionbar-minimessage", comment = "MiniMessage action bar shown to the detective who solved the case. Placeholders: %investigation_title% (plain-text title), %victim_name% (victim player name) and %progress% (that detective's progress). Leave empty to send no action bar.")
    private final String solveActionBarMiniMessage;

    @ConfigValue(fieldName = "firework-count", comment = "How many fireworks to launch at the detective. 0 or less launches none.")
    private final int fireworkCount;

    @ConfigValue(fieldName = "firework-colors", comment = "Colour of each launched firework, one entry per firework and cycled when there are fewer entries than fireworks. Each entry is either a DyeColor name (RED, LIME, LIGHT_BLUE, ...) or a #RRGGBB hex value. Invalid entries are warned in console and skipped; when none survive, every firework is white.")
    private final List<String> fireworkColors;

    @ConfigValue(fieldName = "firework-types", comment = "Shape of each launched firework, cycled by index independently of firework-colors. Valid values: BALL, BALL_LARGE, STAR, BURST, CREEPER. Invalid entries are warned in console and skipped; when none survive, every firework is a BALL.")
    private final List<String> fireworkTypes;

    @ConfigValue(fieldName = "firework-power", comment = "Flight duration of each firework, clamped to the range 0 to 3.")
    private final int fireworkPower;

    /**
     * Parsed sound key; null when the sound is disabled or the key was malformed.
     */
    private final @Nullable Key solveSoundKey;

    /**
     * Parsed colors; never empty (white when nothing valid was configured).
     */
    private final @NotNull List<Color> parsedFireworkColors;

    /**
     * Parsed shapes; never empty ({@code BALL} when nothing valid was configured).
     */
    private final @NotNull List<FireworkEffect.Type> parsedFireworkTypes;

    public InvestigationCelebrationConfig(
            @Nullable String solveSound,
            double solveSoundVolume,
            double solveSoundPitch,
            @Nullable String solveActionBarMiniMessage,
            int fireworkCount,
            @Nullable List<String> fireworkColors,
            @Nullable List<String> fireworkTypes,
            int fireworkPower,
            @NotNull ComponentLogger logger
    ) {
        this.solveSound = solveSound;
        this.solveSoundVolume = solveSoundVolume;
        this.solveSoundPitch = solveSoundPitch;
        this.solveActionBarMiniMessage = solveActionBarMiniMessage;
        this.fireworkCount = fireworkCount;
        this.fireworkColors = fireworkColors != null ? List.copyOf(fireworkColors) : List.of();
        this.fireworkTypes = fireworkTypes != null ? List.copyOf(fireworkTypes) : List.of();
        this.fireworkPower = fireworkPower;

        this.solveSoundKey = parseSoundKey(solveSound, logger);
        this.parsedFireworkColors = parseColors(this.fireworkColors, logger);
        this.parsedFireworkTypes = parseTypes(this.fireworkTypes, logger);

        // A key that is not a YAML list reads back as null, exactly like a missing one, and the
        // fallbacks would then quietly turn every firework white. Say so instead: the usual cause is
        // a dash written without the space that makes it a list entry.
        if (getFireworkCount() > 0) {
            warnAboutUnreadableList(fireworkColors, "firework-colors", "every firework will be white", logger);
            warnAboutUnreadableList(fireworkTypes, "firework-types", "every firework will be a BALL", logger);
        }
    }

    /**
     * Warns when a firework list could not be read as a list at all, as opposed to holding entries
     * that individually failed to parse - those are reported one by one where they are parsed.
     */
    private static void warnAboutUnreadableList(
            @Nullable List<String> raw,
            @NotNull String key,
            @NotNull String consequence,
            @NotNull ComponentLogger logger
    ) {
        if (raw != null && !raw.isEmpty()) {
            return;
        }

        StyledLog.warn(logger, LOG_PREFIX, key + " is missing or is not a YAML list, so " + consequence
                + ". Each entry needs a dash followed by a space, like: - RED");
    }

    public InvestigationCelebrationConfig(@NotNull GeneratedInvestigationCelebrationConfig generated, @NotNull ComponentLogger logger) {
        this(
                generated.getSolveSound(),
                generated.getSolveSoundVolume(),
                generated.getSolveSoundPitch(),
                generated.getSolveActionBarMiniMessage(),
                generated.getFireworkCount(),
                generated.getFireworkColors(),
                generated.getFireworkTypes(),
                generated.getFireworkPower(),
                logger
        );
    }

    /**
     * Gets the sound key played to the detective on a solve.
     *
     * @return the parsed key, or {@code null} when the sound is disabled or misconfigured
     */
    public @Nullable Key getSolveSound() {
        return solveSoundKey;
    }

    /**
     * Gets the solve sound volume, floored so an unset key cannot produce a silent sound.
     *
     * @return the volume, never below 1.0 when unconfigured
     */
    public float getSolveSoundVolume() {
        return solveSoundVolume > 0.0d ? (float) solveSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    /**
     * Gets the solve sound pitch, floored so an unset key cannot produce an inaudible pitch.
     *
     * @return the pitch, never below 1.0 when unconfigured
     */
    public float getSolveSoundPitch() {
        return solveSoundPitch > 0.0d ? (float) solveSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    /**
     * Resolves the solve action bar.
     *
     * @param placeholders placeholder map to resolve, see the class Javadoc for the accepted keys
     * @return the resolved action bar, or {@code null} when the template is blank (disabled)
     */
    public @Nullable Component getSolveActionBar(@NotNull Map<String, String> placeholders) {
        if (solveActionBarMiniMessage == null || solveActionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(solveActionBarMiniMessage, placeholders);
    }

    /**
     * Gets how many fireworks to launch.
     *
     * @return the firework count, or 0 when fireworks are disabled
     */
    public int getFireworkCount() {
        return Math.max(0, fireworkCount);
    }

    /**
     * Gets the parsed firework colors, cycled by index at the call site.
     *
     * @return the colors, never empty
     */
    public @NotNull List<Color> getFireworkColors() {
        return parsedFireworkColors;
    }

    /**
     * Gets the parsed firework shapes, cycled by index at the call site.
     *
     * @return the shapes, never empty
     */
    public @NotNull List<FireworkEffect.Type> getFireworkTypes() {
        return parsedFireworkTypes;
    }

    /**
     * Gets the firework flight duration, clamped to what Bukkit accepts.
     *
     * @return the power between 0 and 3
     */
    public int getFireworkPower() {
        return Math.clamp(fireworkPower, MINIMUM_FIREWORK_POWER, MAXIMUM_FIREWORK_POWER);
    }

    /**
     * Parses the sound key, treating a blank or missing value as the off switch and a malformed key
     * as a warned-and-disabled sound.
     */
    private static @Nullable Key parseSoundKey(@Nullable String raw, @NotNull ComponentLogger logger) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Key.key(raw.trim());
        } catch (RuntimeException malformedKey) {
            StyledLog.warn(logger, LOG_PREFIX, "Invalid solve-sound key '" + raw
                    + "' - the solve sound is disabled until fixed.");
            return null;
        }
    }

    /**
     * Parses the color list, skipping (and warning about) each unusable entry. An empty result
     * falls back to a single white color so the celebration degrades instead of crashing.
     */
    private static @NotNull List<Color> parseColors(@NotNull List<String> raw, @NotNull ComponentLogger logger) {
        List<Color> parsed = new ArrayList<>(raw.size());
        for (int index = 0; index < raw.size(); index++) {
            Color color = parseColor(raw.get(index), logger, index + 1);
            if (color != null) {
                parsed.add(color);
            }
        }

        if (parsed.isEmpty()) {
            return List.of(Color.WHITE);
        }
        return List.copyOf(parsed);
    }

    private static @Nullable Color parseColor(@Nullable String raw, @NotNull ComponentLogger logger, int entryNumber) {
        if (raw == null || raw.isBlank()) {
            StyledLog.warn(logger, LOG_PREFIX, "Empty firework-colors entry " + entryNumber + " - entry skipped.");
            return null;
        }

        String value = raw.trim();
        if (HEX_COLOR_PATTERN.matcher(value).matches()) {
            return Color.fromRGB(Integer.parseInt(value.substring(1), 16));
        }

        try {
            return DyeColor.valueOf(value.toUpperCase(Locale.ROOT)).getFireworkColor();
        } catch (IllegalArgumentException unknownColor) {
            StyledLog.warn(logger, LOG_PREFIX, "Unknown firework colour '" + value + "' (entry " + entryNumber
                    + "). Use a DyeColor name (RED, LIME, LIGHT_BLUE, ...) or a #RRGGBB hex value - entry skipped.");
            return null;
        }
    }

    /**
     * Parses the shape list, skipping (and warning about) each unusable entry. An empty result falls
     * back to a single {@code BALL} so the celebration degrades instead of crashing.
     */
    private static @NotNull List<FireworkEffect.Type> parseTypes(@NotNull List<String> raw, @NotNull ComponentLogger logger) {
        List<FireworkEffect.Type> parsed = new ArrayList<>(raw.size());
        for (int index = 0; index < raw.size(); index++) {
            FireworkEffect.Type type = parseType(raw.get(index), logger, index + 1);
            if (type != null) {
                parsed.add(type);
            }
        }

        if (parsed.isEmpty()) {
            return List.of(FireworkEffect.Type.BALL);
        }
        return List.copyOf(parsed);
    }

    private static @Nullable FireworkEffect.Type parseType(@Nullable String raw, @NotNull ComponentLogger logger, int entryNumber) {
        if (raw == null || raw.isBlank()) {
            StyledLog.warn(logger, LOG_PREFIX, "Empty firework-types entry " + entryNumber + " - entry skipped.");
            return null;
        }

        try {
            return FireworkEffect.Type.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownType) {
            StyledLog.warn(logger, LOG_PREFIX, "Unknown firework type '" + raw + "' (entry " + entryNumber
                    + "). Use BALL, BALL_LARGE, STAR, BURST or CREEPER - entry skipped.");
            return null;
        }
    }
}
