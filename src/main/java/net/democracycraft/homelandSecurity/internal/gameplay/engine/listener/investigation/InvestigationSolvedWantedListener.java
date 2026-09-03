package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Awards wanted levels to every perpetrator when an investigation is solved.
 * <p>
 * The award goes through {@link net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord#recordWantedLevelChange},
 * the single wanted-mutation entry point (shared with the admin wanted command), so the history
 * entry and the {@code WantedLevelChangedEvent} always come from one place. The mutation runs on
 * the main thread because that event is a synchronous Bukkit event.
 * <p>
 * Awarded once per case per perpetrator: re-solving a reopened investigation is deduplicated
 * against the record's wanted history by investigation UUID.
 * <p>
 * A murder the fight data reads as self-defence awards nothing: the survivor is not wanted for the
 * death of the player who attacked them first.
 */
public class InvestigationSolvedWantedListener implements Listener {

    private static final String SOLVED_ACTOR = "system:case-solved";

    private final @NotNull HomelandSecurity plugin;

    public InvestigationSolvedWantedListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.getNewStatus() != InvestigationStatus.SOLVED
                || event.getOldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        Investigation<?, ?> investigation = event.getInvestigation();

        // Killing the person who started the fight is still worth a case - somebody died and the
        // police still have to work out who and why - but it is not a crime the killer is wanted
        // for. Solving one used to hand the survivor a wanted level for defending themselves.
        if (investigation instanceof MurderInvestigation murderInvestigation
                && murderInvestigation.isSelfDefence()) {
            return;
        }

        int award = wantedAwardPerSolvedCase();
        if (award <= 0) {
            return;
        }

        UUID investigationId = investigation.getUniqueIdentifier();

        // The case names itself - "Murder of Steve" - so the point reads as the crime it was given
        // for rather than as the process that filed it. Resolved now, because the reason is stored
        // and the case may be gone by the time anyone reads the record.
        String reason = wantedAwardReason(InvestigationTitles.display(investigation.getTitle()));

        for (Perpetrator perpetrator : investigation.getPerpetrators()) {
            awardWantedLevel(perpetrator.getUniqueIdentifier(), investigationId, award, reason);
        }
    }

    private void awardWantedLevel(
            @NotNull UUID perpetratorId, @NotNull UUID investigationId, int award, @NotNull String reason) {
        PlayerRecordManager recordManager;
        try {
            recordManager = plugin.getPlayerRecordManager();
        } catch (IllegalStateException notReady) {
            // Persistence disabled or not initialized yet; no criminal records exist to award onto.
            return;
        }

        recordManager
                .getOrCreateCriminalRecord(perpetratorId)
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    boolean alreadyAwarded = record.getWantedLevelHistory().stream()
                            .anyMatch(entry -> investigationId.equals(entry.investigationUniqueIdentifier()));
                    if (alreadyAwarded) {
                        return;
                    }

                    record.recordWantedLevelChange(SOLVED_ACTOR, reason, investigationId, award);

                    recordManager.saveCriminalRecord(record)
                            .exceptionally(ex -> {
                                StyledLog.error(plugin.getComponentLogger(), wantedLog("Failed to persist wanted award for "
                                        + perpetratorId + ": " + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });

                    StyledLog.info(plugin.getComponentLogger(), Component.text()
                            .append(Component.text("[Wanted] ", NamedTextColor.GOLD))
                            .append(Component.text("Awarded ", NamedTextColor.GRAY))
                            .append(Component.text(award, NamedTextColor.YELLOW))
                            .append(Component.text(" wanted level(s) to perpetrator ", NamedTextColor.GRAY))
                            .append(Component.text(perpetratorId.toString(), NamedTextColor.YELLOW))
                            .append(Component.text(" for solved investigation ", NamedTextColor.GRAY))
                            .append(Component.text(investigationId.toString(), NamedTextColor.YELLOW))
                            .build());
                }))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), wantedLog("Failed to load criminal record of perpetrator "
                            + perpetratorId + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    private @NotNull String wantedAwardReason(@NotNull String caseName) {
        try {
            return plugin.getInvestigationLifecycleConfig().getWantedAwardReason(caseName);
        } catch (IllegalStateException notLoaded) {
            return caseName;
        }
    }

    private int wantedAwardPerSolvedCase() {
        try {
            return plugin.getInvestigationLifecycleConfig().getWantedLevelPerSolvedCase();
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    private static @NotNull Component wantedLog(@NotNull String message, @NotNull NamedTextColor color) {
        return Component.text()
                .append(Component.text("[Wanted] ", NamedTextColor.GOLD))
                .append(Component.text(message, color))
                .build();
    }
}
