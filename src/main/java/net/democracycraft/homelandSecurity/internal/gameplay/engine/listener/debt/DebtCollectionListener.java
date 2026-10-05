package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.debt;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Collects unpaid fines when a debtor logs in.
 * <p>
 * Only online debtors are collected from on the timer, so money that reached somebody while they
 * were offline - or while the plugin was not running - would otherwise wait for the first timer run
 * after they join, and could be spent before it.
 */
public final class DebtCollectionListener implements Listener {

    private final @NotNull Supplier<FineDebts> fineDebts;

    public DebtCollectionListener(@NotNull Supplier<FineDebts> fineDebts) {
        this.fineDebts = Objects.requireNonNull(fineDebts, "fineDebts");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        FineDebts debts;
        try {
            debts = fineDebts.get();
        } catch (IllegalStateException notReady) {
            return;
        }
        // Returns at once for somebody who owes nothing.
        debts.collect(event.getPlayer().getUniqueId());
    }
}
