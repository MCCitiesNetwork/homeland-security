package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.OutstandingDebtsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The Outstanding Debts list keeps its copy of the debts across page turns, and reads them again
 * when it is shown again, so a debt paid or forgiven since leaves it.
 */
class OutstandingDebtsMenuTest {

    private static final FineDebt KEPT = FineDebt.levied(UUID.randomUUID(), "gov-kept", null, "Theft",
            12_345L, 1_700_000_000_000L);
    private static final FineDebt PAID = FineDebt.levied(UUID.randomUUID(), "gov-paid", null, "Arson",
            67_890L, 1_710_000_000_000L);

    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    private final FineDebts debts = mock(FineDebts.class);
    private final Player viewer = mock(Player.class);

    @BeforeEach
    void setUp() {
        when(plugin.getDialogStyle()).thenReturn(DialogStyles.style());
        when(plugin.getOutstandingDebtsMenuConfig()).thenReturn(mock(OutstandingDebtsMenuSettings.class));
        List<FineDebt> before = List.of(KEPT, PAID);
        List<FineDebt> after = List.of(KEPT);
        when(debts.allOutstandingDebts()).thenReturn(before).thenReturn(after);
    }

    @Test
    @DisplayName("a page turn keeps the debts as the list opened with them")
    void pageTurnKeepsTheCopy() {
        OutstandingDebtsMenu first = OutstandingDebtsMenu.first(plugin, viewer, debts);

        OutstandingDebtsMenu second = (OutstandingDebtsMenu) first.at(ListView.FIRST.atPage(2));

        assertThat(second.items()).containsExactly(KEPT, PAID);
    }

    @Test
    @DisplayName("shown again, the list reads the debts again and a paid one is gone")
    void reopenReadsTheDebtsAgain() {
        OutstandingDebtsMenu first = OutstandingDebtsMenu.first(plugin, viewer, debts);

        OutstandingDebtsMenu again = (OutstandingDebtsMenu) first.reopen();

        assertThat(first.items()).containsExactly(KEPT, PAID);
        assertThat(again.items()).containsExactly(KEPT);
    }
}
