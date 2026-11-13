package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DebtPlaceholdersTest {

    @Test
    @DisplayName("a debt gives what is left, the fine, what was paid and when it was levied")
    void aDebtGivesItsMoneyAndDate() {
        PayoutService payouts = mock(PayoutService.class);
        when(payouts.format(anyDouble())).thenAnswer(call -> "$" + call.<Double>getArgument(0));
        FineDebt debt = new FineDebt(UUID.fromString("00000000-0000-0000-0000-0000000000d1"),
                UUID.fromString("00000000-0000-0000-0000-0000000000a1"), "city", null, "Murder",
                80_000L, 10_000L, 5_000L, 1_700_000_000_000L, null, 1, null);

        assertThat(DebtPlaceholders.of(debt, payouts)).containsOnly(
                Map.entry("%left%", "$700.0"),
                Map.entry("%fine%", "$800.0"),
                Map.entry("%paid%", "$100.0"),
                Map.entry("%date%", DisplayValues.dateTime(1_700_000_000_000L)));
    }
}
