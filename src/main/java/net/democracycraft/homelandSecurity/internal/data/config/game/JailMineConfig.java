package net.democracycraft.homelandSecurity.internal.data.config.game;

import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Configuration for the jail mine: which blocks reduce a prisoner's sentence and by how much.
 * <p>
 * The two lists are parallel and matched by index: {@code blocks[i]} is reduced by
 * {@code time-per-block[i]}. Only listed blocks reduce anything. If the lists have different
 * lengths the whole system is considered misconfigured and <strong>disabled</strong> — a warning
 * is logged at load and no block awards any reduction until the config is fixed and reloaded.
 * <p>
 * Protection is not this plugin's concern: WorldGuard decides who may break inside the mine, and
 * block regeneration is handled server-side.
 * <p>
 * {@code drop-items} decides whether the mine also pays in loot. It is independent of the
 * reduction table: a misconfigured (non-operational) mine still honours it.
 */
@Configurable(name = "GeneratedJailMineConfig")
public class JailMineConfig {

    /**
     * Matches a duration entry: an integer followed by an optional unit suffix.
     */
    /** A number with no unit at all. Refused, with a warning naming the two likely fixes. */
    private static final Pattern UNITLESS_NUMBER = Pattern.compile("^\\d+$");

    @ConfigValue(fieldName = "blocks", comment = "Block types that reduce a prisoner's sentence when mined in a jail mine. Bukkit Material names, e.g. DIAMOND_ORE or IRON_ORE. Matched by index with time-per-block: the first block uses the first time, and so on. BOTH LISTS MUST HAVE THE SAME LENGTH or the whole jail mine system disables itself with a console warning.")
    private final List<String> blocks;

    @ConfigValue(fieldName = "time-per-block", comment = "Sentence reduction per mined block, matched by index with the blocks list. Format: <number><unit>, where the unit is s (seconds), m or min (minutes), h or hr (hours), d (days) or w or wk (weeks). Case does not matter. Units can be combined: 1h30m. A unit is required: a bare number (e.g. 30) is refused, because it is the difference between a block worth thirty seconds and one worth thirty hours. Anything unparseable is warned in console and that block awards nothing; the rest of the list keeps working.")
    private final List<String> timePerBlock;

    @ConfigValue(fieldName = "drop-items", comment = "Whether blocks broken inside a jail mine drop their items and experience. False (the default) means the mine pays only in sentence reduction and the ores vanish, so a sentence cannot be turned into a mining trip. Set true to let prisoners keep what they mine.")
    private final boolean dropItems;

    /**
     * Parsed reduction table; empty when the config is not operational.
     */
    private final @NotNull Map<Material, Long> reductionMillisByMaterial;

    /**
     * False when the lists are mismatched: the mine awards nothing until fixed.
     */
    private final boolean operational;

    public JailMineConfig(
            @Nullable List<String> blocks,
            @Nullable List<String> timePerBlock,
            boolean dropItems,
            @NotNull ComponentLogger logger
    ) {
        this.blocks = blocks != null ? List.copyOf(blocks) : List.of();
        this.timePerBlock = timePerBlock != null ? List.copyOf(timePerBlock) : List.of();
        this.dropItems = dropItems;

        if (this.blocks.size() != this.timePerBlock.size()) {
            StyledLog.warn(logger, Component.text()
                    .append(Component.text("[JailMine] ", NamedTextColor.GOLD))
                    .append(Component.text("'blocks' has ", NamedTextColor.GRAY))
                    .append(Component.text(this.blocks.size(), NamedTextColor.YELLOW))
                    .append(Component.text(" entries but 'time-per-block' has ", NamedTextColor.GRAY))
                    .append(Component.text(this.timePerBlock.size(), NamedTextColor.YELLOW))
                    .append(Component.text(". The lists must be the same length - the jail mine system is ", NamedTextColor.GRAY))
                    .append(Component.text("DISABLED", NamedTextColor.RED))
                    .append(Component.text(" until fixed.", NamedTextColor.GRAY))
                    .build());
            this.reductionMillisByMaterial = Collections.emptyMap();
            this.operational = false;
            return;
        }

        Map<Material, Long> parsed = new HashMap<>();
        for (int index = 0; index < this.blocks.size(); index++) {
            String blockName = this.blocks.get(index);
            String durationRaw = this.timePerBlock.get(index);

            Material material = Material.matchMaterial(blockName);
            if (material == null) {
                StyledLog.warn(logger, Component.text()
                        .append(Component.text("[JailMine] ", NamedTextColor.GOLD))
                        .append(Component.text("Unknown block type '", NamedTextColor.GRAY))
                        .append(Component.text(blockName, NamedTextColor.YELLOW))
                        .append(Component.text("' (entry " + (index + 1) + ") - entry skipped.", NamedTextColor.GRAY))
                        .build());
                continue;
            }

            OptionalLong durationMillis = parseDurationMillis(durationRaw, logger, index + 1);
            if (durationMillis.isEmpty()) {
                continue;
            }

            parsed.put(material, durationMillis.getAsLong());
        }

        this.reductionMillisByMaterial = Collections.unmodifiableMap(parsed);
        this.operational = true;
    }

