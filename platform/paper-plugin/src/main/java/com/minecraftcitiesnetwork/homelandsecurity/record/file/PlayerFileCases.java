package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

/**
 * The cases on a player's file: how many name them in each role, and the role filter the list
 * offers. The cases themselves come from {@link CaseFind#involving}.
 */
public final class PlayerFileCases {

    private PlayerFileCases() {
    }

    /** How many cases name the player in {@code role}. */
    public static int count(@NotNull List<? extends CaseFind.Entry<?>> entries, @NotNull CaseRole role) {
        int count = 0;
        for (CaseFind.Entry<?> entry : entries) {
            if (entry.roles().contains(role)) {
                count++;
            }
        }
        return count;
    }

    /**
     * The query for the list, in the order the cases were gathered.
     *
     * @param find text to find in a row, ignoring case; blank finds every case
     * @param role the one role to keep
     * @param page the page, from 1
     */
    public static <T> @NotNull ListQuery<CaseFind.Entry<T>> query(@NotNull String find, @NotNull CaseRole role,
                                                                  int page) {
        return new ListQuery<>(find, List.of(inRole(role)), ListQuery.keepOrder(), page);
    }

    /** {@link #query(String, CaseRole, int)}, keeping every role. */
    public static <T> @NotNull ListQuery<CaseFind.Entry<T>> query(@NotNull String find, int page) {
        return new ListQuery<>(find, List.of(), ListQuery.keepOrder(), page);
    }

    /** Keeps the cases that name the player in {@code role}. */
    public static <T> @NotNull Predicate<CaseFind.Entry<T>> inRole(@NotNull CaseRole role) {
        return entry -> entry.roles().contains(role);
    }
}
