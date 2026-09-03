package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.progress;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.step.DetectiveStepChangedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Tells a detective, once, when their step changes.
 * <p>
 * The step action bar refreshes several times a second and narrates the case continuously - the
 * current step, the distance to it, the clues recovered so far. What it cannot do is get noticed
 * when it changes: it simply starts saying something else. Chat used to announce progress instead,
 * once per award, which meant a scene with ten clues produced ten lines that told a detective
 * nothing they could act on while the one moment that mattered went by in silence.
 * <p>
 * This is the other half of that trade. Progress is left to the bar, and the transition gets a
 * single line and a sound - the sound being what actually makes someone look up.
 * <p>
 * {@link DetectiveStepChangedEvent} was already fired for this and had no listener.
 */
public class DetectiveStepChangeListener implements Listener {

    private final HomelandSecurity plugin;

    public DetectiveStepChangeListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onStepChanged(@NotNull DetectiveStepChangedEvent event) {
        // The first resolution has no previous step: the detective is being told where to start,
        // not that anything moved, and the action bar appears at the same moment anyway.
        if (event.getPreviousStep().isEmpty()) {
            return;
        }

        InvestigationStep<?> current = event.getCurrentStep().orElse(null);

        plugin.getDetectiveNotificationService().notifyStepChanged(
                event.getDetective().getUniqueId(),
                event.getInvestigation(),
                current == null ? null : current.getStepKey(),
                nameOf(current),
                nameOf(event.getPreviousStep().orElse(null))
        );
    }

    private @Nullable Component nameOf(@Nullable InvestigationStep<?> step) {
        return step == null ? null : step.getName();
    }
}
