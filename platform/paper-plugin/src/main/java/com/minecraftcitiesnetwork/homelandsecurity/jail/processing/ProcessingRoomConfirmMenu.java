package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Confirms starting the guide towards one processing room, naming the player being escorted.
 * <p>
 * Nobody is teleported: the officer walks the suspect to the room, and this starts the compass
 * leading them there. Processing begins on arrival.
 */
public class ProcessingRoomConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull JailHost jailHost;

    private final @NotNull Player officer;
    private final @NotNull Region targetRoom;
    private final boolean escorting;
    private final @NotNull ScreenText<ProcessingRoomConfirmMenuSettings> text;

    ProcessingRoomConfirmMenu(@NotNull JailHost plugin, @NotNull Player officer, @NotNull Region targetRoom) {
        super(plugin);
        this.jailHost = plugin;
        this.officer = officer;
        this.targetRoom = targetRoom;
        Optional<String> escortedName = HandCuffsImp.findCuffedBy(officer.getUniqueId()).map(Player::getName);
        this.escorting = escortedName.isPresent();
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%room_name%", targetRoom.identifier());
        escortedName.ifPresent(name -> placeholders.put("%player_name%", name));
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().processingRoomConfirmMenuConfig(),
                placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ProcessingRoomConfirmMenu(jailHost, officer, targetRoom);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component area() {
        ProcessingRoomConfirmMenuSettings settings = text.settings();
        return text.text(escorting ? settings.titleArea() : settings.titleAreaAlone());
    }

    /** What the guide does: who is escorted to which room, or only the room. */
    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        ProcessingRoomConfirmMenuSettings settings = text.settings();
        return List.of(MenuDialogs.text(style, text.text(escorting ? settings.infoTextMiniMessage() : settings.aloneText())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmButtonLabel());
    }

    /** Starts the compass. The officer walks there in the world, so the dialog stays closed. */
    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        jailHost.processingGuideManager().startGuide(player, targetRoom);
        return Outcome.inWorld().now();
    }
}
