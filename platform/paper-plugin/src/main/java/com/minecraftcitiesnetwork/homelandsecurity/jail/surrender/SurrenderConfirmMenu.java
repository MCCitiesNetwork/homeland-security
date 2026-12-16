package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailRefusals;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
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
 * Confirms turning yourself in: what you are wanted for, what you will serve and where.
 * <p>
 * The values are read when the screen is built, so {@link #act} checks everything again. The world
 * keeps moving while the screen is open, and a click is never proof that the button it came from
 * was one this server showed.
 */
public class SurrenderConfirmMenu extends ConfirmScreen {

    /** Turning yourself in: this screen, {@code /surrender}, My Status's Surrender and the processing room. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.JAIL_SURRENDER;

    private static final @NotNull String LOG_PREFIX = "Surrender";

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull JailHost jailHost;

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
            @NotNull JailHost plugin,
            @NotNull SurrenderService surrenderService,
            @NotNull Map<String, String> placeholders,
            @NotNull Region processingRoom,
            @NotNull Region jail,
            @NotNull CriminalRecord record,
            boolean discounted
    ) {
        super(plugin);
        this.jailHost = plugin;
        this.surrenderService = surrenderService;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().surrenderConfirmMenuConfig(), placeholders);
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
            @NotNull JailHost plugin,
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
            @NotNull JailHost plugin,
            @NotNull Player player,
            @NotNull Region processingRoom,
            boolean silent,
            MenuNavigator.@NotNull Placement placement
    ) {
        boolean onScreen = placement != MenuNavigator.Placement.ROOT;
        Optional<SurrenderService> surrenderServiceFound = plugin.findSurrenderService();
        if (surrenderServiceFound.isEmpty()) {
            // The walk-in listener is live before the jail services finish booting. Walking out and
            // back in is the retry.
            if (onScreen) {
                MenuNavigator.notReady(plugin, player, placement);
            } else if (!silent) {
                Messages.send(player, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            }
            return;
        }
        SurrenderService surrenderService = surrenderServiceFound.orElseThrow();

        CompletableFuture<Optional<CriminalRecord>> loaded = plugin.playerRecordManager()
                .getOrCreateCriminalRecord(player.getUniqueId())
                .handle((record, failure) -> {
                    if (failure != null) {
                        StyledLog.error(plugin.plugin().getLogger(), LOG_PREFIX,
                                "Could not resolve the record of " + player.getName()
                                        + " while opening their surrender screen", Failures.unwrap(failure));
                    }
                    return failure == null ? Optional.ofNullable(record) : Optional.<CriminalRecord>empty();
                });

        if (onScreen) {
            MenuNavigator.show(plugin, player, placement, loaded, record ->
                    switch (verdict(plugin, surrenderService, player, processingRoom, record)) {
                        case Verdict.Offer offer -> Opening.screen(offer.menu());
                        case Verdict.Refuse refuse -> Opening.refused(refuse.status());
                    });
            return;
        }

        loaded.thenAccept(record -> MenuNavigator.onMain(plugin.plugin(), player, () -> {
            switch (verdict(plugin, surrenderService, player, processingRoom, record)) {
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

    /** What the record read, or that it could not be read, comes to. */
    private static @NotNull Verdict verdict(
            @NotNull JailHost plugin,
            @NotNull SurrenderService surrenderService,
            @NotNull Player player,
            @NotNull Region processingRoom,
            @NotNull Optional<CriminalRecord> record
    ) {
        return record.map(read -> decide(plugin, surrenderService, player, processingRoom, read))
                .orElseGet(() -> unreadable(plugin));
    }

    /** The record could not be read: the surrender failed. */
    private static @NotNull Verdict unreadable(@NotNull JailHost plugin) {
        ScreenText<SurrenderConfirmMenuSettings> refusals =
                new ScreenText<>(plugin.jailMenuConfigProvider().surrenderConfirmMenuConfig(), Map.of());
        return new Verdict.Refuse(MessageKeys.SURRENDER_FAILED,
                StatusLine.error(refusals.text(refusals.settings().surrenderFailedText())), false);
    }

    /** Everything a surrender needs, asked on the main thread once the record is in. */
    private static @NotNull Verdict decide(
            @NotNull JailHost plugin,
            @NotNull SurrenderService surrenderService,
            @NotNull Player player,
            @NotNull Region processingRoom,
            @NotNull CriminalRecord record
    ) {
        ScreenText<SurrenderConfirmMenuSettings> refusals =
                new ScreenText<>(plugin.jailMenuConfigProvider().surrenderConfirmMenuConfig(), Map.of());
        SurrenderConfirmMenuSettings settings = refusals.settings();

        SurrenderService.Availability availability = surrenderService.availabilityFor(player, record);
        if (availability != SurrenderService.Availability.ALLOWED) {
            return new Verdict.Refuse(messageKeyFor(availability),
                    StatusLine.error(refusals.text(settings.notAvailableText())), false);
        }

        Optional<Region> jailFound = plugin.jailingManager().findJailForProcessingRoom(processingRoom);
        if (jailFound.isEmpty()) {
            return new Verdict.Refuse(MessageKeys.SURRENDER_NO_JAIL,
                    StatusLine.error(refusals.text(settings.noJailText())), true);
        }
        Region jail = jailFound.orElseThrow();

        int wantedLevel = record.wantedLevel();
        List<String> reasons = plugin.jailingManager().getOutstandingWantedReasons(record);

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
        return new SurrenderConfirmMenu(jailHost, surrenderService, placeholders, processingRoom, jail, record, discounted);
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
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        SurrenderConfirmMenuSettings settings = text.settings();
        String comparison = settings.comparisonLineMiniMessage();
        boolean showsSaving = discounted && comparison != null && !comparison.isBlank();
        return List.of(
                MenuDialogs.text(style, text.text(settings.infoLineMiniMessage())),
                MenuDialogs.text(style, text.text(settings.chargesLineMiniMessage())),
                MenuDialogs.text(style, text.text(settings.sentenceLineMiniMessage())),
                showsSaving ? MenuDialogs.text(style, text.text(comparison)) : MenuDialogs.noLine(),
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
        return refusalText(viewer).isEmpty();
    }

    /** The line the refused surrender would give, in place of Surrender. */
    @Override
    protected @NotNull Optional<Component> whyNot(@NotNull Player viewer) {
        return refusalText(viewer).filter(line -> !line.isBlank()).map(text::text);
    }

    /**
     * What a click now would be refused for first, as the template of its line, or empty. The
     * checks {@link #act} makes, in its order, against the record read when the screen opened. A
     * blank line still refuses: it only shows no reason.
     */
    private @NotNull Optional<String> refusalText(@NotNull Player viewer) {
        SurrenderConfirmMenuSettings settings = text.settings();
        if (!stillInRoom(viewer)) {
            return Optional.of(settings.leftRoomText());
        }
        if (surrenderService.availabilityFor(viewer, record) != SurrenderService.Availability.ALLOWED) {
            return Optional.of(settings.notAvailableText());
        }
        return Optional.empty();
    }

    /**
     * Whether {@code player} still stands in the room they opened this in. Confirming from outside
     * would make the screen a teleport from anywhere.
     */
    private boolean stillInRoom(@NotNull Player player) {
        var position = Positions.of(player);
        return position.getWorld().getUID().equals(processingRoom.worldUniqueIdentifier())
                && processingRoom.worldGuardRegion()
                        .contains(position.getBlockX(), position.getBlockY(), position.getBlockZ());
    }

    /** Cancel reads "Not yet" here: this is a choice to put off, not to abandon. */
    @Override
    protected @NotNull MenuButton exit(@NotNull DialogStyle style, boolean offered) {
        return MenuDialogs.cancelExit(style, text.text(text.settings().cancelButtonLabel()));
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        SurrenderConfirmMenuSettings settings = text.settings();

        if (!stillInRoom(player)) {
            return refused(settings.leftRoomText());
        }

        return jailHost.playerRecordManager().getOrCreateCriminalRecord(player.getUniqueId())
                .thenApplyAsync(current -> {
                    // Everything the button was built on, asked again at the click. Runs on the main
                    // thread: the surrender moves the player.
                    if (surrenderService.availabilityFor(player, current) != SurrenderService.Availability.ALLOWED) {
                        return refusal(settings.notAvailableText());
                    }
                    List<String> reasons = jailHost.jailingManager().getOutstandingWantedReasons(current);
                    JailResult result = surrenderService.surrender(player, jail, current, reasons);
                    switch (result) {
                        case JailResult.Refused refusal -> {
                            // Refused before they moved. The jail says why in chat, behind the dialog, so
                            // the screen says it too.
                            return Outcome.refused(StatusLine.error(JailRefusals.line(
                                    refusal, jail, player.getName(), jailHost.jailNotificationConfig(), text.text(settings.surrenderFailedText()))));
                        }
                        case JailResult.Jailed _ -> {
                        }
                    }

                    // They are in jail now, in the world: the screen stays closed.
                    String confirmation = settings.surrenderedMiniMessage();
                    if (confirmation != null && !confirmation.isBlank()) {
                        player.sendMessage(text.text(confirmation));
                    }
                    return Outcome.inWorld();
                }, mainThread(player))
                .exceptionally(failure -> {
                    StyledLog.error(jailHost.plugin().getLogger(), LOG_PREFIX,
                            "Could not resolve the record of " + player.getName()
                                    + " while they were turning themselves in", Failures.unwrap(failure));
                    return refusal(settings.surrenderFailedText());
                });
    }

    private @NotNull CompletableFuture<Outcome> refused(@NotNull String template) {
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
