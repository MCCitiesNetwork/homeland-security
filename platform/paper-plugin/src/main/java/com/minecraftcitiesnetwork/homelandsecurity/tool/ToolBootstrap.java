package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

public class ToolBootstrap {

    public final @NotNull ToolHost plugin;
    public final @NotNull ToolRegistry toolRegistry;

    public ToolBootstrap(@NotNull ToolHost plugin) {
        this.plugin = plugin;
        this.toolRegistry = plugin.toolRegistry();
    }

    public void reloadTools() {
        // unregister (not clear): tool instances are replaced but active effects and cooldowns
        // survive the reload — they are keyed by NamespacedKey, which the new instances share.
        toolRegistry.unregisterAllTools();
        // Item caches are keyed by config instance; a reload replaces those, so stale entries
        // would accumulate forever.
        DrivenItemDtoImp.clearItemStackCache();

        // One failing tool (typically a config that failed to load) must not take the rest down.
        registerTool("HandCuffs", () -> new HandCuffsImp(plugin));
        registerTool("Baton", () -> new BatonToolImp(plugin));
        registerTool("Taser", () -> new TaserToolImp(plugin));
        registerTool("MagnifiedGlass", () -> new MagnifiedGlassImp(plugin));
        registerTool("InvestigationScanner", () -> new InvestigationScannerImp(plugin));
        registerTool("PepperSpray", () -> new PepperSprayToolImp(plugin));
    }

    private void registerTool(@NotNull String toolName, @NotNull Supplier<? extends Tool<?>> factory) {
        try {
            toolRegistry.registerTool(factory.get());
        } catch (Exception exception) {
            StyledLog.error(plugin.plugin().getLogger(), "Tools", "Failed to register tool " + toolName, exception);
        }
    }
}
