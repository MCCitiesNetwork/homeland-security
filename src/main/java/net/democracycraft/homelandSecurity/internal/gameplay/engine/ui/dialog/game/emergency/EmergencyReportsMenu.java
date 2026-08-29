package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyReportsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Dialog
public class EmergencyReportsMenu extends HomelandSecurityMenu<EmergencyReportsMenuConfig> {

    private final HomelandSecurity homelandSecurity;

    public EmergencyReportsMenu(@NotNull EmergencyReportsMenuConfig config, @NotNull HomelandSecurity plugin) {
        super(config);
        this.homelandSecurity = plugin;
    }

    @DialogBody(id = "body", order = 2)
    public io.papermc.paper.registry.data.dialog.body.DialogBody body() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getBodyText(Map.of()));
    }

    @DialogButton(id = "reports", order = 0)
    public List<ActionButton> reports() {
        var buttonList = new ArrayList<ActionButton>();

        homelandSecurity.getEmergencyManager().getAllReports().thenAccept(emergencyReports -> {
            for (EmergencyReportDto emergencyReport : emergencyReports) {
                var investigation = homelandSecurity.getInvestigationManager().getInvestigation(emergencyReport.investigationId());

                if (investigation != null) {
                    var investigationName = investigation.getTitle();
                    var nameString = PlainTextComponentSerializer.plainText().serialize(investigationName);

                    buttonList.add(
                            ActionButton.builder(investigation.getTitle())
                                    .action(DialogAction.customClick((response, audience) -> {
                                        if (audience instanceof Player player){
                                            player.closeDialog();

                                            var dialog = new EmergencyDetailMenu(
                                                    emergencyReport,
                                                    homelandSecurity.getEmergencyDetailMenuConfig(),
                                                    homelandSecurity,
                                                    config
                                            );

                                            var detailDialog = DialogFactory.create(dialog);
                                            if (detailDialog != null) {
                                                player.showDialog(detailDialog);
                                            }
                                        }
                                    }, ClickCallback.Options.builder().build()))
                                    .tooltip(config.getInvestigationTooltip(Map.of("%investigation-name%", nameString)))
                                    .width(config.getButtonsWidth())
                                    .build()
                    );
                }


            }
        });

        return buttonList;

    }

    @DialogButton(id = "close", order = 10)
    public ActionButton closeButton() {
        return ActionButton.builder(config.getCloseButton()).build();
    }
}



