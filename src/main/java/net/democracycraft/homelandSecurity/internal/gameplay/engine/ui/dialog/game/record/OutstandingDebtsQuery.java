package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What the Outstanding debts list can be asked: the debtor's name to find, one government to keep,
 * and an order. And what it can be told about the debts in one pass: the governments they are owed
 * to and what the finds add up to.
 */
public final class OutstandingDebtsQuery {

    private static final Comparator<FineDebt> OLDEST_FIRST = Comparator
            .comparingLong(FineDebt::leviedAtEpochMs)
            .thenComparing(FineDebt::debtUuid);

    /** The orders the list can be shown in. */
    public enum Sort implements Identified {
        /** Most still owed first. */
        LARGEST("largest", Comparator.comparingLong(FineDebt::remainingCents).reversed().thenComparing(OLDEST_FIRST)),
        /** Levied longest ago first. */
        OLDEST("oldest", OLDEST_FIRST),
        /** Debts with a collection sent and not yet confirmed first, then oldest first. */
        IN_PROGRESS("in-progress", Comparator.comparing((FineDebt debt) -> debt.pendingAttemptCents() == null)
                .thenComparing(OLDEST_FIRST));

        private final @NotNull String id;
        private final @NotNull Comparator<FineDebt> order;

        Sort(@NotNull String id, @NotNull Comparator<FineDebt> order) {
            this.id = id;
            this.order = order;
        }

        /** The option's id in the dialog. */
        public @NotNull String id() {
            return id;
        }

        public @NotNull Comparator<FineDebt> order() {
            return order;
        }

        /** The sort with this id, or empty for any other text. */
        public static @NotNull Optional<Sort> fromId(@Nullable String id) {
            return Identified.byId(Sort.class, id);
        }
    }

    private OutstandingDebtsQuery() {
    }

    /**
     * The query for the list.
     *
     * @param find       a debtor's name, or part of one; blank finds everyone
     * @param government the one government to keep, as the jail region's flag names it, or null for all
     * @param sort       the order
     * @param page       the page, from 1
     */
    public static @NotNull ListQuery<FineDebt> of(
            @NotNull String find, @Nullable String government, @NotNull Sort sort, int page) {
        List<Predicate<FineDebt>> filters = government == null ? List.of() : List.of(owedTo(government));
        return new ListQuery<>(find, filters, sort.order(), page);
    }

    /** Keeps the debts owed to {@code government}. */
    public static @NotNull Predicate<FineDebt> owedTo(@NotNull String government) {
        return debt -> debt.government().equals(government);
    }

    /**
     * What one pass over the debts learns: every government a debt is owed to, and what the debts
     * that match the find still owe, for each government.
     *
     * @param governments       every government a debt is owed to, matching the find or not
     * @param owedByGovernment cents still owed by the debts that match the find, by government
     */
    public record Overview(@NotNull Set<String> governments, @NotNull Map<String, Long> owedByGovernment) {

        /**
         * What the debts matching the find still owe.
         *
         * @param government the one government, or null for all of them
         */
        public long owed(@Nullable String government) {
            if (government != null) {
                return owedByGovernment.getOrDefault(government, 0L);
            }
            return owedByGovernment.values().stream().mapToLong(Long::longValue).sum();
        }

        /** The government to keep: the one chosen, unless none was or no debt is owed to it any more. */
        public @NotNull Optional<String> kept(@Nullable String chosen) {
            return Optional.ofNullable(chosen).filter(governments::contains);
        }
    }

    /**
     * Reads the debts once.
     *
     * @param find       the debtor's name to find; blank finds everyone
     * @param debtorName a debtor's name, asked only while something is typed in {@code find}
     */
    public static @NotNull Overview overview(
            @NotNull Collection<FineDebt> all, @NotNull String find, @NotNull Function<UUID, String> debtorName) {
        Set<String> governments = new TreeSet<>();
        Map<String, Long> owed = new HashMap<>();
        for (FineDebt debt : all) {
            governments.add(debt.government());
            if (find.isBlank() || ListQuery.matches(find, debtorName.apply(debt.debtor()))) {
                owed.merge(debt.government(), debt.remainingCents(), Long::sum);
            }
        }
        return new Overview(governments, owed);
    }
}
