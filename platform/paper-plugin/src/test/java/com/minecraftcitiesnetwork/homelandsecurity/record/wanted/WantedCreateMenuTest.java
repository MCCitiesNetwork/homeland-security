package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

class WantedCreateMenuTest {

    private static final String FILED = "Filed 1 wanted point against Steve: 30m 0s of jail time"
            + " and a 100.00 fine. They are now at wanted level 3.";
    private static final String FINES_OFF = FILED + " Fines are switched off, so the fine is levied only"
            + " if they are switched on before the jailing.";

    @TempDir
    Path dataFolder;

    private StatusLine filedLine(long fineCents, Optional<FineDebts> debts) throws IOException {
        WantedCreateMenuSettings settings = ShippedConfigs.read(dataFolder,
                "game-config/menu-config/record/wanted-create-menu.yml", WantedCreateMenuSettings.class);
        ScreenText<WantedCreateMenuSettings> text = new ScreenText<>(settings, Map.of("%player_name%", "Steve"));
        return WantedCreateMenu.filedLine(text,
                Map.of("%amount%", "1", "%sentence%", "30m 0s", "%fine%", "100.00", "%wanted_level%", "3"),
                fineCents, debts);
    }

    private static Optional<FineDebts> debts(boolean levies) {
        FineDebts debts = Mockito.mock(FineDebts.class);
        Mockito.when(debts.levies()).thenReturn(levies);
        return Optional.of(debts);
    }

    private static String plain(StatusLine line) {
        return PlainTextComponentSerializer.plainText().serialize(line.text());
    }

    @Test
    @DisplayName("a fine typed while fines are off is filed under a warning that says so")
    void aFineNoJailingWillLevyIsAWarning() throws IOException {
        StatusLine line = filedLine(10_000L, debts(false));

        Assertions.assertThat(line.kind()).isEqualTo(StatusLine.Kind.WARNING);
        Assertions.assertThat(plain(line)).isEqualTo(FINES_OFF);
    }

    @Test
    @DisplayName("a fine that will be levied is filed under the plain filed line")
    void aFineThatWillBeLeviedIsFiledPlainly() throws IOException {
        StatusLine line = filedLine(10_000L, debts(true));

        Assertions.assertThat(line.kind()).isEqualTo(StatusLine.Kind.SUCCESS);
        Assertions.assertThat(plain(line)).isEqualTo(FILED);
    }

    @Test
    @DisplayName("a charge with no fine is filed plainly even while fines are off")
    void noFineIsNoWarning() throws IOException {
        StatusLine line = filedLine(0L, debts(false));

        Assertions.assertThat(line.kind()).isEqualTo(StatusLine.Kind.SUCCESS);
        Assertions.assertThat(plain(line)).isEqualTo(FILED);
    }

    @Test
    @DisplayName("a fine typed before the debts are loaded is filed like any other")
    void debtsNotLoadedIsNoWarning() throws IOException {
        Assertions.assertThat(filedLine(10_000L, Optional.empty()).kind()).isEqualTo(StatusLine.Kind.SUCCESS);
    }
}
