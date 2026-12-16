package com.minecraftcitiesnetwork.homelandsecurity.jail.mine;

import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.logging.Logger;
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
public class JailMineConfig {

    /** A number with no unit at all. Refused, with a warning naming the two likely fixes. */
    private static final @NotNull Pattern UNITLESS_NUMBER = Pattern.compile("^\\d+$");

    private final @NotNull List<String> blocks;

    private final @NotNull List<String> timePerBlock;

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
            @NotNull List<String> blocks,
            @NotNull List<String> timePerBlock,
            boolean dropItems,
            @NotNull Logger logger
    ) {
        this.blocks = List.copyOf(blocks);
        this.timePerBlock = List.copyOf(timePerBlock);
        this.dropItems = dropItems;

        if (this.blocks.size() != this.timePerBlock.size()) {
            StyledLog.warn(logger, "JailMine",
                    "'blocks' has " + this.blocks.size() + " entries but 'time-per-block' has " + this.timePerBlock.size()
                            + ". The lists must be the same length - the jail mine system is DISABLED until fixed.");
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
                StyledLog.warn(logger, "JailMine", "Unknown block type '" + blockName + "' (entry " + (index + 1) + ") - entry skipped.");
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

    public JailMineConfig(@NotNull JailMineSettings settings, @NotNull Logger logger) {
        this(settings.blocks(), settings.timePerBlock(), settings.dropItems(), logger);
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
    static @NotNull OptionalLong parseDurationMillis(@NotNull String raw, @NotNull Logger logger, int entryNumber) {
        if (raw.isBlank()) {
            StyledLog.warn(logger, "JailMine", "Empty time-per-block entry " + entryNumber + " - entry skipped.");
            return OptionalLong.empty();
        }

        String trimmed = raw.trim();

        if (UNITLESS_NUMBER.matcher(trimmed).matches()) {
            StyledLog.warn(logger, "JailMine", "Duration '" + raw + "' (entry " + entryNumber
                    + ") has no unit, so it is skipped and that block awards nothing. Write '"
                    + trimmed + "s' for seconds or '" + trimmed + "m' for minutes.");
            return OptionalLong.empty();
        }

        try {
            return OptionalLong.of(DurationParserUtil.parse(trimmed).toMillis());
        } catch (IllegalArgumentException invalid) {
            StyledLog.warn(logger, "JailMine", "Invalid duration '" + raw + "' (entry " + entryNumber
                    + "), so it is skipped and that block awards nothing. "
                    + "Expected <number><unit> with unit s, m, h, d or w, optionally combined - "
                    + "e.g. 30s, 5m, 1h30m.", invalid);
            return OptionalLong.empty();
        }
    }
}
