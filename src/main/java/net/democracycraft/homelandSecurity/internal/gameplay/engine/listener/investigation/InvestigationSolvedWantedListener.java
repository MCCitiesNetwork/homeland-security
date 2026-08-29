package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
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

        int award = wantedAwardPerSolvedCase();
        if (award <= 0) {
            return;
        }

        Investigation<?, ?> investigation = event.getInvestigation();
        UUID investigationId = investigation.getUniqueIdentifier();

        for (Perpetrator perpetrator : investigation.getPerpetrators()) {
            awardWantedLevel(perpetrator.getUniqueIdentifier(), investigationId, award);
        }
    }

    private void awardWantedLevel(@NotNull UUID perpetratorId, @NotNull UUID investigationId, int award) {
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

                    record.recordWantedLevelChange(SOLVED_ACTOR, "Perpetrator in solved investigation", investigationId, award);

                    recordManager.saveCriminalRecord(record)
                            .exceptionally(ex -> {
                                plugin.getComponentLogger().error(wantedLog("Failed to persist wanted award for "
                                        + perpetratorId + ": " + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });

                    plugin.getComponentLogger().info(Component.text()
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
                    plugin.getComponentLogger().error(wantedLog("Failed to load criminal record of perpetrator "
                            + perpetratorId + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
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
