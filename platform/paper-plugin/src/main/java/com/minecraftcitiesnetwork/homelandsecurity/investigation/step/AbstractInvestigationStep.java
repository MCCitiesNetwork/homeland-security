package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.StepInfo;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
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

    protected final @NotNull Supplier<InvestigationProgressManager> investigationProgressManager;
    protected final @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations;
    protected final @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper;
    protected final @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig;
    private final @NotNull String stepKey;
    private final int order;
    private final int totalSteps;
    private final @NotNull NamespacedKey namespacedKey;

    protected AbstractInvestigationStep(
            @NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig,
            @NotNull String stepKey,
            int order,
            int totalSteps
    ) {
        this.investigationProgressManager = investigationProgressManager;
        this.investigationScannerLocations = investigationScannerLocations;
        this.investigationAccessHelper = investigationAccessHelper;
        this.investigationStepsConfig = investigationStepsConfig;
        this.stepKey = Objects.requireNonNull(stepKey, "stepKey");
        this.order = order;
        this.totalSteps = totalSteps;
        // NamespacedKey lowercases its key; underscores keep it valid for a dashed step key.
        this.namespacedKey = HomelandSecurityNamespacedKey.of("step_" + stepKey.replace('-', '_'));
    }

    @Override
    public @NotNull String stepKey() {
        return stepKey;
    }

    @Override
    public int order() {
        return order;
    }

    @Override
    public int totalSteps() {
        return totalSteps;
    }

    @Override
    public @NotNull NamespacedKey namespaceKey() {
        return namespacedKey;
    }

    @Override
    public @NotNull Component name() {
        return stepsConfig().getStepName(stepKey, sequencePlaceholders());
    }

    @Override
    public @NotNull Component description() {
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
                PlainTextComponentSerializer.plainText().serialize(investigation.title()));
        placeholders.put("%step_name%",
                PlainTextComponentSerializer.plainText().serialize(name()));
        return placeholders;
    }

    /**
     * The placeholders known without an investigation, safe for {@link #name()} itself.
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
     * @param target       the target
     */
    protected static void putLocationPlaceholders(
            @NotNull Map<String, String> placeholders,
            @NotNull Player detective,
            @NotNull Location target
    ) {
        if (target.getWorld() == null) {
            putUnknownLocationPlaceholders(placeholders);
            return;
        }

        placeholders.put("%location%",
                target.getBlockX() + ", " + target.getBlockY() + ", " + target.getBlockZ());

        if (detective.getWorld().equals(target.getWorld())) {
            placeholders.put("%distance%", Math.round(Positions.of(detective).distance(target)) + "m");
        } else {
            placeholders.put("%distance%", target.getWorld().getName());
        }
    }

    /** Adds {@code %location%} and {@code %distance%} for a step with no target: they render as unknown. */
    protected static void putUnknownLocationPlaceholders(@NotNull Map<String, String> placeholders) {
        placeholders.put("%location%", "unknown");
        placeholders.put("%distance%", "?");
    }

    protected @NotNull InvestigationStepsConfig stepsConfig() {
        return investigationStepsConfig.get();
    }
}
