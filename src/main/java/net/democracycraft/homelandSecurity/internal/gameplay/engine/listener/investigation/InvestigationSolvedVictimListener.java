package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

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
public class InvestigationSolvedVictimListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public InvestigationSolvedVictimListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.getNewStatus() != InvestigationStatus.SOLVED
                || event.getOldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        Investigation<?, ?> investigation = event.getInvestigation();
        if (!(investigation instanceof MurderInvestigation murderInvestigation)) {
            return;
        }

        // A victim can be a tameable animal, whose identifier belongs to an entity rather than an
        // account. Only a player corpse has somebody to tell. Held as a wildcard because the
        // declared Corpse<EntityCorpseDto> cannot be narrowed to PlayerCorpse's own type argument.
        Corpse<?> corpse = murderInvestigation.getVictim().getCorpse();
        if (!(corpse instanceof PlayerCorpse)) {
            return;
        }

        List<String> perpetratorNames = new ArrayList<>();
        for (Perpetrator perpetrator : investigation.getPerpetrators()) {
            perpetratorNames.add(PlayerNames.displayName(perpetrator.getUniqueIdentifier()));
        }

        plugin.getVictimNotificationService().notifyCaseSolved(
                murderInvestigation.getVictim().getUniqueIdentifier(),
                investigation,
                perpetratorNames
        );
    }
}
