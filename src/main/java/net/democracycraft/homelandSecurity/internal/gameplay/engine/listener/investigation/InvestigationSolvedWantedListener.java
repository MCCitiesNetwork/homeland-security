package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRules;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Awards wanted levels to every perpetrator when an investigation is solved, each award a charge
 * carrying {@code sentence-minutes-per-solved-case} of jail time, or
 * {@code sentence-minutes-per-solved-pet-case} when the victim was somebody's pet.
 * <p>
 * The award goes through {@link net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord#recordWantedLevelChange},
 * the single wanted-mutation entry point (shared with the admin wanted command), so the history
 * entry and the {@code WantedLevelChangedEvent} always come from one place. The mutation runs on
 * the main thread because that event is a synchronous Bukkit event.
 * <p>
 * Awarded once per case per perpetrator: re-solving a reopened investigation is deduplicated
 * against the record's wanted history by investigation UUID.
 * <p>
 * Self-defence waives a perpetrator's award without touching anyone else's: a survivor is not
 * wanted for the death of the player who attacked them first, and a third party who opened on the
 * victim earlier in the same exchange still is.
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

        int award = wantedAwardPerSolvedCase();
        if (award <= 0) {
            return;
        }
        int sentenceMinutes = sentenceMinutesForSolvedCase(isPetCase(investigation));
        long fineCents = Cents.of(finePerSolvedCasePoint() * award);

        UUID investigationId = investigation.getUniqueIdentifier();

        // The case names itself - "Murder of Steve" - so the point reads as the crime it was given
        // for rather than as the process that filed it. Resolved now, because the reason is stored
        // and the case may be gone by the time anyone reads the record.
        String reason = wantedAwardReason(InvestigationTitles.display(investigation.getTitle()));

        for (Perpetrator perpetrator : investigation.getPerpetrators()) {
            if (wasDefending(investigation, perpetrator.getUniqueIdentifier())) {
                continue;
            }
            awardWantedLevel(perpetrator.getUniqueIdentifier(), investigationId, award, sentenceMinutes, fineCents, reason);
        }
    }

    /**
     * Whether this perpetrator's part in the death was defence - the deceased struck them first, or
     * they stepped in while the deceased was attacking somebody else. Players near an attack are
     * told they may step in without a wanted point; this is where that promise is kept.
     * <p>
     * Judged per perpetrator, never per case. The case-level self-defence flag answers for the
     * killer alone, and skipping the whole award on it - as this listener used to - let everyone
     * else's aggression ride out on the killer's verdict: A opens on B, B runs and opens on C, C
     * kills B, and A walked away unwanted because C had defended themselves. Now C's point is
     * waived and A's is not. The killer stays a perpetrator on the case either way - somebody died
     * and the case names who did it - the verdict only decides what it costs them.
     */
    private boolean wasDefending(@NotNull Investigation<?, ?> investigation, @NotNull UUID perpetratorId) {
        if (!(investigation instanceof MurderInvestigation murderInvestigation)) {
            return false;
        }
        try {
            return SelfDefenceResolver.wasDefending(
                    murderInvestigation.getFight(),
                    murderInvestigation.getVictim().getUniqueIdentifier(),
                    perpetratorId,
                    AttributionRules.from(plugin::getInvestigationLifecycleConfig));
        } catch (IllegalStateException configNotLoaded) {
            // The rule cannot be read, so nobody is judged an aggressor on a guess: the stored
            // case-level verdict is the only answer left, and it covers at least the killer.
            return murderInvestigation.isSelfDefence();
        }
    }

    private void awardWantedLevel(
            @NotNull UUID perpetratorId, @NotNull UUID investigationId, int award, int sentenceMinutes,
            long fineCents, @NotNull String reason) {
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

                    record.recordWantedLevelChange(SOLVED_ACTOR, reason, investigationId, award, null, sentenceMinutes, fineCents);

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
            return plugin.getInvestigationLifecycleConfig().wantedLevelPerSolvedCase();
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    /**
     * Whether the victim was somebody's pet. Read off the corpse, which is a {@link TameableCorpse}
     * for a pet whether the case was just opened or loaded back from the database.
     */
    private static boolean isPetCase(@NotNull Investigation<?, ?> investigation) {
        return investigation instanceof MurderInvestigation murderInvestigation
                && murderInvestigation.getCorpse() instanceof TameableCorpse;
    }

    private int sentenceMinutesForSolvedCase(boolean petVictim) {
        try {
            return plugin.getInvestigationLifecycleConfig().sentenceMinutesForSolvedCase(petVictim);
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    private double finePerSolvedCasePoint() {
        try {
            return plugin.getInvestigationLifecycleConfig().finePerSolvedCasePoint();
        } catch (IllegalStateException notLoaded) {
            return 0.0D;
        }
    }

    private static @NotNull Component wantedLog(@NotNull String message, @NotNull NamedTextColor color) {
        return Component.text()
                .append(Component.text("[Wanted] ", NamedTextColor.GOLD))
                .append(Component.text(message, color))
                .build();
    }
}
