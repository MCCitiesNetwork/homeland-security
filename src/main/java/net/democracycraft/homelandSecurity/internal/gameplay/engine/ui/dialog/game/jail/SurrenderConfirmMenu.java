package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailResult;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.SurrenderConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Confirms turning yourself in: what you are wanted for, what you will serve and where.
 * <p>
 * The values are read when the screen is built, so {@link #act} checks everything again. The world
 * keeps moving while the screen is open, and a click is never proof that the button it came from
 * was one this server showed.
 */
public class SurrenderConfirmMenu extends ConfirmScreen {

    /** Turning yourself in: this screen, {@code /surrender}, My Status's Surrender and the processing room. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.JAIL_SURRENDER;

    private static final String LOG_PREFIX = "Surrender";

    private final @NotNull Map<String, String> placeholders;
    private final @NotNull ScreenText<SurrenderConfirmMenuSettings> text;
    private final @NotNull SurrenderService surrenderService;
    private final @NotNull Region processingRoom;
    private final @NotNull Region jail;

    /** The record read when the screen was opened, which {@link #canAct} asks. The click reads it again. */
    private final @NotNull CriminalRecord record;

    /** Whether the surrender is shorter than an arrest, decided when the screen was opened. */
    private final boolean discounted;

    private SurrenderConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull SurrenderService surrenderService,
            @NotNull Map<String, String> placeholders,
            @NotNull Region processingRoom,
            @NotNull Region jail,
            @NotNull CriminalRecord record,
            boolean discounted
    ) {
        super(plugin);
        this.surrenderService = surrenderService;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.getJailMenuConfigProvider().getSurrenderConfirmMenuConfig(), placeholders);
        this.processingRoom = processingRoom;
        this.jail = jail;
        this.record = record;
        this.discounted = discounted;
    }

    /**
     * Resolves everything the screen needs and shows it at the root, or tells the player why there is
     * no screen, in chat. For the walk-in and the command, where no dialog is open.
     *
     * @param plugin         the plugin
     * @param player         the player who wants to turn themselves in
     * @param processingRoom the room they are standing in
     * @param silent         whether to say nothing when a surrender is not available. True for the
     *                       walk-in
     */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull Region processingRoom,
            boolean silent
    ) {
        open(plugin, player, processingRoom, silent, MenuNavigator.Placement.ROOT);
    }

    /**
     * The same, shown where {@code placement} says. Call it on the main thread.
     * <p>
     * The one opener for every way in, so they agree on when a surrender is offered and what it costs.
     * At the root nothing is open, so a refusal goes to chat and no loading screen goes up while the
     * record loads: the walk-in fires for every player entering every processing room. Anywhere else
     * a dialog is open and would hide chat, so My Status, which opens it {@code ON_TOP}, gets the
     * refusal as a red line on its own screen, and its Cancel goes back there.
     */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull Region processingRoom,
            boolean silent,
            MenuNavigator.@NotNull Placement placement
    ) {
        boolean onScreen = placement != MenuNavigator.Placement.ROOT;
        SurrenderService surrenderService = plugin.findSurrenderService().orElse(null);
        if (surrenderService == null) {
            // The walk-in listener is live before the jail services finish booting. Walking out and
            // back in is the retry.
            if (onScreen) {
                MenuNavigator.notReady(plugin, player, placement);
            } else if (!silent) {
                Messages.send(player, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            }
            return;
        }

        CompletableFuture<@Nullable CriminalRecord> loaded = plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(player.getUniqueId())
                .handle((record, failure) -> {
                    if (failure != null) {
                        StyledLog.error(plugin.getComponentLogger(), LOG_PREFIX,
                                "Could not resolve the record of " + player.getName()
                                        + " while opening their surrender screen: " + Failures.messageOf(failure));
                    }
                    return failure == null ? record : null;
                });

        if (onScreen) {
            MenuNavigator.show(plugin, player, placement, loaded, record ->
                    switch (decide(plugin, surrenderService, player, processingRoom, record)) {
                        case Verdict.Offer offer -> Opening.screen(offer.menu());
                        case Verdict.Refuse refuse -> Opening.refused(refuse.status());
                    });
            return;
        }

        loaded.thenAccept(record -> MenuNavigator.onMain(plugin, player, () -> {
            switch (decide(plugin, surrenderService, player, processingRoom, record)) {
                case Verdict.Offer offer -> MenuNavigator.openRoot(player, offer.menu());
                case Verdict.Refuse refuse -> {
                    if (!silent || refuse.always()) {
                        Messages.send(player, refuse.chatKey());
                    }
                }
            }
        }));
    }

    /** What opening the screen came to: the screen, or the reason there is none. */
    private sealed interface Verdict {

        record Offer(@NotNull SurrenderConfirmMenu menu) implements Verdict {
        }

        /**
         * @param chatKey the line for chat
         * @param status  the same refusal as a red line, for a screen
         * @param always  whether chat says it even for the walk-in: the station is at fault, not the player
         */
        record Refuse(@NotNull String chatKey, @NotNull StatusLine status, boolean always) implements Verdict {
        }
    }

    /** Everything a surrender needs, asked on the main thread once the record is in. */
    private static @NotNull Verdict decide(
            @NotNull HomelandSecurity plugin,
            @NotNull SurrenderService surrenderService,
            @NotNull Player player,
            @NotNull Region processingRoom,
            @Nullable CriminalRecord record
    ) {
        ScreenText<SurrenderConfirmMenuSettings> refusals =
                new ScreenText<>(plugin.getJailMenuConfigProvider().getSurrenderConfirmMenuConfig(), Map.of());
        SurrenderConfirmMenuSettings settings = refusals.settings();
        if (record == null) {
            return new Verdict.Refuse(MessageKeys.SURRENDER_FAILED,
                    StatusLine.error(refusals.text(settings.surrenderFailedText())), false);
        }

        SurrenderService.Availability availability = surrenderService.availabilityFor(player, record);
        if (availability != SurrenderService.Availability.ALLOWED) {
            return new Verdict.Refuse(messageKeyFor(availability),
                    StatusLine.error(refusals.text(settings.notAvailableText())), false);
        }

        Region jail = plugin.getJailingManager().findJailForProcessingRoom(processingRoom).orElse(null);
        if (jail == null) {
            return new Verdict.Refuse(MessageKeys.SURRENDER_NO_JAIL,
                    StatusLine.error(refusals.text(settings.noJailText())), true);
        }

        int wantedLevel = record.getWantedLevel();
        List<String> reasons = plugin.getJailingManager().getOutstandingWantedReasons(record);

        long sentenceMs = surrenderService.sentenceMsFor(player, record);
        long arrestMs = surrenderService.arrestSentenceMsFor(player, record);

        Map<String, String> placeholders = new HashMap<>(
                surrenderService.reasonPlaceholders(player, jail, wantedLevel, reasons));
        placeholders.put("%sentence%", DurationUtil.format(sentenceMs));
        placeholders.put("%arrest_sentence%", DurationUtil.format(arrestMs));

        return new Verdict.Offer(new SurrenderConfirmMenu(
                plugin, surrenderService, placeholders, processingRoom, jail, record, sentenceMs < arrestMs));
    }

    /** Turning yourself in needs {@code jail.surrender}, as {@code /surrender} does. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SurrenderConfirmMenu(plugin, surrenderService, placeholders, processingRoom, jail, record, discounted);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    /**
     * What confirming does. The saving shows only when there is one: with the multiplier at 1.0, as
     * it ships, a surrender costs exactly what an arrest does.
     */
    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        SurrenderConfirmMenuSettings settings = text.settings();
        String comparison = settings.comparisonLineMiniMessage();
        boolean showsSaving = discounted && comparison != null && !comparison.isBlank();
        return Arrays.asList(
                MenuDialogs.text(style, text.text(settings.infoLineMiniMessage())),
                MenuDialogs.text(style, text.text(settings.chargesLineMiniMessage())),
                MenuDialogs.text(style, text.text(settings.sentenceLineMiniMessage())),
                showsSaving ? MenuDialogs.text(style, text.text(comparison)) : null,
                MenuDialogs.text(style, text.text(settings.destinationLineMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmButtonLabel());
    }

    /**
     * No Surrender for a click that could only be refused: a player who has left the room, or who
     * can no longer turn themselves in, the refusals the click would give.
     */
    @Override
    protected boolean canAct(@NotNull Player viewer) {
        return refusalText(viewer) == null;
    }

    /** The line the refused surrender would give, in place of Surrender. */
    @Override
    protected @Nullable Component whyNot(@NotNull Player viewer) {
        String refusal = refusalText(viewer);
        return refusal == null ? null : text.text(refusal);
    }

    /**
     * What a click now would be refused for first, as the template of its line, or {@code null}. The
     * checks {@link #act} makes, in its order, against the record read when the screen opened.
     */
    private @Nullable String refusalText(@NotNull Player viewer) {
        SurrenderConfirmMenuSettings settings = text.settings();
        if (!stillInRoom(viewer)) {
            return settings.leftRoomText();
        }
        if (surrenderService.availabilityFor(viewer, record) != SurrenderService.Availability.ALLOWED) {
            return settings.notAvailableText();
        }
        return null;
    }

    /**
     * Whether {@code player} still stands in the room they opened this in. Confirming from outside
     * would make the screen a teleport from anywhere.
     */
    private boolean stillInRoom(@NotNull Player player) {
        var position = player.getLocation();
        return position.getWorld().getUID().equals(processingRoom.getWorldUniqueIdentifier())
                && processingRoom.getWorldGuardRegion()
                        .contains(position.getBlockX(), position.getBlockY(), position.getBlockZ());
    }

    /** Cancel reads "Not yet" here: this is a choice to put off, not to abandon. */
    @Override
    protected @NotNull MenuButton exit(@NotNull DialogStyle style, boolean offered) {
        return MenuDialogs.cancelExit(style, text.text(text.settings().cancelButtonLabel()));
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        SurrenderConfirmMenuSettings settings = text.settings();

        if (!stillInRoom(player)) {
            return refused(settings.leftRoomText());
        }

        return plugin.getPlayerRecordManager().getOrCreateCriminalRecord(player.getUniqueId())
                .thenApplyAsync(current -> {
                    // Everything the button was built on, asked again at the click. Runs on the main
                    // thread: the surrender moves the player.
                    if (surrenderService.availabilityFor(player, current) != SurrenderService.Availability.ALLOWED) {
                        return refusal(settings.notAvailableText());
                    }
                    List<String> reasons = plugin.getJailingManager().getOutstandingWantedReasons(current);
                    JailResult result = surrenderService.surrender(player, jail, current, reasons);
                    if (!result.success()) {
                        // The jailing says why in chat, and trying again changes nothing: the screen
                        // closes so the reason can be read under this line.
                        player.sendMessage(text.text(settings.surrenderFailedText()));
                        return null;
                    }

                    // They are in jail now, in the world: the screen stays closed.
                    String confirmation = settings.surrenderedMiniMessage();
                    if (confirmation != null && !confirmation.isBlank()) {
                        player.sendMessage(text.text(confirmation));
                    }
                    return null;
                }, mainThread(player))
                .exceptionally(failure -> {
                    StyledLog.error(plugin.getComponentLogger(), LOG_PREFIX,
                            "Could not resolve the record of " + player.getName()
                                    + " while they were turning themselves in: " + Failures.messageOf(failure));
                    return refusal(settings.surrenderFailedText());
                });
    }

    private @NotNull CompletableFuture<@Nullable Outcome> refused(@NotNull String template) {
        return CompletableFuture.completedFuture(refusal(template));
    }

    /** Shows the screen again with a red line at the top. */
    private @NotNull Outcome refusal(@NotNull String template) {
        return Outcome.refused(StatusLine.error(text.text(template)));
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
