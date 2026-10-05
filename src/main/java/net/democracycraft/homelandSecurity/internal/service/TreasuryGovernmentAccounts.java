package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.treasury.api.TreasuryApi;
import net.democracycraft.treasury.model.economy.Account;
import net.democracycraft.treasury.model.economy.AccountType;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Reaches Treasury, and finds the account a government-account flag names.
 * <p>
 * Shared by what pays out of a government and what pays into one, so police pay and fines can never
 * disagree about which account a jail's flag means, or about when Treasury counts as there. Only
 * reached from classes constructed when Treasury is enabled, which is what lets it name Treasury's
 * types.
 */
final class TreasuryGovernmentAccounts {

    private TreasuryGovernmentAccounts() {
    }

    /**
     * Treasury's registered service, or null when the plugin is absent.
     * <p>
     * Looked up per call rather than cached at boot: Treasury registers while the server is still
     * enabling, and a service resolved once at startup would be null for the rest of the session.
     *
     * @param plugin the plugin asking, for its server
     * @return the service, or null
     */
    static @Nullable TreasuryApi treasury(@NotNull Plugin plugin) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Treasury")) {
            return null;
        }
        return Optional.ofNullable(plugin.getServer().getServicesManager()
                        .getRegistration(TreasuryApi.class))
                .map(RegisteredServiceProvider::getProvider)
                .orElse(null);
    }

    /**
     * The treasury account a region's flag names, or null when it names nothing that exists.
     *
     * <h2>Two ways to name a government, because there are two kinds</h2>
     * A whole number is an account id, taken straight to the account. This is the form to use for a
     * government that is not a player: its account exists without any real owner behind it, so
     * there is no owner UUID to look it up by.
     * <p>
     * A UUID is instead the <em>owner</em> of a government account, for the legacy entities that
     * are real accounts owning both a personal and a government balance. Those resolve
     * GOVERNMENT-only and never fall back to personal, so money moves through the treasury rather
     * than the balance of whoever holds the office.
     *
     * @param treasury   Treasury's service
     * @param government the flag's value
     * @param logger     where to say that the value is neither form
     * @param topic      the log topic, naming what is being paid
     * @return the account, or null
     */
    static @Nullable Account find(
            @NotNull TreasuryApi treasury,
            @NotNull String government,
            @NotNull ComponentLogger logger,
            @NotNull String topic) {
        try {
            return treasury.getAccountById(Integer.parseInt(government));
        } catch (NumberFormatException notAnAccountId) {
            // Not an id, so it should be an owner UUID.
        }

        UUID owner;
        try {
            owner = UUID.fromString(government);
        } catch (IllegalArgumentException notAUuid) {
            StyledLog.warn(logger, topic,
                    "A region names its government as '" + government + "', which is neither a "
                            + "Treasury account id nor a UUID. Set the government-account flag to one of those.");
            return null;
        }

        List<Account> accounts = treasury.getAccountsByTypeAndOwner(AccountType.GOVERNMENT, owner);

        return accounts == null ? null : accounts.stream().findFirst().orElse(null);
    }
}
