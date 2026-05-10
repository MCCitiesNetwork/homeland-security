package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.InvestigationCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.EmergencyCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.RecordCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.ReloadConfigCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.ToolCommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.admin.AdminCommandModule;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityCommand extends ParentCommand{

    public HomelandSecurityCommand(@NotNull HomelandSecurity plugin) {
        super(plugin);
        loadModules();
    }

    @Override
    public @NotNull String getName() {
        return "homelandsecurity";
    }

    protected void loadModules(){
        putModule(new ToolCommandModule(plugin));
        putModule(new ReloadConfigCommandModule(plugin));
        putModule(new RecordCommandModule(plugin));
        putModule(new EmergencyCommandModule(plugin));
        putModule(new InvestigationCommandModule(plugin));
        putModule(new AdminCommandModule(plugin));
    }
}
