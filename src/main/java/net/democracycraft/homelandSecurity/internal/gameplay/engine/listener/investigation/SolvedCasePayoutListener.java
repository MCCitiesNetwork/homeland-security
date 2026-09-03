package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Pays the detectives of a case that closes as solved.
 * <p>
 * On the status change rather than at the button that pressed it, so a case solved by an admin
 * command pays the same as one solved from the case screen - there is one transition and it is
 * worth the same however it was reached.
 * <p>
 * MONITOR, because this only observes: by the time it runs the case is solved and nothing here can
 * or should change that.
 */
public class SolvedCasePayoutListener implements Listener {

    private final HomelandSecurity plugin;

    public SolvedCasePayoutListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        // Solved only. A case going cold was given up on, and one reopened for review has already
        // been paid for; paying on every arrival at SOLVED would pay twice for the same work.
        if (event.getNewStatus() != InvestigationStatus.SOLVED
                || event.getOldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        plugin.getPolicePayouts().forSolvedCase(event.getInvestigation());
    }
}
