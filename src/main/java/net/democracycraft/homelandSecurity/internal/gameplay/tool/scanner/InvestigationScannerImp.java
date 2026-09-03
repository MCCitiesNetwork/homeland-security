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
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

public class InvestigationScannerImp extends LocationToolImp<InvestigationScannerToolConfig, PlayerInteractEvent> implements InvestigationScanner {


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
    }

    /**
     * Builds the bench screen for one detective.
     * <p>
     * Per use rather than once at startup: the screen lists what the person standing at it is
     * carrying, and a cached dialog would show everyone the evidence of whoever opened it first.
     */
    private @Nullable Dialog buildMenu(@Nullable Player viewer) {
        return DialogFactory.create(new InvestigationScannerToolMainMenu(
                this,
                new InvestigationScannerMainMenuConfig(plugin.getInvestigationScannerMainMenuConfig(), Map.of()),
                investigationManager,
                plugin,
                viewer));
    }


    @Override
    public @NotNull Optional<Investigation<?, ?>> scanClue(@NotNull Clue<?> clue) {
        return investigationManager.getInvestigationsByClue(clue).stream().findFirst();
    }

    /**
     * The screen with nobody's evidence on it, for the {@code MenuTool} contract. Anything showing
     * it to a player wants {@link #activate} instead, which builds one that knows who is looking.
     */
    @Override
    public @NotNull Dialog getMenu() {
        Dialog built = buildMenu(null);
        if (built == null) {
            throw new IllegalStateException("InvestigationScanner menu could not be created.");
        }
        return built;
    }

    @Override
    public void activate(@NotNull Player player, @NotNull PlayerInteractEvent event) {
        // DialogFactory.create is nullable: a failed menu build must not NPE the interact handler.
        Dialog built = buildMenu(player);
        if (built == null) {
            return;
        }
        player.showDialog(built);
    }

    @Override
    public long getCooldownDurationMillis() {
        return config.getCooldownDurationMillis();
    }
}
