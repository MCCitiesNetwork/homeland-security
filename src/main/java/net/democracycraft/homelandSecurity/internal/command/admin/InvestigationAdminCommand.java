package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAdministration;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.EnumParser;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser.investigationParser;

/**
 * {@code /hs admin investigation ...} - the staff view of a case: its status, who is on it, how far
 * they have got, and deleting it outright.
 * <p>
 * The old sub-module carried a hand-rolled quoted-title scanner ({@code parseTitle} plus
 * {@code getTitleEndIndex}) because a title has spaces and the flat argument array had no idea where
 * one ended. Every branch then re-derived the same offsets from it, and a private
 * {@code findInvestigation} duplicated what the shared
 * {@link net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser}
 * already does. Declaring the case as one component removes both: Cloud knows where the argument
 * ends, and the parser that completes it is the parser that resolves it.
 */
public record InvestigationAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    /** The gate the parent {@code /hs admin} node carried, and this sub-module's own permission. */
    private static final String ADMIN_TOOLS = HomelandSecurityPermission.ADMIN_TOOLS.getPermission();

    /** How {@code progress} folds the amount into the detective's current score. */
    private enum ProgressOperation { ADD, REMOVE, SET }

    public InvestigationAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> base = builder
                .literal("admin")
                .literal("investigation")
                .permission(ADMIN_TOOLS);

        return List.of(
                status(base),
                deleteWarning(base),
                deleteConfirmed(base),
                progress(base, ProgressOperation.ADD),
                progress(base, ProgressOperation.REMOVE),
                progress(base, ProgressOperation.SET),
                detectiveAdd(base),
                detectiveRemove(base),
                clues(base));
    }

    // Clues

    private @NotNull Command<Source> clues(@NotNull Command.Builder<Source> base) {
        return base
                .literal("clues")
                .required("investigation", investigationParser(plugin))
                .commandDescription(Description.of("Gives you the item clues of a case"))
                .handler(this::executeClues)
                .build();
    }

    private void executeClues(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player admin = asPlayer.get();

        Investigation<?, ?> investigation = context.get("investigation");
        if (!(investigation instanceof MurderInvestigation murder)) {
            Messages.send(admin, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
            return;
        }

        int given = CaseAdministration.giveItemClues(murder, admin);
        if (given == 0) {
            Messages.send(admin, MessageKeys.ADMIN_CLUES_NONE);
            return;
        }
        Messages.send(admin, MessageKeys.ADMIN_CLUES_GIVEN, Messages.value("count", String.valueOf(given)));
    }

    // Status

    private @NotNull Command<Source> status(@NotNull Command.Builder<Source> base) {
        return base
                .literal("status")
                .required("investigation", investigationParser(plugin))
                .required("status", EnumParser.enumParser(InvestigationStatus.class))
                .commandDescription(Description.of("Sets a case's status"))
                .handler(this::executeStatus)
                .build();
    }

    private void executeStatus(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;

        // Status is the one action gated beyond ADMIN_TOOLS. It stays a handler check rather than a
        // node permission so the sub-module's own refusal message survives; Cloud's generic
        // no-permission text would drop it.
        if (!HomelandSecurityPermission.INVESTIGATION_STATUS.has(sender)) {
            Messages.send(sender, MessageKeys.ADMIN_INV_STATUS_NO_PERMISSION);
            return;
        }

        Investigation<?, ?> investigation = context.get("investigation");
        InvestigationStatus newStatus = context.get("status");

        administration().setStatus(investigation, newStatus);
        Messages.send(sender, MessageKeys.ADMIN_INV_STATUS_UPDATED,
                Messages.markup("status", DisplayValues.statusComponent(newStatus)));
    }

    // Delete
    // /hs admin investigation delete <case> confirm

    /**
     * The bare form, which never deletes anything: it prints what would be lost and asks for the
     * trailing token. Deletion lives on {@link #deleteConfirmed} alone, so the only way to reach it
     * is to type {@code confirm} - the token is a literal in the command tree, not a string the
     * handler inspects, and there is no path from this node to the destructive one.
     */
    private @NotNull Command<Source> deleteWarning(@NotNull Command.Builder<Source> base) {
        return base
                .literal("delete")
                .required("investigation", investigationParser(plugin))
                .commandDescription(Description.of("Shows what deleting a case would destroy"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    if (notReady(sender)) return;

                    Investigation<?, ?> investigation = context.get("investigation");
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_WARNING,
                            Messages.markup("title", investigation.getTitle()),
                            Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())),
                            Messages.value("detectives", String.valueOf(investigation.getDetectives().size())),
                            Messages.value("clues", String.valueOf(investigation.getClues().size())));
                    previewRecords(sender, investigation);
                })
                .build();
    }

    /**
     * Says what the deletion would take off criminal records, then asks for the confirm. The hint
     * waits for the preview so it stays the last line, and is sent even when the preview fails:
     * the deletion itself does not depend on it.
     */
    private void previewRecords(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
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
                            Messages.value("amount", Cents.format(plugin.getPayoutService(), preview.fineCents())));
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

    private @NotNull Command<Source> deleteConfirmed(@NotNull Command.Builder<Source> base) {
        return base
                .literal("delete")
                .required("investigation", investigationParser(plugin))
                .literal("confirm")
                .commandDescription(Description.of("Permanently deletes a case and everything it owns"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    if (notReady(sender)) return;

                    deleteInvestigation(sender, context.get("investigation"));
                })
                .build();
    }

    /**
     * Deletes an investigation outright: every trace in the world (minigame, scene, borders,
     * displays, brushable blocks, corpse NPC), every runtime index, every database row (the base
     * row's foreign keys cascade over the subtype, fights, attacks, clues and detectives), and the
     * charges and jailings it left on criminal records. Irreversible, hence the mandatory trailing
     * confirm.
     */
    private void deleteInvestigation(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        CaseAdministration.Deletion deletion = administration().delete(investigation);
        reportRecords(sender, deletion.records());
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
     * @param records the erasure, or null when the eraser was not ready
     */
    private static void reportRecords(@NotNull CommandSender sender,
                                      @Nullable CompletableFuture<CaseRecordEraser.Outcome> records) {
        if (records == null) {
            Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASE_FAILED,
                    Messages.value("error", "the records or the jail are still starting up"));
            return;
        }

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

    private @NotNull Command<Source> progress(@NotNull Command.Builder<Source> base, @NotNull ProgressOperation operation) {
        return base
                .literal("progress")
                .required("investigation", investigationParser(plugin))
                .required("player", StringParser.stringParser(), CommandPlayers.onlineNames())
                .literal(operation.name().toLowerCase(Locale.ROOT))
                .required("amount", IntegerParser.integerParser())
                .commandDescription(Description.of("Adjusts a detective's progress on a case"))
                .handler(context -> executeProgress(context, operation))
                .build();
    }

    private void executeProgress(@NotNull CommandContext<Source> context, @NotNull ProgressOperation operation) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;

        Investigation<?, ?> investigation = context.get("investigation");
        String playerArg = context.get("player");
        int amount = context.get("amount");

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

            administration().setProgress(investigation, uuid, newProgress);

            Messages.send(sender, MessageKeys.ADMIN_INV_PROGRESS_UPDATED,
                    Messages.value("from", String.valueOf(currentProgress)),
                    Messages.value("to", String.valueOf(newProgress)));
        });
    }

    // Detective
    // /hs admin investigation detective <case> <add|remove> <player>

    private @NotNull Command<Source> detectiveAdd(@NotNull Command.Builder<Source> base) {
        return detectiveBase(base, "add")
                .commandDescription(Description.of("Assigns a detective to a case"))
                .handler(this::executeDetectiveAdd)
                .build();
    }

    private @NotNull Command<Source> detectiveRemove(@NotNull Command.Builder<Source> base) {
        return detectiveBase(base, "remove")
                .commandDescription(Description.of("Takes a detective off a case"))
                .handler(this::executeDetectiveRemove)
                .build();
    }

    private @NotNull Command.Builder<Source> detectiveBase(@NotNull Command.Builder<Source> base, @NotNull String operation) {
        return base
                .literal("detective")
                .required("investigation", investigationParser(plugin))
                .literal(operation)
                .required("player", StringParser.stringParser(), CommandPlayers.onlineNames());
    }

    private void executeDetectiveAdd(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;

        Investigation<?, ?> investigation = context.get("investigation");
        String playerArg = context.get("player");

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            UUID uuid = target.uniqueIdentifier();

            if (administration().addDetective(investigation, uuid) == CaseAdministration.DetectiveChange.ALREADY_ON_CASE) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ALREADY_ON_CASE);
                return;
            }
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ADDED);
        });
    }

    private void executeDetectiveRemove(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;

        Investigation<?, ?> investigation = context.get("investigation");
        String playerArg = context.get("player");

        CommandPlayers.withTarget(plugin, sender, playerArg, target -> {
            UUID uuid = target.uniqueIdentifier();

            CaseAdministration.DetectiveChange change = administration().removeDetective(investigation, uuid);
            if (change == CaseAdministration.DetectiveChange.NOT_ON_CASE) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NOT_ON_CASE);
                return;
            }
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_REMOVED);
            if (change == CaseAdministration.DetectiveChange.REMOVED_NONE_LEFT) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NONE_LEFT);
            }
        });
    }

    // Helpers

    private @NotNull CaseAdministration administration() {
        return new CaseAdministration(plugin);
    }

    /**
     * The manager can still be loading when a command lands. The check survives the move to Cloud
     * because readiness can flip between the argument parsing and the handler running.
     */
    private boolean notReady(@NotNull CommandSender sender) {
        if (plugin.isInvestigationManagerReady()) {
            return false;
        }
        Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
        return true;
    }
}
