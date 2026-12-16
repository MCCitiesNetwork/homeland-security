package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PolicePayouts;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;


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
public final class SolvedCasePayoutListener implements Listener {

    private final @NotNull Supplier<PolicePayouts> policePayouts;

    public SolvedCasePayoutListener(@NotNull Supplier<PolicePayouts> policePayouts) {
        this.policePayouts = policePayouts;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        // Solved only. A case going cold was given up on, and one reopened for review has already
        // been paid for; paying on every arrival at SOLVED would pay twice for the same work.
        if (event.newStatus() != InvestigationStatus.SOLVED
                || event.oldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        policePayouts.get().forSolvedCase(event.investigation());
    }
}
