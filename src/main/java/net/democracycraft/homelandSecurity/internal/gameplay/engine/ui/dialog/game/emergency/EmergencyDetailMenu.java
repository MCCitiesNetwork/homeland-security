package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseClaim;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.DetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Dialog(canBeClosedWithEscape = false)
public class EmergencyDetailMenu extends HomelandSecurityMenu<EmergencyDetailMenuConfig>
        implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;

    private final @NotNull EmergencyReportDto reportDto;


    private final @NotNull Map<String, String> placeholders;

    public EmergencyDetailMenu(
            @NotNull EmergencyReportDto report,
            @NotNull EmergencyDetailMenuConfig config,
            @NotNull HomelandSecurity plugin
    ) {
        super(config);
        this.plugin = plugin;
        this.reportDto = report;
        placeholders = buildPlaceholdersFromEmergency();
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new EmergencyDetailMenu(reportDto, config, plugin);
    }

   @DialogBody(id = "emergency_title", order = 1)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getEmergencyDescription() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getDescription(placeholders),
                config.getDescriptionWidth()
        );
    }

    @DialogButton(id = "back_button", order = 1)
    public ActionButton getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackWidth())
                .tooltip(config.getBackButtonToolTip())
                .action(DialogAction.customClick(
                        (_, audience) -> {
                            if(audience instanceof Player player){
                                player.closeDialog();

                                // Re-fetched on the way back, so a report claimed while this
                                // screen was open is gone from the list rather than still offered.
                                // Back goes wherever this was opened from - the case board, or the
                                // reports list - rather than naming one of them.
                                MenuNavigator.back(player);
                            }
                        }, ClickCallback.Options.builder().build())
                ).build();
    }


    @DialogButton(id = "investigation_button", order = 2)
    public ActionButton getInvestigationButton() {
        return ActionButton.builder(config.getSelectInvestigationButton())
                .tooltip(config.getSelectInvestigationButtonToolTip())
                .width(config.getSelectInvestigationButtonWidth())
                .action(DialogAction.customClick(
                        (response, audience) -> {
                            if(audience instanceof Player player){
                                handleEmergencySelection(player);
                            }
                        }, ClickCallback.Options.builder().build())
                ).build();
    }

    private @NotNull @Unmodifiable Map<String, String> buildPlaceholdersFromEmergency(){
        var investigation = plugin
                .getInvestigationManager()
                .getInvestigation(
                        reportDto.investigationId()
                );

        if(investigation == null){
            return Map.of();
        }

        return investigation.getPlaceholders();
    }


    private void handleEmergencySelection(@NotNull Player player) {
        CaseClaim.attempt(player, plugin, reportDto.investigationId(), player::closeDialog);
    }
}
