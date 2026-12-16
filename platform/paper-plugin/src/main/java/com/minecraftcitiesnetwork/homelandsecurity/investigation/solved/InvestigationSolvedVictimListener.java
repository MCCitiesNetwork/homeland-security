package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.VictimNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Tells a victim when the case into their own death is solved.
 * <p>
 * Everything else the plugin says is addressed to whoever is doing the police work. The victim -
 * the one person the case is actually about - heard nothing: it opened, ran and closed without
 * them. This is the one line that closes that loop.
 * <p>
 * Runs on the same event and with the same guard as {@link InvestigationSolvedWantedListener}, so a
 * case that is reopened and solved again does not tell them twice.
 */
public final class InvestigationSolvedVictimListener implements Listener {

    private final @NotNull Supplier<VictimNotificationService> victimNotificationService;

    public InvestigationSolvedVictimListener(@NotNull Supplier<VictimNotificationService> victimNotificationService) {
        this.victimNotificationService = victimNotificationService;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.newStatus() != InvestigationStatus.SOLVED
                || event.oldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        Investigation<?, ?> investigation = event.investigation();
        if (!(investigation instanceof MurderInvestigation murderInvestigation)) {
            return;
        }

        // A victim can be a tameable animal, whose identifier belongs to an entity rather than an
        // account. Only a player corpse has somebody to tell. Held as a wildcard because the
        // declared Corpse<EntityCorpseDto> cannot be narrowed to PlayerCorpse's own type argument.
        Corpse<?> corpse = murderInvestigation.victim().corpse();
        if (!(corpse instanceof PlayerCorpse)) {
            return;
        }

        List<String> perpetratorNames = new ArrayList<>();
        for (Perpetrator perpetrator : investigation.perpetrators()) {
            perpetratorNames.add(PlayerNames.displayName(perpetrator.uniqueIdentifier()));
        }

        victimNotificationService.get().notifyCaseSolved(
                murderInvestigation.victim().uniqueIdentifier(),
                investigation,
                perpetratorNames
        );
    }
}
