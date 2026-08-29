package net.democracycraft.homelandSecurity.api.gameplay.engine.events.progress;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a detective's progress on an investigation crosses a section threshold,
 * unlocking that section for them.
 * <p>
 * Fired once per newly unlocked section: a single progress award that crosses several thresholds
 * at once produces one event per section. Sections whose threshold is zero are considered available
 * from the start and never fire this event.
 */
public class DetectiveUnlockedSectionEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Investigation<?, ?> investigation;
    private final InvestigationSection section;
    private final int progress;

    /**
     * Creates a new DetectiveUnlockedSectionEvent.
     *
     * @param detective     the detective who unlocked the section
     * @param investigation the investigation the section belongs to
     * @param section       the section that was unlocked
     * @param progress      the detective's progress after the award that unlocked it
     */
    public DetectiveUnlockedSectionEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationSection section,
            int progress
    ) {
        super(detective);
        this.investigation = investigation;
        this.section = section;
        this.progress = progress;
    }

    /**
     * Gets the detective who unlocked the section.
     *
     * @return the detective player
     */
    public @NotNull Player getDetective() {
        return player;
    }

    /**
     * Gets the investigation the section belongs to.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    /**
     * Gets the section that was unlocked.
     *
     * @return the unlocked section
     */
    public @NotNull InvestigationSection getSection() {
        return section;
    }

    /**
     * Gets the detective's progress after the award that unlocked the section.
     *
     * @return the progress total at the moment of the unlock
     */
    public int getProgress() {
        return progress;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}