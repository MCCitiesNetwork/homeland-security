package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/**
 * The Outstanding Debts list keeps its copy of the debts across page turns, and reads them again
 * when it is shown again, so a debt paid or forgiven since leaves it.
 */
class OutstandingDebtsMenuTest {

    private static final FineDebt KEPT = FineDebt.levied(UUID.randomUUID(), "gov-kept", UUID.randomUUID(), "Theft",
            12_345L, 1_700_000_000_000L);
    private static final FineDebt PAID = FineDebt.levied(UUID.randomUUID(), "gov-paid", UUID.randomUUID(), "Arson",
            67_890L, 1_710_000_000_000L);

    private final HomelandSecurity plugin = Plugins.mock();
    private final FineDebts debts = Mockito.mock(FineDebts.class);
    private final Player viewer = Mockito.mock(Player.class);

    @BeforeEach
    void setUp() {
        Mockito.when(plugin.dialogStyle()).thenReturn(DialogStyles.style());
        Mockito.when(plugin.outstandingDebtsMenuConfig()).thenReturn(Mockito.mock(OutstandingDebtsMenuSettings.class));
        List<FineDebt> before = List.of(KEPT, PAID);
        List<FineDebt> after = List.of(KEPT);
        Mockito.when(debts.allOutstandingDebts()).thenReturn(before).thenReturn(after);
    }

    @Test
    @DisplayName("a page turn keeps the debts as the list opened with them")
    void pageTurnKeepsTheCopy() {
        OutstandingDebtsMenu first = OutstandingDebtsMenu.first(plugin, viewer, debts);

        OutstandingDebtsMenu second = (OutstandingDebtsMenu) first.at(ListView.FIRST.atPage(2));

        Assertions.assertThat(second.items()).containsExactly(KEPT, PAID);
    }

    @Test
    @DisplayName("shown again, the list reads the debts again and a paid one is gone")
    void reopenReadsTheDebtsAgain() {
        OutstandingDebtsMenu first = OutstandingDebtsMenu.first(plugin, viewer, debts);

        OutstandingDebtsMenu again = (OutstandingDebtsMenu) first.reopen();

        Assertions.assertThat(first.items()).containsExactly(KEPT, PAID);
        Assertions.assertThat(again.items()).containsExactly(KEPT);
    }
}
