package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.economy.UnavailableEconomyServiceImp;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;

class BailMenuTest {

    @TempDir
    Path dataFolder;

    private BailMenuConfig opened(String amountWhenOpened) throws IOException {
        BailMenuSettings settings = ShippedConfigs.read(dataFolder,
                "game-config/menu-config/jail/bail-menu.yml", BailMenuSettings.class);
        return new BailMenuConfig(settings, Map.of("%amount%", amountWhenOpened, "%player_name%", "Steve", "%jail_name%", "Cell"));
    }

    private static String text(BailMenuConfig config, BailService.BailResult result) {
        return PlainTextComponentSerializer.plainText()
                .serialize(BailMenu.resultText(config, new UnavailableEconomyServiceImp(), result));
    }

    @Test
    @DisplayName("the paid line names the price at the click, not the one the screen opened with")
    void paidNamesWhatWasCharged() throws IOException {
        BailMenuConfig config = opened("10.00");

        Assertions.assertThat(text(config, BailService.BailResult.success(6.85)))
                .isEqualTo("You paid 6.85 to release Steve from Cell.");
    }

    @Test
    @DisplayName("a refusal over money names the price at the click too")
    void refusalsNameTheAskedPrice() throws IOException {
        BailMenuConfig config = opened("10.00");

        Assertions.assertThat(text(config, new BailService.BailResult(BailService.BailResult.Status.INSUFFICIENT_FUNDS, 6.85)))
                .isEqualTo("You cannot afford bail for Steve. It costs 6.85.");
        Assertions.assertThat(text(config, new BailService.BailResult(BailService.BailResult.Status.PAYMENT_FAILED, 6.85)))
                .isEqualTo("Payment declined. Bail for Steve costs 6.85.");
    }

    @Test
    @DisplayName("an operator's no-economy line that names the price names the one at the click")
    void noEconomyNamesTheAskedPriceWhenItAsks() throws IOException {
        Path file = dataFolder.resolve("game-config/menu-config/jail/bail-menu.yml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, Files.readString(Path.of("src/main/resources/game-config/menu-config/jail/bail-menu.yml"))
                .replace("No economy plugin is connected, so bail cannot be charged.", "No economy. Bail costs %amount%."));
        BailMenuConfig config = opened("10.00");

        Assertions.assertThat(text(config, new BailService.BailResult(BailService.BailResult.Status.PAYMENT_UNAVAILABLE, 6.85)))
                .isEqualTo("No economy. Bail costs 6.85.");
    }
}
