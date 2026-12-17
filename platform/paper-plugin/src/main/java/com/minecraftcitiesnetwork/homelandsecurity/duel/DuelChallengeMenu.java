package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The duel challenge form: {@code /duel} with no name. Send Challenge does what
 * {@code /duel <player>} does. A challenge that cannot be sent shows the form again with what was
 * typed and a line saying why.
 */
public class DuelChallengeMenu extends ConfirmScreen {

    /** Duelling: this form, an incoming challenge, {@code /duel}, Home's Duel and My Status's Duel. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.DUEL;

    private static final @NotNull String NAME_INPUT = "duel_player";

    /** The longest name a Minecraft account can have. */
    private static final int NAME_MAX_LENGTH = 16;

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull DuelHost duelHost;

    private final @NotNull UUID viewer;
    private final @NotNull DuelChallengeMenuConfig text;

    /** What is in the name box. A refused challenge shows the form again with it, so the click keeps it here first. */
    private @NotNull String typedName;

    private DuelChallengeMenu(@NotNull DuelHost plugin, @NotNull UUID viewer, @NotNull String typedName) {
        super(plugin);
        this.duelHost = plugin;
        this.viewer = viewer;
        this.typedName = typedName;
        this.text = new DuelChallengeMenuConfig(plugin.duelChallengeMenuConfig(), placeholders(plugin.duelManager()));
    }

    /** Opens the empty form where {@code placement} says. */
    public static void open(@NotNull Player player, @NotNull DuelHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, player, placement, Pending.now(new DuelChallengeMenu(plugin, player.getUniqueId(), "")));
    }

    private static @NotNull Map<String, String> placeholders(@NotNull DuelManager duels) {
        return Map.of(
                "%duration%", DurationUtil.format(duels.durationMillis()),
                "%expiry%", DurationUtil.format(duels.requestExpiryMillis()));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DuelChallengeMenu(duelHost, viewer, typedName);
    }

    /** Every way in needs the duel node: Home's Duel button, My Status and {@code /duel}. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(
                currentDuel(style),
                MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())),
                MenuDialogs.text(style, text.text(text.settings().ruleMiniMessage())));
    }

    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.textBox(style, NAME_INPUT, text.text(text.settings().nameLabel()),
                typedName, NAME_MAX_LENGTH));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().sendLabel());
    }

    /** The player's own duel, when they are in one. */
    private @NotNull DialogBody currentDuel(@NotNull DialogStyle style) {
        DuelManager duels = duelHost.duelManager();
        Optional<Duel> duel = duels.duelOf(viewer);
        if (duel.isEmpty()) {
            return MenuDialogs.noLine();
        }
        return MenuDialogs.text(style, text.text(text.settings().currentDuelMiniMessage(), Map.of(
                "%opponent_name%", PlayerNames.displayName(duel.get().opponentOf(viewer)),
                "%time_left%", DurationUtil.format(duels.remainingMillis(duel.get())))));
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        DuelChallengeMenuSettings settings = text.settings();
        String name = MenuDialogs.typed(response, NAME_INPUT, NAME_MAX_LENGTH);
        typedName = name;
        if (name.isEmpty()) {
            return refused(text.text(settings.missingNameResult()));
        }
        Optional<DuelActions.Refused> refused = DuelScreens.actions(duelHost).challenge(player, name);
        if (refused.isPresent()) {
            return refused(text.refusedStatus(refused.get()));
        }
        Player target = duelHost.plugin().getServer().getPlayerExact(name);
        String targetName = target == null ? name : PlayerNames.displayName(target.getUniqueId());
        return Outcome.done(StatusLine.ok(text.text(settings.sentStatus(), Map.of("%player_name%", targetName)))).now();
    }

    private static @NotNull CompletableFuture<Outcome> refused(@NotNull Component reason) {
        return Outcome.refused(StatusLine.error(reason)).now();
    }
}
