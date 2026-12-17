package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.InvestigationArgument;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.CaseAdministration;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /hs admin investigation ...} - the staff view of a case: its status, who is on it, how far
 * they have got, and deleting it outright.
 * <p>
 * The old sub-module carried a hand-rolled quoted-title scanner ({@code parseTitle} plus
 * {@code getTitleEndIndex}) because a title has spaces and the flat argument array had no idea where
 * one ended. Every branch then re-derived the same offsets from it, and a private
 * {@code findInvestigation} duplicated what the shared
 * {@link InvestigationArgument}
 * already does. Declaring the case as one argument removes both: Brigadier knows where the argument
 * ends, and the argument that completes it is the argument that resolves it.
 */
public final class InvestigationAdminCommand {

    private static final @NotNull String CASE = "case";
    private static final @NotNull String STATUS = "status";
    private static final @NotNull String PLAYER = "player";
    private static final @NotNull String AMOUNT = "amount";

    /** How {@code progress} folds the amount into the detective's current score. */
    private enum ProgressOperation { ADD, REMOVE, SET }

    private InvestigationAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(tree(plugin));
        help(commands);
    }

    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> tree(@NotNull AdminHost plugin) {
        InvestigationArgument cases = InvestigationArgument.any(plugin);
        return Commands.literal("investigation")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                .then(Commands.literal("clues")
                        .then(cases.node(CASE)
                                .executes(context -> executeClues(plugin, cases, context))))
                .then(Commands.literal("status")
                        .then(cases.node(CASE)
                                .then(CommandArguments.enumNode(STATUS, InvestigationStatus.class)
                                        .executes(context -> executeStatus(plugin, cases, context)))))
                .then(Commands.literal("delete")
                        .then(cases.node(CASE)
                                .executes(context -> deleteWarning(plugin, cases, context))
                                .then(Commands.literal("confirm")
                                        .executes(context -> deleteConfirmed(plugin, cases, context)))))
                .then(progress(plugin, cases))
                .then(Commands.literal("unbrush")
                        .then(cases.node(CASE)
                                .then(Commands.argument(PLAYER, StringArgumentType.word())
                                        .suggests(CommandPlayers.onlineNames())
                                        .executes(context -> executeUnbrush(plugin, cases, context)))))
                .then(Commands.literal("detective")
                        .then(cases.node(CASE)
                                .then(Commands.literal("add")
                                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                                .suggests(CommandPlayers.onlineNames())
                                                .executes(context -> executeDetectiveAdd(plugin, cases, context))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                                .suggests(CommandPlayers.onlineNames())
                                                .executes(context -> executeDetectiveRemove(plugin, cases, context))))));
    }

    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> progress(
            @NotNull AdminHost plugin, @NotNull InvestigationArgument cases) {
        return Commands.literal("progress")
                .then(cases.node(CASE)
                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNames())
                                .then(progressOperation(plugin, cases, ProgressOperation.ADD))
                                .then(progressOperation(plugin, cases, ProgressOperation.REMOVE))
                                .then(progressOperation(plugin, cases, ProgressOperation.SET))));
    }

    private static void help(@NotNull CommandRegistration commands) {
        HomelandSecurityPermission admin = HomelandSecurityPermission.ADMIN_TOOLS;
        commands.help("/hs admin investigation clues <case>", "Gives you the item clues of a case", admin).playersOnly();
        commands.help("/hs admin investigation status <case> <status>", "Sets a case's status", admin);
        commands.help("/hs admin investigation delete <case>", "Shows what deleting a case would destroy", admin);
        commands.help("/hs admin investigation delete <case> confirm",
                "Permanently deletes a case and everything it owns", admin);
        commands.help("/hs admin investigation progress <case> <player> add <amount>",
                "Adjusts a detective's progress on a case", admin);
        commands.help("/hs admin investigation progress <case> <player> remove <amount>",
                "Adjusts a detective's progress on a case", admin);
        commands.help("/hs admin investigation progress <case> <player> set <amount>",
                "Adjusts a detective's progress on a case", admin);
        commands.help("/hs admin investigation unbrush <case> <player>",
                "Clears the clues a detective brushed out of a case, so their next search buries them again", admin);
        commands.help("/hs admin investigation detective <case> add <player>",
                "Assigns a detective to a case", admin);
        commands.help("/hs admin investigation detective <case> remove <player>",
                "Takes a detective off a case", admin);
    }

    // Clues

    private static int executeClues(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player admin = asPlayer.get();

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        if (!(found.get() instanceof MurderInvestigation murder)) {
            Messages.send(admin, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
            return Command.SINGLE_SUCCESS;
        }

        int given = CaseAdministration.giveItemClues(murder, admin);
        if (given == 0) {
            Messages.send(admin, MessageKeys.ADMIN_CLUES_NONE);
            return Command.SINGLE_SUCCESS;
        }
        Messages.send(admin, MessageKeys.ADMIN_CLUES_GIVEN, Messages.value("count", String.valueOf(given)));
        return Command.SINGLE_SUCCESS;
    }

    // Status

    private static int executeStatus(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        // Status is the one action gated beyond ADMIN_TOOLS. It stays a handler check rather than a
        // node requirement so the sub-module's own refusal message survives; the server's generic
        // unknown-command text would drop it.
        if (!HomelandSecurityPermission.INVESTIGATION_STATUS.has(sender)) {
            Messages.send(sender, MessageKeys.ADMIN_INV_STATUS_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        Optional<Investigation<?, ?>> investigation = cases.resolveOrTell(context, CASE);
        if (investigation.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<InvestigationStatus> status = CommandArguments.enumOrTell(context, STATUS, InvestigationStatus.class);
        if (status.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        InvestigationStatus newStatus = status.get();

        administration(plugin).setStatus(investigation.get(), newStatus);
        Messages.send(sender, MessageKeys.ADMIN_INV_STATUS_UPDATED,
                Messages.value("case", CaseReference.label(investigation.get().uniqueIdentifier())),
                Messages.markup("status", DisplayValues.statusComponent(newStatus)));
        return Command.SINGLE_SUCCESS;
    }

    // Delete
    // /hs admin investigation delete <case> confirm

    /**
     * The bare form, which never deletes anything: it prints what would be lost and asks for the
     * trailing token. Deletion lives on {@link #deleteConfirmed} alone, so the only way to reach it
     * is to type {@code confirm} - the token is a literal in the command tree, not a string the
     * handler inspects, and there is no path from this node to the destructive one.
     */
    private static int deleteWarning(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Investigation<?, ?> investigation = found.get();
        Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_WARNING,
                Messages.markup("title", investigation.title()),
                Messages.markup("status", DisplayValues.statusComponent(investigation.status())),
                Messages.value("detectives", String.valueOf(investigation.detectives().size())),
                Messages.value("clues", String.valueOf(investigation.clues().size())));
        previewRecords(plugin, sender, investigation);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Says what the deletion would take off criminal records, then asks for the confirm. The hint
     * waits for the preview so it stays the last line, and is sent even when the preview fails:
     * the deletion itself does not depend on it.
     */
    private static void previewRecords(@NotNull AdminHost plugin, @NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        Optional<CaseRecordEraser> eraser = plugin.findCaseRecordEraser();
        if (eraser.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_CONFIRM_HINT);
            return;
        }

        eraser.get().preview(investigation).whenComplete((preview, throwable) -> {
            if (throwable == null && !preview.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_RECORDS_PREVIEW,
                        Messages.value("charges", String.valueOf(preview.charges())),
                        Messages.value("jailings", String.valueOf(preview.jailings())),
                        Messages.value("players", String.valueOf(preview.players())),
                        Messages.value("released", String.valueOf(preview.released())));
                if (preview.fineCents() > 0L) {
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_RECORDS_FINES,
                            Messages.value("amount", Cents.format(plugin.payoutService(), preview.fineCents())));
                }
                preview.keptJailings().forEach(kept -> sendKeptJailing(sender, kept));
            }
            Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_CONFIRM_HINT);
        });
    }

    private static void sendKeptJailing(@NotNull CommandSender sender, @NotNull CaseRecordEraser.KeptJailingRow kept) {
        Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_KEPT_JAILING,
                Messages.value("player", PlayerNames.displayName(kept.player())),
                Messages.value("date", DisplayValues.dateTime(kept.jailedAtEpochMs())),
                Messages.value("minutes", String.valueOf(kept.minutesRemoved())));
    }

    private static int deleteConfirmed(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        cases.resolveOrTell(context, CASE)
                .ifPresent(investigation -> deleteInvestigation(plugin, sender, investigation));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Deletes an investigation outright: every trace in the world (minigame, scene, borders,
     * displays, brushable blocks, corpse NPC), every runtime index, every database row (the base
     * row's foreign keys cascade over the subtype, fights, attacks, clues and detectives), and the
     * charges and jailings it left on criminal records. Irreversible, hence the mandatory trailing
     * confirm.
     */
    private static void deleteInvestigation(@NotNull AdminHost plugin, @NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        CaseAdministration.Deletion deletion = administration(plugin).delete(investigation);
        deletion.records().ifPresentOrElse(
                records -> reportRecords(sender, records),
                () -> Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASE_FAILED,
                        Messages.value("error", "the records or the jail are still starting up")));
        deletion.rows()
                .thenRun(() -> Messages.send(sender, MessageKeys.ADMIN_INV_DELETED))
                .exceptionally(ex -> {
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_ROWS_FAILED, Messages.value("error", Failures.messageOf(ex)));
                    return null;
                });
    }

    /**
     * Reports what came off the criminal records the case touched - its charges, the jailings that
     * answered only for it, and the case's part of jailings that also answered for something else -
     * and what was kept.
     *
     * @param records the erasure
     */
    private static void reportRecords(@NotNull CommandSender sender,
                                      @NotNull CompletableFuture<CaseRecordEraser.Outcome> records) {
        records.whenComplete((outcome, throwable) -> {
            if (throwable != null) {
                Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASE_FAILED, Messages.value("error", Failures.messageOf(throwable)));
                return;
            }

            Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASED,
                    Messages.value("charges", String.valueOf(outcome.charges())),
                    Messages.value("jailings", String.valueOf(outcome.jailings())),
                    Messages.value("released", String.valueOf(outcome.released())));

            for (CaseRecordEraser.KeptJailingReport kept : outcome.kept()) {
                sendKeptJailing(sender, kept.row());
                if (kept.reasonsNotFound() > 0) {
                    Messages.send(sender, MessageKeys.ADMIN_INV_KEPT_JAILING_REASON_NOT_FOUND,
                            Messages.value("player", PlayerNames.displayName(kept.player())),
                            Messages.value("date", DisplayValues.dateTime(kept.jailedAtEpochMs())),
                            Messages.value("count", String.valueOf(kept.reasonsNotFound())));
                }
            }
        });
    }

    // Progress
    // /hs admin investigation progress <case> <player> <add|remove|set> <amount>

    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> progressOperation(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull ProgressOperation operation) {
        return Commands.literal(operation.name().toLowerCase(Locale.ROOT))
                .then(Commands.argument(AMOUNT, IntegerArgumentType.integer())
                        .executes(context -> executeProgress(plugin, cases, context, operation)));
    }

    private static int executeProgress(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context,
            @NotNull ProgressOperation operation) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Investigation<?, ?> investigation = found.get();
        String playerArg = CommandArguments.string(context, PLAYER);
        int amount = CommandArguments.integer(context, AMOUNT);

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            UUID uuid = target.uniqueIdentifier();

            if (!investigation.isDetective(uuid)) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NOT_ON_CASE);
                return;
            }

            int currentProgress = investigation.getDetectiveProgress(uuid);
            int newProgress = switch (operation) {
                case ADD -> currentProgress + amount;
                case REMOVE -> Math.max(0, currentProgress - amount);
                case SET -> amount;
            };

            // A negative set is refused in silence, as it always was.
            if (newProgress < 0) return;

            administration(plugin).setProgress(investigation, uuid, newProgress);

            Messages.send(sender, MessageKeys.ADMIN_INV_PROGRESS_UPDATED,
                    Messages.value("from", String.valueOf(currentProgress)),
                    Messages.value("to", String.valueOf(newProgress)));
        });
        return Command.SINGLE_SUCCESS;
    }

    // Unbrush
    // /hs admin investigation unbrush <case> <player>

    /**
     * Clears what a detective brushed out of a case. A search is not started while a clue they
     * brushed out is not on them, and an item lost in a way the server never reports leaves them
     * nothing to bring.
     */
    private static int executeUnbrush(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Investigation<?, ?> investigation = found.get();
        String playerArg = CommandArguments.string(context, PLAYER);

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            String name = PlayerNames.displayName(target.uniqueIdentifier());
            administration(plugin).clearBrushed(investigation, target.uniqueIdentifier())
                    .whenComplete((cleared, failure) -> {
                        if (failure != null) {
                            Messages.send(sender, MessageKeys.ADMIN_INV_UNBRUSH_FAILED, Messages.value("error", Failures.messageOf(failure)));
                            return;
                        }
                        switch (cleared.result()) {
                            case CLEARED -> Messages.send(sender, MessageKeys.ADMIN_INV_UNBRUSH_DONE,
                                    Messages.value("player", name), Messages.value("count", String.valueOf(cleared.cleared())));
                            case NOTHING_BRUSHED -> Messages.send(sender, MessageKeys.ADMIN_INV_UNBRUSH_NONE, Messages.value("player", name));
                            case SEARCH_RUNNING -> Messages.send(sender, MessageKeys.ADMIN_INV_UNBRUSH_SEARCH_RUNNING);
                            case SEARCH_WON -> Messages.send(sender, MessageKeys.ADMIN_INV_UNBRUSH_SEARCH_WON);
                        }
                    });
        });
        return Command.SINGLE_SUCCESS;
    }

    // Detective
    // /hs admin investigation detective <case> <add|remove> <player>

    private static int executeDetectiveAdd(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Investigation<?, ?> investigation = found.get();
        String playerArg = CommandArguments.string(context, PLAYER);

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            UUID uuid = target.uniqueIdentifier();

            if (administration(plugin).addDetective(investigation, uuid) == CaseAdministration.DetectiveChange.ALREADY_ON_CASE) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ALREADY_ON_CASE);
                return;
            }
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ADDED,
                    Messages.value("player", PlayerNames.displayName(uuid)),
                    Messages.value("case", CaseReference.label(investigation.uniqueIdentifier())));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int executeDetectiveRemove(
            @NotNull AdminHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;

        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Investigation<?, ?> investigation = found.get();
        String playerArg = CommandArguments.string(context, PLAYER);

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            UUID uuid = target.uniqueIdentifier();

            CaseAdministration.DetectiveChange change = administration(plugin).removeDetective(investigation, uuid);
            if (change == CaseAdministration.DetectiveChange.NOT_ON_CASE) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NOT_ON_CASE);
                return;
            }
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_REMOVED,
                    Messages.value("player", PlayerNames.displayName(uuid)),
                    Messages.value("case", CaseReference.label(investigation.uniqueIdentifier())));
            if (change == CaseAdministration.DetectiveChange.REMOVED_NONE_LEFT) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NONE_LEFT);
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    // Helpers

    private static @NotNull CaseAdministration administration(@NotNull AdminHost plugin) {
        return new CaseAdministration(plugin.investigationHost());
    }

    /**
     * The manager can still be loading when a command lands. Readiness can flip between the argument
     * being read and the handler running, so the handler asks.
     */
    private static boolean notReady(@NotNull AdminHost plugin, @NotNull CommandSender sender) {
        if (plugin.isInvestigationManagerReady()) {
            return false;
        }
        Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
        return true;
    }
}
