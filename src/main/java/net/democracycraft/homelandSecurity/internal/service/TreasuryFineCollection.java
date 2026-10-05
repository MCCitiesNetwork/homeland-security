package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.treasury.api.TreasuryApi;
import net.democracycraft.treasury.model.economy.Account;
import net.democracycraft.treasury.model.economy.TransferRequest;
import net.democracycraft.treasury.utils.Idempotency;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Collects fines through Treasury.
 * <p>
 * The paying side is always the player's PERSONAL account, created if they have none, and the
 * receiving side is the government account the jail's flag names, found the same way police pay
 * finds the account it draws on.
 *
 * <h2>Off the main thread</h2>
 * Treasury performs I/O on every call, so all of it runs on the executor handed in: one the plugin
 * owns and shuts down on disable, never the JVM's common pool, so shutdown can wait for a transfer
 * in flight. Nothing here touches Bukkit state; the caller hops back to the main thread.
 */
public class TreasuryFineCollection implements FineCollectionService {

    /** Names this plugin in the ledger entry, so a fine is attributable to the police system. */
    private static final String PLUGIN_SYSTEM = "homelandsecurity";

    private static final String LOG_TOPIC = "Fines";

    private final @NotNull Plugin plugin;
    private final @NotNull Executor treasuryWork;

    /**
     * @param plugin       the plugin, for its server and logger
     * @param treasuryWork where Treasury's blocking calls run
     */
    public TreasuryFineCollection(@NotNull Plugin plugin, @NotNull Executor treasuryWork) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.treasuryWork = Objects.requireNonNull(treasuryWork, "treasuryWork");
    }

    @Override
    public boolean isAvailable() {
        return treasury() != null;
    }

    @Override
    public @NotNull CompletableFuture<Long> amountToTake(@NotNull UUID payer, long upToCents) {
        TreasuryApi treasury = treasury();
        if (treasury == null || upToCents <= 0) {
            return CompletableFuture.completedFuture(0L);
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                Account personal = treasury.resolveOrCreatePersonal(payer);
                BigDecimal balance = treasury.getBalanceByAccountId(personal.getAccountId());
                return balance == null ? 0L : Math.min(Cents.floorOf(balance), upToCents);
            } catch (Exception unreadable) {
                StyledLog.debug(plugin.getComponentLogger(), LOG_TOPIC,
                        "Could not read the balance of " + payer + ": " + unreadable.getMessage());
                return 0L;
            }
        }, treasuryWork);
    }

    @Override
    public @NotNull CompletableFuture<Result> transfer(
            @NotNull UUID payer,
            @NotNull String government,
            long cents,
            @NotNull String ledgerMessage,
            @NotNull String attemptKey) {

        if (cents <= 0) {
            return CompletableFuture.completedFuture(Result.NOTHING_TO_TAKE);
        }

        TreasuryApi treasury = treasury();
        if (treasury == null) {
            return CompletableFuture.completedFuture(Result.UNAVAILABLE);
        }

        return CompletableFuture.supplyAsync(() -> move(treasury, payer, government, cents, ledgerMessage, attemptKey),
                treasuryWork);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable String> displayName(@NotNull String government) {
        TreasuryApi treasury = treasury();
        if (treasury == null) {
            return CompletableFuture.completedFuture(null);
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                Account account = TreasuryGovernmentAccounts.find(treasury, government, plugin.getComponentLogger(), LOG_TOPIC);
                String name = account == null ? null : account.getDisplayName();
                return name == null || name.isBlank() ? null : name.trim();
            } catch (Exception unreadable) {
                return null;
            }
        }, treasuryWork);
    }

    private @NotNull Result move(
            @NotNull TreasuryApi treasury,
            @NotNull UUID payer,
            @NotNull String government,
            long cents,
            @NotNull String ledgerMessage,
            @NotNull String attemptKey) {

        Account personal = null;
        BigDecimal amount = Cents.toAmount(cents);
        try {
            // The government must already hold an account. Opening one would invent a treasury out
            // of a misconfigured flag, and fines would pile up in a balance nobody controls.
            Account owed = TreasuryGovernmentAccounts.find(treasury, government, plugin.getComponentLogger(), LOG_TOPIC);
            if (owed == null) {
                return Result.NO_GOVERNMENT;
            }

            personal = treasury.resolveOrCreatePersonal(payer);

            treasury.transfer(new TransferRequest(
                    personal.getAccountId(),
                    owed.getAccountId(),
                    amount,
                    ledgerMessage,
                    // Initiator: the police system acted, on the debtor's account. The debtor is the
                    // nearest truthful answer to "on whose behalf".
                    payer,
                    null,
                    PLUGIN_SYSTEM,
                    Idempotency.sha256(attemptKey)
            ));
            return Result.COLLECTED;
        } catch (Exception refused) {
            // The balance was read a moment ago and the player has spent it since. That is normal
            // and happens all the time, so it is not worth a warning every collection interval.
            if (spentSinceRead(treasury, personal, amount)) {
                return Result.NOTHING_TO_TAKE;
            }
            StyledLog.warn(plugin.getComponentLogger(), LOG_TOPIC,
                    "Treasury refused collecting a fine of " + amount + " from " + payer + ": " + refused.getMessage());
            return Result.REFUSED;
        }
    }

    private static boolean spentSinceRead(
            @NotNull TreasuryApi treasury,
            @Nullable Account personal,
            @NotNull BigDecimal amount) {
        if (personal == null) {
            return false;
        }
        try {
            return !treasury.hasFunds(personal.getAccountId(), amount);
        } catch (Exception unreadable) {
            return false;
        }
    }

    /** Treasury's registered service, or null when the plugin is absent. */
    private @Nullable TreasuryApi treasury() {
        return TreasuryGovernmentAccounts.treasury(plugin);
    }
}
