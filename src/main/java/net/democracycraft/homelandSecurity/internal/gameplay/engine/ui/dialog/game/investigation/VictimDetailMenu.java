package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.VictimDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Read-only detail view of the victim of a murder investigation, opened from the victim button of
 * {@link MurderInvestigationMenu}. All victim data arrives pre-bound as placeholders in the config
 * (the victim name already resolved by the investigation menu), so the menu itself only handles
 * navigation: Back rebuilds the murder investigation menu it was opened from.
 */
@Dialog
public class VictimDetailMenu extends HomelandSecurityMenu<VictimDetailMenuConfig> {

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final InvestigationManager investigationManager;
    private final String victimName;

    public VictimDetailMenu(
            @NotNull VictimDetailMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
    }

    @DialogBody(id = "victim_detail", order = 1)
    public PlainMessageDialogBody getVictimDetailBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getVictimDetail(), config.getVictimDetailWidth()
        );
    }

    @DialogButton(id = "back", order = 1)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName);
        MurderInvestigationMenuConfig detailConfig = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );
        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager,
                victimName,
                player
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
