package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import io.paradaux.treasury.model.economy.TransferRequest;
import io.paradaux.treasury.utils.Idempotency;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineCollectionService;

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
    private static final @NotNull String PLUGIN_SYSTEM = "homelandsecurity";

    private static final @NotNull String LOG_TOPIC = "Fines";

    /** How long a government's display name is kept before Treasury is asked again. */
    private static final long NAME_LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(10);

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Executor treasuryWork;

    /** Display names read from Treasury, by government, so a list of debts asks once per government. */
    private final @NotNull Map<String, CachedName> names = new ConcurrentHashMap<>();

    private record CachedName(@NotNull Optional<String> name, long readAtNanos) {
    }

    /** Governments whose name Treasury failed to read, warned about once until it next reads. */
    private final @NotNull Set<String> unreadableNames = ConcurrentHashMap.newKeySet();

    /**
     * @param plugin       the plugin, for its server and logger
     * @param treasuryWork where Treasury's blocking calls run
     */
    public TreasuryFineCollection(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Executor treasuryWork) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.treasuryWork = Objects.requireNonNull(treasuryWork, "treasuryWork");
    }

    @Override
    public boolean isAvailable() {
        return treasury().isPresent();
    }

    @Override
    public @NotNull CompletableFuture<Long> amountToTake(@NotNull UUID payer, long upToCents) {
        return treasury()
                .filter(_ -> upToCents > 0)
                .map(treasury -> CompletableFuture.supplyAsync(() -> {
                    try {
                        Account personal = treasury.resolveOrCreatePersonal(payer);
                        BigDecimal balance = treasury.getBalanceByAccountId(personal.getAccountId());
                        return balance == null ? 0L : Math.min(Cents.floorOf(balance), upToCents);
                    } catch (Exception unreadable) {
                        StyledLog.debug(logger, LOG_TOPIC,
                                "Could not read the balance of " + payer, unreadable);
                        return 0L;
                    }
                }, treasuryWork))
                .orElseGet(() -> CompletableFuture.completedFuture(0L));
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

        return treasury()
                .map(treasury -> CompletableFuture.supplyAsync(
                        () -> move(treasury, payer, government, cents, ledgerMessage, attemptKey), treasuryWork))
                .orElseGet(() -> CompletableFuture.completedFuture(Result.UNAVAILABLE));
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> displayName(@NotNull String government) {
        // Not installed, or not registered yet: no name, the same as a screen gets without
        // Treasury. A screen opened later asks again.
        return treasury()
                .map(treasury -> displayNameFrom(treasury, government))
                .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()));
    }

    private @NotNull CompletableFuture<Optional<String>> displayNameFrom(
            @NotNull TreasuryApi treasury, @NotNull String government) {
        CachedName cached = names.get(government);
        if (cached != null && System.nanoTime() - cached.readAtNanos() < NAME_LIFETIME_NANOS) {
            return CompletableFuture.completedFuture(cached.name());
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                Optional<Account> account = TreasuryGovernmentAccounts.find(treasury, government, logger, LOG_TOPIC);
                unreadableNames.remove(government);
                // A government with no account or no name is remembered as such for as long as a
                // name would be, so a screen does not ask Treasury again on every open.
                Optional<String> known = account
                        .map(Account::getDisplayName)
                        .filter(name -> !name.isBlank())
                        .map(String::trim);
                names.put(government, new CachedName(known, System.nanoTime()));
                return known;
            } catch (Exception unreadable) {
                // Said here, since a screen that asked only leaves the name out. Failed, not empty: a
                // screen keeps an empty as "no name" and would not ask again.
                if (unreadableNames.add(government)) {
                    StyledLog.warn(logger, LOG_TOPIC,
                            "Treasury could not read the name of government " + government
                                    + ". It shows as unnamed until Treasury answers.", unreadable);
                }
                throw new CompletionException(unreadable);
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
            Optional<Account> found = TreasuryGovernmentAccounts.find(treasury, government, logger, LOG_TOPIC);
            if (found.isEmpty()) {
                return Result.NO_GOVERNMENT;
            }
            Account owed = found.orElseThrow();

            personal = treasury.resolveOrCreatePersonal(payer);

            treasury.transfer(new TransferRequest(
                    personal.getAccountId(),
                    owed.getAccountId(),
                    amount,
                    LedgerMessages.fit(ledgerMessage),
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
            if (personal != null && spentSinceRead(treasury, personal, amount)) {
                return Result.NOTHING_TO_TAKE;
            }
            StyledLog.warnExpected(logger, LOG_TOPIC, "Treasury refused collecting a fine of " + amount + " from " + payer, refused);
            return Result.REFUSED;
        }
    }

    private static boolean spentSinceRead(
            @NotNull TreasuryApi treasury,
            @NotNull Account personal,
            @NotNull BigDecimal amount) {
        try {
            return !treasury.hasFunds(personal.getAccountId(), amount);
        } catch (Exception unreadable) {
            return false;
        }
    }

    /** Treasury's registered service, or empty when the plugin is absent. */
    private @NotNull Optional<TreasuryApi> treasury() {
        return TreasuryGovernmentAccounts.treasury(plugin);
    }
}
