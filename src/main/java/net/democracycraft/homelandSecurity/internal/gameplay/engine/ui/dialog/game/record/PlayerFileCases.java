package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseFind;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
     * @param role the one role to keep, or null for every role
     * @param page the page, from 1
     */
    public static <T> @NotNull ListQuery<CaseFind.Entry<T>> query(@NotNull String find, @Nullable CaseRole role,
                                                                  int page) {
        List<Predicate<CaseFind.Entry<T>>> filters = role == null ? List.of() : List.of(inRole(role));
        return new ListQuery<>(find, filters, ListQuery.keepOrder(), page);
    }

    /** Keeps the cases that name the player in {@code role}. */
    public static <T> @NotNull Predicate<CaseFind.Entry<T>> inRole(@NotNull CaseRole role) {
        return entry -> entry.roles().contains(role);
    }
}
