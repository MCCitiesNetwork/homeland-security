package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailResult;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.SurrenderConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Confirms turning yourself in.
 * <p>
 * The persuasive content of this screen is the contrast: what the sentence is, and what an arrest
 * would have cost instead. Without that the discount is invisible and the dialog is asking somebody
 * to walk into a cell for no stated reason.
 * <p>
 * Values are read when the dialog is built - the dialog framework has no in-place refresh - which
 * is exactly why {@link #handleConfirm} checks everything again. The screen covers the chat box and
 * the world keeps moving underneath it: an officer can walk up and arrest them, the config can be
 * reloaded, their wanted level can change. A click arrives from the client, so it is never proof
 * that the button that sent it was one this server rendered.
 */
@Dialog
public class SurrenderConfirmMenu extends HomelandSecurityMenu<SurrenderConfirmMenuConfig> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Region processingRoom;
    private final @NotNull Region jail;

    /** Whether the surrender is actually cheaper than an arrest, decided when the menu was built. */
    private final boolean discounted;

    public SurrenderConfirmMenu(
            @NotNull SurrenderConfirmMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull Region processingRoom,
            @NotNull Region jail,
            boolean discounted
    ) {
        super(config);
        this.plugin = plugin;
        this.processingRoom = processingRoom;
        this.jail = jail;
        this.discounted = discounted;
    }

    /**
     * Resolves everything the screen needs and shows it, or tells the player why there is no screen.
     * <p>
     * The single opener, shared by both ways in - walking into the room, and asking for it by
     * command - so the two cannot disagree about when a surrender is on offer or what it costs.
     * <p>
     * Must be called on the main thread.
     *
     * @param plugin         the plugin
     * @param player         the player who wants to turn themselves in
     * @param processingRoom the room they are standing in
     * @param silent         whether to say nothing when a surrender is not available. True for the
     *                       walk-in, which fires on every player entering every processing room and
     *                       must not tell a passing officer they are not wanted enough to surrender
     */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull Region processingRoom,
            boolean silent
    ) {
        SurrenderService surrenderService;
        try {
            surrenderService = plugin.getSurrenderService();
        } catch (IllegalStateException notReadyYet) {
            // The walk-in fires from a region listener, which is live before the jail chain has
            // finished booting. Somebody who walks in during those seconds gets nothing rather
            // than a stack trace; walking out and back in is the retry.
            if (!silent) {
                Messages.send(player, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            }
            return;
        }

        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(player.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }

                    SurrenderService.Availability availability = surrenderService.availabilityFor(player, record);
                    if (availability != SurrenderService.Availability.ALLOWED) {
                        if (!silent) {
                            Messages.send(player, messageKeyFor(availability));
                        }
                        return;
                    }

                    Region jail = plugin.getJailingManager()
                            .findJailForProcessingRoom(processingRoom)
                            .orElse(null);
                    if (jail == null) {
                        // Always spoken, even for the walk-in: somebody who qualifies and got
                        // nothing needs to know it is the station's fault, not theirs.
                        Messages.send(player, MessageKeys.SURRENDER_NO_JAIL);
                        return;
                    }

                    int wantedLevel = record.getWantedLevel();
                    List<String> reasons = plugin.getJailingManager().getOutstandingWantedReasons(record);

                    long sentenceMs = surrenderService.sentenceMsFor(player, wantedLevel);
                    long arrestMs = surrenderService.arrestSentenceMsFor(player, wantedLevel);

                    Map<String, String> placeholders = new HashMap<>(
                            surrenderService.reasonPlaceholders(player, jail, wantedLevel, reasons));
                    placeholders.put("%sentence%", DurationUtil.format(sentenceMs));
                    placeholders.put("%arrest_sentence%", DurationUtil.format(arrestMs));

                    SurrenderConfirmMenuConfig menuConfig = new SurrenderConfirmMenuConfig(
                            plugin.getJailMenuConfigProvider().getSurrenderConfirmMenuConfig(),
                            placeholders);

                    io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(
                            new SurrenderConfirmMenu(menuConfig, plugin, processingRoom, jail, sentenceMs < arrestMs));

                    if (dialog == null) {
                        StyledLog.error(plugin.getComponentLogger(), "Surrender",
                                "The surrender dialog for " + player.getName() + " could not be built.");
                        Messages.send(player, MessageKeys.SURRENDER_MENU_FAILED);
                        return;
                    }

                    player.showDialog(dialog);
                }))
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), "Surrender",
                            "Could not resolve the record of " + player.getName()
                                    + " while opening their surrender screen: " + throwable.getMessage());
                    if (!silent) {
                        plugin.getServer().getScheduler().runTask(plugin,
                                () -> Messages.send(player, MessageKeys.SURRENDER_FAILED));
                    }
                    return null;
                });
    }

    @DialogBody(id = "info_line", order = 1)
    public PlainMessageDialogBody getInfoLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInfoLine(), config.getBodyWidth());
    }

    @DialogBody(id = "charges_line", order = 2)
    public PlainMessageDialogBody getChargesLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getChargesLine(), config.getBodyWidth());
    }

    @DialogBody(id = "sentence_line", order = 3)
    public PlainMessageDialogBody getSentenceLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getSentenceLine(), config.getBodyWidth());
    }

    /**
     * The saving, shown only when there is one. With the multiplier at 1.0 - how it ships - a
     * surrender costs exactly what an arrest does, and a line claiming otherwise would be a lie the
     * player can check against the clock.
     */
    @DialogBody(id = "comparison_line", order = 4)
    public @Nullable PlainMessageDialogBody getComparisonLine() {
        if (!discounted) {
            return null;
        }
        Component line = config.getComparisonLine();
        if (line == null) {
            return null;
        }
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(line, config.getBodyWidth());
    }

    @DialogBody(id = "destination_line", order = 5)
    public PlainMessageDialogBody getDestinationLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getDestinationLine(), config.getBodyWidth());
    }

    @DialogButton(id = "confirm", order = 1)
    public ActionButton.Builder getConfirmButton() {
        return ActionButton.builder(config.getConfirmButton())
                .width(config.getConfirmButtonWidth());
    }

    @DialogButtonHandler(buttonId = "confirm")
    public void handleConfirm(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) {
            return;
        }

        // Still in the room they opened this in - that room, not any room. Walking out and
        // confirming from the field would turn a dialog into the teleport-from-anywhere command
        // this deliberately is not.
        var position = player.getLocation();
        boolean stillInRoom = position.getWorld().getUID().equals(processingRoom.getWorldUniqueIdentifier())
                && processingRoom.getWorldGuardRegion()
                        .contains(position.getBlockX(), position.getBlockY(), position.getBlockZ());

        if (!stillInRoom) {
            Messages.send(player, MessageKeys.SURRENDER_NOT_IN_PROCESSING_ROOM);
            return;
        }

        SurrenderService surrenderService = plugin.getSurrenderService();

        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(player.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }

                    // Everything the button was built on, re-asked at the moment of the click.
                    SurrenderService.Availability availability = surrenderService.availabilityFor(player, record);
                    if (availability != SurrenderService.Availability.ALLOWED) {
                        Messages.send(player, messageKeyFor(availability));
                        return;
                    }

                    int wantedLevel = record.getWantedLevel();
                    List<String> reasons = plugin.getJailingManager().getOutstandingWantedReasons(record);

                    JailResult result = surrenderService.surrender(player, jail, wantedLevel, reasons);
                    if (!result.success()) {
                        // jailPlayer already told them why - it messages the officer, and here the
                        // officer is them.
                        return;
                    }

                    Component confirmation = config.getSurrenderedMessage();
                    if (confirmation != null) {
                        player.sendMessage(confirmation);
                    }
                }))
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), "Surrender",
                            "Could not resolve the record of " + player.getName()
                                    + " while they were turning themselves in: " + throwable.getMessage());
                    plugin.getServer().getScheduler().runTask(plugin,
                            () -> Messages.send(player, MessageKeys.SURRENDER_FAILED));
                    return null;
                });
    }

    @DialogButton(id = "cancel", order = 2)
    public ActionButton.Builder getCancelButton() {
        return ActionButton.builder(config.getCancelButton())
                .width(config.getCancelButtonWidth());
    }

    private static @NotNull String messageKeyFor(@NotNull SurrenderService.Availability availability) {
        return switch (availability) {
            case DISABLED -> MessageKeys.SURRENDER_DISABLED;
            case NOT_WANTED -> MessageKeys.SURRENDER_NOT_WANTED;
            case ALREADY_SERVING -> MessageKeys.SURRENDER_ALREADY_SERVING;
            case FUGITIVE_REFUSED -> MessageKeys.SURRENDER_FUGITIVE_REFUSED;
            case ALLOWED -> MessageKeys.SURRENDER_FAILED;
        };
    }
}
