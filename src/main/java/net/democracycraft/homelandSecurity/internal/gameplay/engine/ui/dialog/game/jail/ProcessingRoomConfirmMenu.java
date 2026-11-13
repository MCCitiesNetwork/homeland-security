package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Confirms starting the guide towards one processing room, naming the player being escorted.
 * <p>
 * Nobody is teleported: the officer walks the suspect to the room, and this starts the compass
 * leading them there. Processing begins on arrival.
 */
public class ProcessingRoomConfirmMenu extends ConfirmScreen {

    private final @NotNull Player officer;
    private final @NotNull Region targetRoom;
    private final boolean escorting;
    private final @NotNull ScreenText<ProcessingRoomConfirmMenuSettings> text;

    ProcessingRoomConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull Player officer, @NotNull Region targetRoom) {
        super(plugin);
        this.officer = officer;
        this.targetRoom = targetRoom;
        String escortedName = HandCuffsImp.findCuffedBy(officer.getUniqueId()).map(Player::getName).orElse(null);
        this.escorting = escortedName != null;
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%room_name%", targetRoom.getIdentifier());
        if (escortedName != null) {
            placeholders.put("%player_name%", escortedName);
        }
        this.text = new ScreenText<>(plugin.getJailMenuConfigProvider().getProcessingRoomConfirmMenuConfig(),
                placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ProcessingRoomConfirmMenu(plugin, officer, targetRoom);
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
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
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
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        plugin.getProcessingGuideManager().startGuide(player, targetRoom);
        return CompletableFuture.completedFuture(null);
    }
}
