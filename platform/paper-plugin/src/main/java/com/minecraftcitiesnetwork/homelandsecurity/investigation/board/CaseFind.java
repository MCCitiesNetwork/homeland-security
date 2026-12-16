package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;

/**
 * How the case board and a player's file find cases: by reference, by the player they name, and by
 * the text the Closed list's find box matches.
 */
public final class CaseFind {

    /** Most recent death first, then by case id so the order never changes between builds. */
    private static final @NotNull Comparator<Dated<?>> NEWEST_FIRST = Comparator.<Dated<?>>comparingLong(Dated::diedAt)
            .reversed()
            .thenComparing(Dated::caseId);

    /** An item with its case's death and id read once, so a sort does not read them per comparison. */
    private record Dated<T>(@NotNull T item, long diedAt, @NotNull UUID caseId) {
    }

    /**
     * One case that names a player.
     *
     * @param item  the case
     * @param roles every role the case names the player in; never empty
     */
    public record Entry<T>(@NotNull T item, @NotNull Set<CaseRole> roles) {

        public Entry {
            roles = Set.copyOf(roles);
        }
    }

    private CaseFind() {
    }

    /**
     * The cases whose reference is {@code typed}, with or without its hyphen and in any case. A
     * prefix of at least four characters matches too, so more than one case can come back. Text too
     * short to be a reference reads no case at all.
     */
    public static <T> @NotNull List<T> byReference(@NotNull Collection<T> cases, @NotNull Function<T, UUID> caseId,
                                                   @NotNull String typed) {
        return cases.stream().filter(item -> CaseReference.matches(caseId.apply(item), typed)).toList();
    }

    /**
     * {@link #byReference}, for a find box that takes a reference or a player's name: none when
     * {@code typed} is the exact name of a player the server knows, since a name such as "Cafe" is also
     * the start of a reference. The caller reads anything but one case as a player's name.
     *
     * @param knownPlayer whether a name is a player the server knows; asked only when a case matches
     */
    public static <T> @NotNull List<T> byReferenceUnlessPlayer(@NotNull Collection<T> cases,
                                                               @NotNull Function<T, UUID> caseId,
                                                               @NotNull String typed,
                                                               @NotNull Predicate<String> knownPlayer) {
        List<T> matches = byReference(cases, caseId, typed);
        return matches.isEmpty() || !knownPlayer.test(typed) ? matches : List.of();
    }

    /**
     * {@code items} sorted most recent death first, then by case id so the order never changes between
     * builds. Each case's death is read once, not once per comparison.
     *
     * @param caseOf the case an item is about
     */
    public static <T> @NotNull List<T> newestFirst(@NotNull Collection<T> items,
                                                   @NotNull Function<T, Investigation<?, ?>> caseOf) {
        List<Dated<T>> dated = new ArrayList<>(items.size());
        for (T item : items) {
            Investigation<?, ?> investigation = caseOf.apply(item);
            dated.add(new Dated<>(item, diedAtOf(investigation), investigation.uniqueIdentifier()));
        }
        dated.sort(NEWEST_FIRST);
        List<T> sorted = new ArrayList<>(dated.size());
        dated.forEach(entry -> sorted.add(entry.item()));
        return sorted;
    }

    /** When the victim died; 0 for a case with no corpse. */
    public static long diedAtOf(@NotNull Investigation<?, ?> investigation) {
        return investigation instanceof MurderInvestigation murder
                ? murder.corpse().timeOfDeath().toEpochMilliUtc()
                : 0L;
    }

    /**
     * Every case that names a player, from the manager's per-player indexes, so the work is the
     * player's cases and not every case there is. One entry per case, with every role it names them
     * in, in the order the cases are first met: suspect, then victim, then detective.
     */
    public static @NotNull List<Entry<Investigation<?, ?>>> involving(@NotNull InvestigationManager manager,
                                                                      @NotNull UUID player) {
        return gather(
                manager.getInvestigationsByPerpetratorUniqueIdentifier(player),
                manager.getInvestigationsByVictimUniqueIdentifier(player),
                manager.getInvestigationsByDetectiveUniqueIdentifier(player),
                Investigation::uniqueIdentifier);
    }

    /**
     * Puts the three lists together, one entry per case. A list may be empty: the detective index has
     * no entry for somebody who has never held a case.
     *
     * @param key what tells two cases apart, such as the case id
     */
    public static <T, K> @NotNull List<Entry<T>> gather(
            @NotNull Collection<T> asSuspect,
            @NotNull Collection<T> asVictim,
            @NotNull Collection<T> asDetective,
            @NotNull Function<T, K> key) {
        Map<K, T> items = new LinkedHashMap<>();
        Map<K, Set<CaseRole>> roles = new LinkedHashMap<>();
        add(items, roles, asSuspect, CaseRole.SUSPECT, key);
        add(items, roles, asVictim, CaseRole.VICTIM, key);
        add(items, roles, asDetective, CaseRole.DETECTIVE, key);

        List<Entry<T>> entries = new ArrayList<>(items.size());
        items.forEach((id, item) -> entries.add(new Entry<>(item, Objects.requireNonNull(roles.get(id), "Every listed item was given a role."))));
        return List.copyOf(entries);
    }

    private static <T, K> void add(@NotNull Map<K, T> items, @NotNull Map<K, Set<CaseRole>> roles,
                                   @NotNull Collection<T> cases, @NotNull CaseRole role,
                                   @NotNull Function<T, K> key) {
        for (T item : cases) {
            K id = key.apply(item);
            items.putIfAbsent(id, item);
            roles.computeIfAbsent(id, _ -> EnumSet.noneOf(CaseRole.class)).add(role);
        }
    }

    /**
     * The text the Closed list's find box is matched against: the reference with and without its
     * hyphen, and the names of the victim, the suspects and the detectives.
     *
     * @param names a player's display name
     */
    public static @NotNull String searchText(@NotNull CaseFacts facts, @NotNull Function<UUID, String> names) {
        String reference = CaseReference.of(facts.caseId());
        StringJoiner text = new StringJoiner(" ");
        text.add(reference).add(reference.replace("-", ""));
        facts.players().forEach(player -> text.add(names.apply(player)));
        return text.toString();
    }
}
