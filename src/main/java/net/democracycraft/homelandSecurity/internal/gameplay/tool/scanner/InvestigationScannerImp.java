package net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner.InvestigationScannerToolMainMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.LocationToolImp;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

public class InvestigationScannerImp extends LocationToolImp<InvestigationScannerToolConfig, PlayerInteractEvent> implements InvestigationScanner {

    private final Dialog menu;

    private final InvestigationManager investigationManager;

    public InvestigationScannerImp(
            @NotNull HomelandSecurity plugin
    ) {
        super(
                plugin.getInvestigationScannerToolConfig(),
                PlayerInteractEvent.class,
                plugin.getInvestigationScannerLocations().getLocations(),
                plugin
        );
        this.investigationManager = plugin.getInvestigationManager();
        this.menu = DialogFactory.create(new InvestigationScannerToolMainMenu(
                this,
                new InvestigationScannerMainMenuConfig(plugin.getInvestigationScannerMainMenuConfig(), Map.of()),
                investigationManager,
                plugin
                )

        );
    }


    @Override
    public @NotNull Optional<Investigation<?, ?>> scanClue(@NotNull Clue<?> clue) {
        return investigationManager.getInvestigationsByClue(clue).stream().findFirst();
    }

    @Override
    public @NotNull Dialog getMenu() {
        if (menu == null) {
            throw new IllegalStateException("InvestigationScanner menu could not be created.");
        }
        return menu;
    }

    @Override
    public void activate(@NotNull Player player, @NotNull PlayerInteractEvent event) {
        // DialogFactory.create is nullable: a failed menu build must not NPE the interact handler.
        if (menu == null) {
            return;
        }
        player.showDialog(menu);
    }

    @Override
    public long getCooldownDurationMillis() {
        return config.getCooldownDurationMillis();
    }
}
