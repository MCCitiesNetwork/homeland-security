package net.democracycraft.homelandSecurity.internal.data.config.game;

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
import java.util.regex.Matcher;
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
 */
@Configurable(name = "GeneratedJailMineConfig")
public class JailMineConfig {

    /**
     * Matches a duration entry: an integer followed by an optional unit suffix.
     */
    private static final Pattern DURATION_PATTERN = Pattern.compile("^(\\d+)([a-zA-Z]?)$");

    @ConfigValue(fieldName = "blocks", comment = "Block types that reduce a prisoner's sentence when mined in a jail mine. Bukkit Material names, e.g. DIAMOND_ORE or IRON_ORE. Matched by index with time-per-block: the first block uses the first time, and so on. BOTH LISTS MUST HAVE THE SAME LENGTH or the whole jail mine system disables itself with a console warning.")
    private final List<String> blocks;

    @ConfigValue(fieldName = "time-per-block", comment = "Sentence reduction per mined block, matched by index with the blocks list. Format: <number><unit> where the unit is s/S (seconds), m/M (minutes) or h/H (hours) - e.g. 30s, 5m or 1h. A number without a unit (e.g. 30) is a syntax error: it is warned in console and treated as seconds. Any other unit letter invalidates the entry (warned and skipped).")
    private final List<String> timePerBlock;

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
            @NotNull ComponentLogger logger
    ) {
        this.blocks = blocks != null ? List.copyOf(blocks) : List.of();
        this.timePerBlock = timePerBlock != null ? List.copyOf(timePerBlock) : List.of();

        if (this.blocks.size() != this.timePerBlock.size()) {
            logger.warn(Component.text()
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
                logger.warn(Component.text()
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
        this(generated.getBlocks(), generated.getTimePerBlock(), logger);
    }

    /**
     * Whether the mine may award reductions at all. False when the block/time lists are
     * mismatched (see class Javadoc).
     */
    public boolean isOperational() {
        return operational;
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
     * Parses a duration entry: {@code <number><unit>} with unit s/S, m/M or h/H.
     * A missing unit is a syntax error, warned and defaulted to seconds. An unknown unit or a
     * non-numeric value invalidates the entry.
     */
    private static @NotNull OptionalLong parseDurationMillis(@Nullable String raw, @NotNull ComponentLogger logger, int entryNumber) {
        if (raw == null || raw.isBlank()) {
            logger.warn(jailMineWarning("Empty time-per-block entry " + entryNumber + " - entry skipped."));
            return OptionalLong.empty();
        }

        Matcher matcher = DURATION_PATTERN.matcher(raw.trim());
        if (!matcher.matches()) {
            logger.warn(jailMineWarning("Invalid duration '" + raw + "' (entry " + entryNumber
                    + "). Expected <number><unit> with unit s, m or h (e.g. 30s, 5m, 1h) - entry skipped."));
            return OptionalLong.empty();
        }

        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2);

        return switch (unit.toLowerCase()) {
            case "s" -> OptionalLong.of(TimeUnit.SECONDS.toMillis(amount));
            case "m" -> OptionalLong.of(TimeUnit.MINUTES.toMillis(amount));
            case "h" -> OptionalLong.of(TimeUnit.HOURS.toMillis(amount));
            case "" -> {
                logger.warn(jailMineWarning("Duration '" + raw + "' (entry " + entryNumber
                        + ") has no unit - syntax error, defaulting to seconds. Use s, m or h explicitly."));
                yield OptionalLong.of(TimeUnit.SECONDS.toMillis(amount));
            }
            default -> {
                logger.warn(jailMineWarning("Unknown duration unit '" + unit + "' in '" + raw + "' (entry " + entryNumber
                        + "). Use s (seconds), m (minutes) or h (hours) - entry skipped."));
                yield OptionalLong.empty();
            }
        };
    }

    private static @NotNull Component jailMineWarning(@NotNull String message) {
        return Component.text()
                .append(Component.text("[JailMine] ", NamedTextColor.GOLD))
                .append(Component.text(message, NamedTextColor.GRAY))
                .build();
    }
}
