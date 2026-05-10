package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.MagnifiedGlassImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.PepperSprayToolImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.BatonToolImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.TaserToolImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.InvestigationScannerImp;
import org.jspecify.annotations.NonNull;

public class ToolBootstrap {

    public final HomelandSecurity plugin;
    public final ToolRegistry toolRegistry;

    public ToolBootstrap(@NonNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.toolRegistry = plugin.getToolRegistry();
    }

    public void reloadTools() {
        toolRegistry.clearAllTools();
        toolRegistry.registerTool(new HandCuffsImp(plugin));
        toolRegistry.registerTool(new BatonToolImp(plugin));
        toolRegistry.registerTool(new TaserToolImp(plugin));
        toolRegistry.registerTool(new MagnifiedGlassImp(plugin.getMagnifiedGlassConfig(), plugin));
        toolRegistry.registerTool(new InvestigationScannerImp(plugin));
        toolRegistry.registerTool(new PepperSprayToolImp(plugin));
    }
}
