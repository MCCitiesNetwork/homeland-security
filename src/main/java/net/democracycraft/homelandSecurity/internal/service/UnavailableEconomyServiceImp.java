package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.EconomyService;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * {@link EconomyService} used when no economy is installed.
 * <p>
 * Refuses every charge rather than waving it through: a server without an economy must not end up
 * giving away whatever the charge was paying for.
 */
public class UnavailableEconomyServiceImp implements EconomyService {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public @NotNull CompletableFuture<ChargeResult> charge(@NotNull OfflinePlayer payer, double amount) {
        return CompletableFuture.completedFuture(ChargeResult.UNAVAILABLE);
    }
}
