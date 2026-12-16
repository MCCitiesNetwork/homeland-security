package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.scanner.InvestigationScanner;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.InvestigationScannerToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.tool.LocationToolImp;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

public class InvestigationScannerImp extends LocationToolImp<InvestigationScannerToolConfig, PlayerInteractEvent> implements InvestigationScanner {


    private final @NotNull InvestigationManager investigationManager;

    public InvestigationScannerImp(
            @NotNull ToolHost plugin
    ) {
        super(
                plugin.investigationScannerToolConfig(),
                PlayerInteractEvent.class,
                () -> plugin.investigationScannerLocations().locations(),
                plugin
        );
        this.investigationManager = plugin.investigationManager();
    }

    /**
     * Builds the bench screen for one detective.
     * <p>
     * Per use rather than once at startup: the screen lists what the person standing at it is
     * carrying, and a cached dialog would show everyone the evidence of whoever opened it first.
     */
    private @NotNull InvestigationScannerToolMainMenu buildMenu(@NotNull Player viewer) {
        return new InvestigationScannerToolMainMenu(
                this,
                Map.of(),
                investigationManager,
                plugin,
                viewer);
    }

    /** The screen for nobody in particular: no evidence listed, and Close in place of Back. */
    private @NotNull InvestigationScannerToolMainMenu buildMenu() {
        return new InvestigationScannerToolMainMenu(this, Map.of(), investigationManager, plugin);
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
    public @NotNull Dialog menu() {
        return buildMenu().build();
    }

    @Override
    public void activate(@NotNull Player player, @NotNull PlayerInteractEvent event) {
        MenuNavigator.openRoot(player, buildMenu(player));
    }

    @Override
    public long cooldownDurationMillis() {
        return config.cooldownDurationMillis();
    }
}
