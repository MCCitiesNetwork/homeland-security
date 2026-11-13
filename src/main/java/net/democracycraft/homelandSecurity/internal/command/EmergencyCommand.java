package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardMenu;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.target.CorpseTargetResolver;
import net.democracycraft.homelandSecurity.internal.service.EmergencyReporting;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.UUIDParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code /hs emergency} - files an emergency report from a corpse, and reviews the ones already
 * filed.
 * <p>
 * The two shortcuts players actually use, {@code /911} and {@code /cases}, are built here too from
 * {@link #shortcutCommands(CommandManager)}. They share the very handler methods the subcommands
 * run, so the short name and the long one cannot drift apart - which is the whole point the old
 * {@code ShortcutCommand} existed to serve, now expressed as two builders over one handler instead
 * of a dispatch back through the parent command's string parsing.
 */
public final class EmergencyCommand implements HomelandSecurityCommandBean {

    private final @NotNull HomelandSecurity plugin;

    /**
     * Built lazily: constructing it eagerly would let a missing or invalid emergency-targeting
     * config throw while the command tree is being registered, taking every command down with it.
     */
    private @Nullable CorpseTargetResolver corpseTargetResolver;

    public EmergencyCommand(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> emergency = builder.literal("emergency");

        return List.of(
                emergency.literal("submit")
                        .commandDescription(Description.of("Report the body you are looking at, or your own death if you just respawned"))
                        .permission(HomelandSecurityPermission.EMERGENCY_SEND.getPermission())
                        .handler(this::submit)
                        .build(),
                emergency.literal("list")
                        .commandDescription(Description.of("List every emergency report on file"))
                        .permission(HomelandSecurityPermission.DETECTIVE.getPermission())
                        .handler(this::list)
                        .build(),
                // "open" was an undocumented alias of "menu" in the old module; keeping it an alias
                // rather than a second node means it never becomes a separate command to maintain.
                emergency.literal("menu", "open")
                        .commandDescription(Description.of("Open the emergency reports menu"))
                        .permission(InvestigationCommand.caseBoardPermission())
                        .handler(this::menu)
                        .build(),
                emergency.literal("view")
                        .required("report", UUIDParser.uuidParser())
                        .commandDescription(Description.of("Show one emergency report"))
                        .permission(HomelandSecurityPermission.EMERGENCY_REPORT_VIEW.getPermission())
                        .handler(this::view)
                        .build()
        );
    }

    /**
     * The two top-level names that stand in for a subcommand of {@code /hs emergency}.
     * <p>
     * They are roots of their own rather than aliases, so they need the manager the tree is being
     * registered with rather than the {@code /hs} builder every other bean receives.
     *
     * @param manager the manager these commands will be registered with
     * @return {@code /911} and {@code /cases}, ready to hand to {@link CommandManager#command}
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        return List.of(
                manager.commandBuilder("911")
                        .commandDescription(Description.of("Report the body you are aiming at, or your own death if you just respawned"))
                        .permission(HomelandSecurityPermission.EMERGENCY_SEND.getPermission())
                        .handler(this::submit)
                        .build(),
                manager.commandBuilder("cases")
                        .commandDescription(Description.of("Open the emergency reports menu"))
                        .permission(InvestigationCommand.caseBoardPermission())
                        .handler(this::menu)
                        .build()
        );
    }

    private void submit(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.EMERGENCY_SUBMIT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        CorpseTargetResolver targetResolver = resolver(player);
        if (targetResolver == null) {
            return;
        }

        // A body in view is the usual call, and the victim's own death is the fallback: they cannot
        // look at their own corpse from the respawn point, and their killer has no reason to dial.
        targetResolver.resolve(player)
                .<Investigation<?, ?>>map(corpseCase -> corpseCase)
                .or(() -> plugin.getOwnDeathTargetResolver().resolve(player))
                .ifPresentOrElse(
                        investigation -> report(player, investigation),
                        () -> Messages.send(player, plugin.getOwnDeathTargetResolver().hasMissedWindow(player)
                                ? MessageKeys.EMERGENCY_SELF_REPORT_EXPIRED
                                : MessageKeys.EMERGENCY_NO_CORPSE_TARGETED));
    }

    /**
     * Files the report and tells the player how it went.
     * <p>
     * The status rules live in {@code EmergencyManager}, which says its own piece about a case that
     * is already claimed or closed - hence the silence on a {@code null} report here.
     */
    private void report(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        EmergencyReporting.submit(plugin, player, investigation);
    }

    private void list(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        emergencyManager().getAllReports().thenAccept(reports -> {
            Messages.send(sender, MessageKeys.EMERGENCY_LIST_HEADER,
                    Messages.value("count", String.valueOf(reports.size())));
            for (EmergencyReportDto dto : reports) {
                Messages.send(sender, MessageKeys.EMERGENCY_LIST_ENTRY,
                        Messages.value("reference", CaseReference.of(dto.id())),
                        Messages.value("case", CaseReference.of(dto.investigationId())),
                        Messages.value("reporter", PlayerNames.displayName(dto.reporterId())));
            }
        });
    }

    private void menu(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.EMERGENCY_MENU_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        // Before the cases have loaded, the board shows the not-ready line instead of opening.
        CaseBoardMenu.open(player, plugin);
    }

    private void view(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        UUID reportId = context.get("report");

        emergencyManager().getReport(reportId)
                .thenAccept(dto -> {
                    // The report, its case and its reporter are all ids, and the timestamp epoch
                    // milliseconds. CaseReference, PlayerNames and DisplayValues each already exist
                    // to keep those off a player's screen.
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_HEADER,
                            Messages.value("reference", CaseReference.of(dto.id())));
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_CASE,
                            Messages.value("case", CaseReference.of(dto.investigationId())));
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_REPORTER,
                            Messages.value("reporter", PlayerNames.displayName(dto.reporterId())));
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_CREATED,
                            Messages.value("created", DisplayValues.since(dto.createdAtEpochMs())));
                })
                .exceptionally(_ -> {
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_NOT_FOUND,
                            Messages.value("reference", CaseReference.of(reportId)));
                    return null;
                });
    }

    /**
     * Resolved per invocation rather than held from construction: the command tree is built during
     * enable, before the database-backed managers exist, so asking for one that early would throw.
     */
    private @NotNull EmergencyManager emergencyManager() {
        return plugin.getEmergencyManager();
    }

    private @Nullable CorpseTargetResolver resolver(@NotNull Player player) {
        if (corpseTargetResolver == null) {
            try {
                corpseTargetResolver = new CorpseTargetResolver(plugin);
            } catch (IllegalStateException | IllegalArgumentException notReady) {
                Messages.send(player, MessageKeys.EMERGENCY_TARGETING_UNAVAILABLE,
                        Messages.value("error", notReady.getMessage()));
                return null;
            }
        }
        return corpseTargetResolver;
    }
}
