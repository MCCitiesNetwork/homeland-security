package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.util.Identified;
import org.jetbrains.annotations.NotNull;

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

    private static final @NotNull Comparator<FineDebt> OLDEST_FIRST = Comparator
            .comparingLong(FineDebt::leviedAtEpochMs)
            .thenComparing(FineDebt::debtUuid);

    /** The orders the list can be shown in. */
    public enum Sort implements Identified {
        /** Most still owed first. */
        LARGEST("largest", Comparator.comparingLong(FineDebt::remainingCents).reversed().thenComparing(OLDEST_FIRST)),
        /** Levied longest ago first. */
        OLDEST("oldest", OLDEST_FIRST),
        /** Debts with a collection sent and not yet confirmed first, then oldest first. */
        IN_PROGRESS("in-progress", Comparator.comparing((FineDebt debt) -> debt.pendingAttemptCents().isEmpty())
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
        public static @NotNull Optional<Sort> fromId(@NotNull String id) {
            return Identified.byId(Sort.class, id);
        }
    }

    private OutstandingDebtsQuery() {
    }

    /**
     * The query for the list.
     *
     * @param find       a debtor's name, or part of one; blank finds everyone
     * @param government the one government to keep, as the jail region's flag names it
     * @param sort       the order
     * @param page       the page, from 1
     */
    public static @NotNull ListQuery<FineDebt> of(
            @NotNull String find, @NotNull String government, @NotNull Sort sort, int page) {
        return new ListQuery<>(find, List.of(owedTo(government)), sort.order(), page);
    }

    /** {@link #of(String, String, Sort, int)}, keeping every government. */
    public static @NotNull ListQuery<FineDebt> of(@NotNull String find, @NotNull Sort sort, int page) {
        return new ListQuery<>(find, List.of(), sort.order(), page);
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

        /** What the debts matching the find still owe to {@code government}. */
        public long owed(@NotNull String government) {
            return owedByGovernment.getOrDefault(government, 0L);
        }

        /** What the debts matching the find still owe to every government together. */
        public long owedAll() {
            return owedByGovernment.values().stream().mapToLong(Long::longValue).sum();
        }

        /** The government to keep: the one chosen, unless no debt is owed to it any more. */
        public @NotNull Optional<String> kept(@NotNull String chosen) {
            return Optional.of(chosen).filter(governments::contains);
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
