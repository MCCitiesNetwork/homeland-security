package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationStepsConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Base of every step: identity, position in the sequence, and the config-backed texts.
 * <p>
 * Mirrors {@code ToolImp}: the step's {@code NamespacedKey}, name and description come from
 * configuration, and subclasses only add their completion rule and their data. Steps are stateless
 * and constructed once per provider - cheap enough to survive the reload-rebuilds tools go through.
 *
 * @param <InvestigationType> the kind of investigation this step belongs to
 */
public abstract class AbstractInvestigationStep<InvestigationType extends Investigation<?, ?>>
        implements InvestigationStep<InvestigationType> {

    protected final @NotNull HomelandSecurity plugin;
    private final @NotNull String stepKey;
    private final int order;
    private final int totalSteps;
    private final @NotNull NamespacedKey namespacedKey;

    protected AbstractInvestigationStep(
            @NotNull HomelandSecurity plugin,
            @NotNull String stepKey,
            int order,
            int totalSteps
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.stepKey = Objects.requireNonNull(stepKey, "stepKey");
        this.order = order;
        this.totalSteps = totalSteps;
        // NamespacedKey lowercases its key; underscores keep it valid for a dashed step key.
        this.namespacedKey = new NamespacedKey(plugin, "step_" + stepKey.replace('-', '_'));
    }

    @Override
    public @NotNull String getStepKey() {
        return stepKey;
    }

    @Override
    public int getOrder() {
        return order;
    }

    @Override
    public int getTotalSteps() {
        return totalSteps;
    }

    @Override
    public @NotNull NamespacedKey getNamespaceKey() {
        return namespacedKey;
    }

    @Override
    public @NotNull Component getName() {
        return stepsConfig().getStepName(stepKey, sequencePlaceholders());
    }

    @Override
    public @NotNull Component getDescription() {
        return stepsConfig().getStepDescription(stepKey, sequencePlaceholders());
    }

    /**
     * Default info: the placeholders every step shares. Subclasses call
     * {@link #basePlaceholders} and add their own on top.
     */
    @Override
    public @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull InvestigationType investigation) {
        return StepInfo.of(basePlaceholders(investigation));
    }

    /**
     * The placeholders every step template can use, whatever the step type.
     */
    protected @NotNull Map<String, String> basePlaceholders(@NotNull InvestigationType investigation) {
        Map<String, String> placeholders = new HashMap<>(sequencePlaceholders());
        placeholders.put("%investigation_title%",
                PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        placeholders.put("%step_name%",
                PlainTextComponentSerializer.plainText().serialize(getName()));
        return placeholders;
    }

    /**
     * The placeholders known without an investigation, safe for {@link #getName()} itself.
     */
    @Contract(" -> new")
    private @NotNull @Unmodifiable Map<String, String> sequencePlaceholders() {
        return Map.of(
                "%step_number%", String.valueOf(order),
                "%total_steps%", String.valueOf(totalSteps)
        );
    }

    /**
     * Adds {@code %location%} and {@code %distance%} for a target, the shared rendering of every
     * location-guided step. A cross-world target has no meaningful distance, so the placeholder
     * carries the world's name instead of a number that would be a lie.
     *
     * @param placeholders the map to add to
     * @param detective    the detective being guided
     * @param target       the target, or null when there is none (renders as unknown)
     */
    protected static void putLocationPlaceholders(
            @NotNull Map<String, String> placeholders,
            @NotNull Player detective,
            @Nullable Location target
    ) {
        if (target == null || target.getWorld() == null) {
            placeholders.put("%location%", "unknown");
            placeholders.put("%distance%", "?");
            return;
        }

        placeholders.put("%location%",
                target.getBlockX() + ", " + target.getBlockY() + ", " + target.getBlockZ());

        if (detective.getWorld().equals(target.getWorld())) {
            placeholders.put("%distance%", Math.round(detective.getLocation().distance(target)) + "m");
        } else {
            placeholders.put("%distance%", target.getWorld().getName());
        }
    }

    protected @NotNull InvestigationStepsConfig stepsConfig() {
        return plugin.getInvestigationStepsConfig();
    }
}
