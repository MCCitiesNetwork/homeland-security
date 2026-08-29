package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.MagnifiedGlassImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.PepperSprayToolImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.BatonToolImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.TaserToolImp;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.InvestigationScannerImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.jspecify.annotations.NonNull;

import java.util.function.Supplier;

public class ToolBootstrap {

    public final HomelandSecurity plugin;
    public final ToolRegistry toolRegistry;

    public ToolBootstrap(@NonNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.toolRegistry = plugin.getToolRegistry();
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

    private void registerTool(@NonNull String toolName, @NonNull Supplier<? extends Tool<?>> factory) {
        try {
            toolRegistry.registerTool(factory.get());
        } catch (Exception exception) {
            StyledLog.error(plugin.getComponentLogger(), "Tools",
                    "Failed to register tool " + toolName + ": " + exception.getMessage());
        }
    }
}
