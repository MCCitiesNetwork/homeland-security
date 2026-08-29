package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.DetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyReportsMenuConfig;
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
public class EmergencyDetailMenu extends HomelandSecurityMenu<EmergencyDetailMenuConfig> {

    private final @NotNull HomelandSecurity plugin;

    private final @NotNull EmergencyReportDto reportDto;

    private final @NotNull EmergencyReportsMenuConfig mainMenuConfig;

    private final @NotNull Map<String, String> placeholders;

    public EmergencyDetailMenu(
            @NotNull EmergencyReportDto report,
            @NotNull EmergencyDetailMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull EmergencyReportsMenuConfig mainMenuConfig
    ) {
        super(config);
        this.plugin = plugin;
        this.reportDto = report;
        this.mainMenuConfig = mainMenuConfig;
        placeholders = buildPlaceholdersFromEmergency();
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

                                var dialog = new EmergencyReportsMenu(mainMenuConfig, plugin);

                                var reportsDialog = DialogFactory.create(dialog); // go back to main dialog
                                if (reportsDialog != null) {
                                    player.showDialog(reportsDialog);
                                }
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


    private void handleEmergencySelection(@NotNull Player player){
        UUID playerId = player.getUniqueId();

        var investigationId = reportDto.investigationId();

        // Permission check: only detectives can self-assign
        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            player.sendMessage(Component.text("You are not a detective", NamedTextColor.RED));
            return;
        }

        // Retrieve the investigation (may have been removed)
        var investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
        if (investigation == null) {
            player.sendMessage(Component.text("Investigation not available.", NamedTextColor.RED));
            return;
        }

        // Already a detective?
        if (investigation.isDetective(playerId)) {
            player.sendMessage(Component.text("You are already a detective on this investigation.", NamedTextColor.YELLOW));
            return;
        }

        // Somebody may have claimed the case while this dialog was open
        if (!investigation.getStatus().isClaimable()) {
            player.sendMessage(Component.text("This case is no longer available.", NamedTextColor.RED));
            return;
        }

        // Workload limit check
        try {
            var cfg = plugin.getInvestigationLifecycleConfig();
            if (cfg.isWorkloadLimitEnabled()) {
                int max = cfg.getMaxActiveInvestigationsPerDetective();
                long activeCount = plugin.getInvestigationManager()
                        .getInvestigationsByDetectiveUniqueIdentifier(playerId)
                        .stream()
                        .filter(i -> i.getStatus().requiresActiveScene())
                        .count();
                if (activeCount >= max) {
                    player.sendMessage(Component.text("You have reached your investigation limit, complete your current ones before taking more.", NamedTextColor.RED));
                    return;
                }
            }
        } catch (IllegalStateException ignored) {
            // Config not loaded, allow assignment by default
        }

        // Double-check under the lock (minimize race), then hand the transition to the lifecycle
        // service: it assigns the detective, locks the case to OPEN and withdraws the report.
        CompletableFuture<Void> claim;
        synchronized (investigation) {
            if (investigation.isDetective(playerId) || !investigation.getStatus().isClaimable()) {
                player.sendMessage(Component.text("This case is no longer available.", NamedTextColor.RED));
                return;
            }
            claim = plugin.getInvestigationLifecycleService().claim(investigation, playerId);
        }

        new DetectiveAssignedEvent(player, investigation, player).callEvent();

        claim.thenAccept(_ -> plugin.getServer().getScheduler().runTask(plugin, () -> sendInvestigationInfoMessage(player, investigationId)))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), "Emergency", "Failed to start investigation progress session: " + ex);
                    plugin.getServer().getScheduler().runTask(plugin, () -> player.sendMessage(Component.text("You have been assigned as detective but your progress has failed to be tracked", NamedTextColor.YELLOW)));
                    return null;
                });
    }

    private void sendInvestigationInfoMessage(@NotNull Player player, @NotNull UUID invId) {
        // Send a confirmation with a clickable link to view investigation details.
        // Clicking will execute the command to open the investigation detail by UUID.
        Component viewLink = Component.text("[View Detail]")
                .color(NamedTextColor.AQUA)
                .clickEvent(ClickEvent.runCommand("/hs investigation open " + invId));

        Component message = Component.text("You have been assigned as detective", NamedTextColor.GREEN)
                .append(viewLink);

        player.sendMessage(message);
        player.closeDialog();
    }
}