    public JailMineConfig(@NotNull GeneratedJailMineConfig generated, @NotNull ComponentLogger logger) {
        this(generated.getBlocks(), generated.getTimePerBlock(), generated.isDropItems(), logger);
    }

    /**
     * Whether the mine may award reductions at all. False when the block/time lists are
     * mismatched (see class Javadoc).
     */
    public boolean isOperational() {
        return operational;
    }

    /**
     * Whether blocks broken inside a jail mine keep their drops and experience. False by default:
     * mining there buys time off the sentence, not ores.
     */
    public boolean isDropItems() {
        return dropItems;
    }

    /**
     * Gets the sentence reduction for mining one block of the given type.
     *
     * @param material the mined block type
     * @return the reduction in milliseconds, or empty if this block awards nothing
     */
    public @NotNull OptionalLong getReductionMillis(@NotNull Material material) {
        Long millis = reductionMillisByMaterial.get(material);
        return millis != null ? OptionalLong.of(millis) : OptionalLong.empty();
    }

    /**
     * Parses one {@code time-per-block} entry.
     * <p>
     * The grammar is the network's shared one, {@code DurationParserUtil}: {@code <number><unit>}
     * segments, units {@code s}, {@code m}/{@code min}, {@code h}/{@code hr}, {@code d},
     * {@code w}/{@code wk}, combinable as {@code 1h30m}, case-insensitive. It replaced a hand-rolled
     * pattern here that understood only a single {@code s}, {@code m} or {@code h} segment, and that
     * multiplied without checking for overflow - so a large enough number wrapped around and bought
     * a prisoner a nonsensical amount of time off their sentence.
     * <p>
     * A bare number is refused. The old parser warned and read it as seconds, which meant a config
     * could stay wrong indefinitely while still working, and nobody had any reason to fix it. The
     * unit is the whole difference between a block worth thirty seconds and one worth thirty hours,
     * so it has to be written down.
     * <p>
     * A refused entry costs that one block its reduction and nothing else - the block and time lists
     * are length-checked before any of this runs, so the mine stays operational and the other blocks
     * keep working. The warning names the fix, because a console line saying only "invalid" leaves
     * an admin guessing at which of several things is wrong.
     *
     * @param raw the configured value
     * @param logger where a malformed entry is reported
     * @param entryNumber the entry's position in the list, for the warning
     * @return the reduction in milliseconds, or empty when the entry is unusable
     */
    static @NotNull OptionalLong parseDurationMillis(@Nullable String raw, @NotNull ComponentLogger logger, int entryNumber) {
        if (raw == null || raw.isBlank()) {
            StyledLog.warn(logger, jailMineWarning("Empty time-per-block entry " + entryNumber + " - entry skipped."));
            return OptionalLong.empty();
        }

        String trimmed = raw.trim();

        if (UNITLESS_NUMBER.matcher(trimmed).matches()) {
            StyledLog.warn(logger, jailMineWarning("Duration '" + raw + "' (entry " + entryNumber
                    + ") has no unit, so it is skipped and that block awards nothing. Write '"
                    + trimmed + "s' for seconds or '" + trimmed + "m' for minutes."));
            return OptionalLong.empty();
        }

        try {
            return OptionalLong.of(DurationParserUtil.parse(trimmed).toMillis());
        } catch (IllegalArgumentException invalid) {
            StyledLog.warn(logger, jailMineWarning("Invalid duration '" + raw + "' (entry " + entryNumber
                    + "), so it is skipped and that block awards nothing: " + invalid.getMessage()
                    + ". Expected <number><unit> with unit s, m, h, d or w, optionally combined - "
                    + "e.g. 30s, 5m, 1h30m."));
            return OptionalLong.empty();
        }
    }

    private static @NotNull Component jailMineWarning(@NotNull String message) {
        return Component.text()
                .append(Component.text("[JailMine] ", NamedTextColor.GOLD))
                .append(Component.text(message, NamedTextColor.GRAY))
                .build();
    }
}
