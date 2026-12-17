package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandSuggestions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * {@code /hs emergency} - files an emergency report from a corpse, and reviews the ones already
 * filed.
 * <p>
 * The two shortcuts players actually use, {@code /911} and {@code /cases}, are added here too. They
 * share the very handler methods the subcommands run, so the short name and the long one cannot
 * drift apart.
 */
public final class EmergencyCommand {

    private static final @NotNull String REPORT = "report";

    /** What {@code /hs emergency menu} does, which is also what the server's {@code /help} says of {@code /cases}. */
    private static final @NotNull String MENU_DESCRIPTION = "Open the emergency reports menu";

    private EmergencyCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull EmergencyHost plugin) {
        // Reads the targeting config when it resolves, so building it here cannot fail before the config has loaded.
        CorpseTargetResolver resolver = new CorpseTargetResolver(plugin::investigationManager, plugin::emergencyTargetingConfig);
        Command<CommandSourceStack> submit = context -> submit(plugin, resolver, context);
        Command<CommandSourceStack> menu = context -> menu(plugin, context);
        Predicate<CommandSourceStack> mayOpenBoard = CommandGates.anyOf(CaseBoardMenu.PERMISSIONS);

        commands.hs().then(Commands.literal("emergency")
                .then(Commands.literal("submit")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.EMERGENCY_SEND))
                        .executes(submit))
                .then(Commands.literal("list")
                        .requires(CommandGates.anyOf(EmergencyCallsMenu.PERMISSIONS))
                        .executes(context -> list(plugin, context)))
                // "open" was an undocumented alias of "menu" in the old module; keeping it an alias
                // rather than a second node means it never becomes a separate command to maintain.
                .then(Commands.literal("menu")
                        .requires(mayOpenBoard)
                        .executes(menu))
                .then(Commands.literal("open")
                        .requires(mayOpenBoard)
                        .executes(menu))
                .then(Commands.literal("view")
                        .requires(CommandGates.anyOf(EmergencyCallsMenu.PERMISSIONS))
                        // The reference the list shows. It was the report's full id, which no line
                        // and no screen ever shows, so nobody could type it.
                        .then(Commands.argument(REPORT, StringArgumentType.word())
                                .suggests(CommandSuggestions.of((sender, typed) -> references(plugin, typed)))
                                .executes(context -> view(plugin, context)))));

        commands.root("911", "Report the body you are aiming at, or your own death if you just respawned")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.EMERGENCY_SEND))
                .executes(submit);
        commands.root("cases", MENU_DESCRIPTION)
                .requires(mayOpenBoard)
                .executes(menu);

        commands.help("/hs emergency submit", "Report the body you are looking at, or your own death if you just respawned",
                HomelandSecurityPermission.EMERGENCY_SEND).playersOnly();
        commands.help("/hs emergency list", "List every emergency report on file", EmergencyCallsMenu.PERMISSIONS);
        commands.help("/hs emergency menu", MENU_DESCRIPTION, CaseBoardMenu.PERMISSIONS).playersOnly();
        commands.help("/hs emergency view <report>", "Show one emergency report", EmergencyCallsMenu.PERMISSIONS);
    }

    private static int submit(
            @NotNull EmergencyHost plugin, @NotNull CorpseTargetResolver resolver, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.EMERGENCY_SUBMIT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        Optional<MurderInvestigation> inView;
        try {
            inView = resolver.resolve(player);
        } catch (IllegalStateException | IllegalArgumentException notReady) {
            Messages.send(player, MessageKeys.EMERGENCY_TARGETING_UNAVAILABLE,
                    Messages.value("error", Objects.requireNonNullElse(notReady.getMessage(), "")));
            return Command.SINGLE_SUCCESS;
        }

        // A body in view is the usual call, and the victim's own death is the fallback: they cannot
        // look at their own corpse from the respawn point, and their killer has no reason to dial.
        inView
                .<Investigation<?, ?>>map(corpseCase -> corpseCase)
                .or(() -> plugin.ownDeathTargetResolver().resolve(player))
                .ifPresentOrElse(
                        investigation -> report(plugin, player, investigation),
                        () -> Messages.send(player, plugin.ownDeathTargetResolver().hasMissedWindow(player)
                                ? MessageKeys.EMERGENCY_SELF_REPORT_EXPIRED
                                : MessageKeys.EMERGENCY_NO_CORPSE_TARGETED));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Files the report and tells the player how it went.
     * <p>
     * The status rules live in {@code EmergencyManager}, which says its own piece about a case that
     * is already claimed or closed - hence the silence on a {@code null} report here.
     */
    private static void report(@NotNull EmergencyHost plugin, @NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        EmergencyReporting.submit(plugin::emergencyManager, player, investigation);
    }

    private static int list(@NotNull EmergencyHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Optional<EmergencyManager> manager = plugin.findEmergencyManager();
        if (manager.isEmpty()) {
            Messages.send(sender, MessageKeys.EMERGENCY_NOT_READY);
            return Command.SINGLE_SUCCESS;
        }
        manager.get().allReports().thenAccept(reports -> {
            Messages.send(sender, MessageKeys.EMERGENCY_LIST_HEADER,
                    Messages.value("count", String.valueOf(reports.size())));
            for (EmergencyReportDto dto : reports) {
                Messages.send(sender, MessageKeys.EMERGENCY_LIST_ENTRY,
                        Messages.value("reference", CaseReference.label(dto.id())),
                        Messages.value("case", CaseReference.label(dto.investigationId())),
                        Messages.value("reporter", PlayerNames.displayName(dto.reporterId())));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int menu(@NotNull EmergencyHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.EMERGENCY_MENU_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        // Before the cases have loaded, the board shows the not-ready line instead of opening.
        CaseBoardMenu.open(player, plugin);
        return Command.SINGLE_SUCCESS;
    }

    private static int view(@NotNull EmergencyHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String typed = CommandArguments.string(context, REPORT);

        Optional<EmergencyManager> manager = plugin.findEmergencyManager();
        if (manager.isEmpty()) {
            Messages.send(sender, MessageKeys.EMERGENCY_NOT_READY);
            return Command.SINGLE_SUCCESS;
        }
        manager.get().allReports()
                .thenAccept(reports -> tellOf(sender, typed, EmergencyReports.find(reports, typed)))
                .exceptionally(failure -> {
                    Messages.send(sender, MessageKeys.EMERGENCY_REPORT_LOOKUP_FAILED,
                            Messages.value("error", Failures.messageOf(failure)));
                    return null;
                });
        return Command.SINGLE_SUCCESS;
    }

    /** Describes the one report found, or says there is none or that the reference fits several. */
    private static void tellOf(@NotNull CommandSender sender, @NotNull String typed,
                               @NotNull List<EmergencyReportDto> found) {
        if (found.isEmpty()) {
            Messages.send(sender, MessageKeys.EMERGENCY_REPORT_NOT_FOUND, Messages.value("reference", typed));
        } else if (found.size() > 1) {
            Messages.send(sender, MessageKeys.EMERGENCY_REPORT_AMBIGUOUS, Messages.value("reference", typed),
                    Messages.value("count", String.valueOf(found.size())));
        } else {
            describe(sender, found.getFirst());
        }
    }

    private static void describe(@NotNull CommandSender sender, @NotNull EmergencyReportDto dto) {
        // The report, its case and its reporter are all ids, and the timestamp epoch
        // milliseconds. CaseReference, PlayerNames and DisplayValues each already exist
        // to keep those off a player's screen.
        Messages.send(sender, MessageKeys.EMERGENCY_REPORT_HEADER,
                Messages.value("reference", CaseReference.label(dto.id())));
        Messages.send(sender, MessageKeys.EMERGENCY_REPORT_CASE,
                Messages.value("case", CaseReference.label(dto.investigationId())));
        Messages.send(sender, MessageKeys.EMERGENCY_REPORT_REPORTER,
                Messages.value("reporter", PlayerNames.displayName(dto.reporterId())));
        Messages.send(sender, MessageKeys.EMERGENCY_REPORT_CREATED,
                Messages.value("created", DisplayValues.since(dto.createdAtEpochMs())));
    }

    /**
     * The references of the reports on file that start with what was typed, to offer as it is typed.
     * Reports are held in memory, so this is every report there is. The same rule as the command's own
     * lookup ({@link CaseReference#matches}) decides which fit, so a completion and a lookup agree.
     */
    private static @NotNull List<String> references(@NotNull EmergencyHost plugin, @NotNull String typed) {
        return plugin.findEmergencyManager()
                .map(manager -> manager.allReports().getNow(List.of()).stream()
                        .filter(report -> CaseReference.matches(report.id(), typed))
                        .map(report -> CaseReference.of(report.id()))
                        .toList())
                .orElse(List.of());
    }
}
