package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.BailCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.InvestigationCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.EmergencyCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.HelpCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.RecordCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.ReloadConfigCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.SentenceCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.ToolCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.ProcessingCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.StepsCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.WantedCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.admin.AdminCommandModule;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityCommand extends ParentCommand{

    public HomelandSecurityCommand(@NotNull HomelandSecurity plugin) {
        super(plugin);
        // Modules are loaded after plugin configs are initialized to avoid
        // accessing config-dependent components during onEnable.
    }

    @Override
    public @NotNull String getName() {
        return "homelandsecurity";
    }

    @Override
    public @NotNull String getDisplayLabel() {
        return "/hs";
    }

    public void loadModules(){
        putModule(new HelpCommandModule(plugin, this));
        putModule(new ToolCommandModule(plugin));
        putModule(new ReloadConfigCommandModule(plugin));
        putModule(new RecordCommandModule(plugin));
        putModule(new EmergencyCommandModule(plugin));
        putModule(new InvestigationCommandModule(plugin));
        putModule(new AdminCommandModule(plugin));
        putModule(new SentenceCommandModule(plugin));
        putModule(new BailCommandModule(plugin));
        putModule(new WantedCommandModule(plugin));
        putModule(new StepsCommandModule(plugin));
        putModule(new ProcessingCommandModule(plugin));
    }
}
