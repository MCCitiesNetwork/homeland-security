package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordErasure;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
        Player admin = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
        if (admin == null) return;

        Investigation<?, ?> investigation = context.get("investigation");
        if (!(investigation instanceof MurderInvestigation murder)) {
            Messages.send(admin, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
            return;
        }

        var itemClues = murder.getClueManager().getCluesByType(ItemClue.class);
        if (itemClues.isEmpty()) {
            Messages.send(admin, MessageKeys.ADMIN_CLUES_NONE);
            return;
        }

        int given = 0;
        for (ItemClue clue : itemClues) {
            admin.getInventory().addItem(clue.getItem().clone());
            given++;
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

        investigation.setStatus(newStatus);
        investigationManager().saveInDatabase(investigation);
        Messages.send(sender, MessageKeys.ADMIN_INV_STATUS_UPDATED,
                Messages.markup("status", DisplayValues.statusComponent(newStatus)));

        // Cleanup progress sessions if closed/cold
        if (newStatus == InvestigationStatus.SOLVED || newStatus == InvestigationStatus.COLD) {
            plugin.getInvestigationProgressManager()
                    .deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
        }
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
        Optional<CaseRecordEraser> eraser = CaseRecordEraser.of(plugin);
        if (eraser.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_CONFIRM_HINT);
            return;
        }

        eraser.get().preview(investigation.getUniqueIdentifier(), perpetratorIds(investigation))
                .whenComplete((preview, throwable) -> {
                    if (throwable == null && !preview.isEmpty()) {
                        Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_RECORDS_PREVIEW,
                                Messages.value("charges", String.valueOf(preview.charges())),
                                Messages.value("jailings", String.valueOf(preview.jailings())),
                                Messages.value("players", String.valueOf(preview.plans().size())),
                                Messages.value("released", String.valueOf(preview.released())));
                        if (preview.fineCents() > 0L) {
                            Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_RECORDS_FINES,
                                    Messages.value("amount", Cents.format(plugin.getPayoutService(), preview.fineCents())));
                        }
                        for (CaseRecordErasure.Plan plan : preview.plans()) {
                            for (CaseRecordErasure.KeptJailing kept : plan.keptJailings()) {
                                sendKeptJailing(sender, plan.criminal(), kept.jailing().eventAtEpochMs(), kept.minutesToRemove());
                            }
                        }
                    }
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_CONFIRM_HINT);
                });
    }

    private static void sendKeptJailing(@NotNull CommandSender sender, @NotNull UUID player, long jailedAt, long minutes) {
        Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_KEPT_JAILING,
                Messages.value("player", PlayerNames.displayName(player)),
                Messages.value("date", DisplayValues.dateTime(jailedAt)),
                Messages.value("minutes", String.valueOf(minutes)));
    }

    private static @NotNull List<UUID> perpetratorIds(@NotNull Investigation<?, ?> investigation) {
        return investigation.getPerpetrators().stream()
                .map(Perpetrator::getUniqueIdentifier)
                .toList();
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
        UUID investigationId = investigation.getUniqueIdentifier();

        // Read before the case is removed, while it still says who it named.
        eraseRecords(sender, investigationId, perpetratorIds(investigation));

        investigationManager().removeInvestigation(investigation);

        for (var minigame : plugin.getMinigameManager().getAllMinigames()) {
            if (minigame instanceof MurderClueCaptureMinigame clueMinigame
                    && clueMinigame.getInvestigation().getUniqueIdentifier().equals(investigationId)) {
                clueMinigame.cancel();
            }
        }

        // Scene teardown: borders and clue displays hidden, brushables disposed (world blocks
        // restored, item displays and animators removed), scene dropped from every index.
        plugin.getCrimeSceneManager().deactivateScene(investigationId);

        // The corpse NPC: despawned for everyone and removed from the NPC registry, so a later
        // chunk load cannot resurrect it.
        if (investigation instanceof MurderInvestigation murderInvestigation) {
            try {
                murderInvestigation.getCorpse().destroy();
            } catch (Exception corpseGone) {
                // A corpse that never spawned or already died must not block the deletion.
            }
        }

        // Emergency reports and progress sessions of the case.
        plugin.getEmergencyManager().removeReportsByInvestigation(investigationId)
                .exceptionally(ex -> logDeleteFailure("emergency reports", investigationId, ex));
        plugin.getInvestigationProgressManager().deleteAllProgressForInvestigation(investigationId)
                .exceptionally(ex -> logDeleteFailure("progress sessions", investigationId, ex));

        // Database: deleting the base row cascades over murder subtype, fights, attacks, item and
        // corpse clues, and detective assignments via their foreign keys.
        plugin.getDatabaseBootstrap().getInvestigationDaoRepository()
                .loadAsync(investigationId)
                .thenCompose(row -> row
                        .map(dao -> plugin.getDatabaseBootstrap().getInvestigationDaoRepository().deleteAsync(dao))
                        .orElseGet(() -> CompletableFuture.completedFuture(null)))
                .thenRun(() -> {
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETED);

                    // Second pass: a save chain already past the tombstone check when the delete
                    // ran can have re-inserted the base row in between. One delayed re-delete
                    // sweeps any such zombie; finding nothing is the normal case.
                    plugin.getServer().getScheduler().runTaskLater(plugin, () ->
                            plugin.getDatabaseBootstrap().getInvestigationDaoRepository()
                                    .loadAsync(investigationId)
                                    .thenCompose(zombie -> zombie
                                            .map(dao -> plugin.getDatabaseBootstrap().getInvestigationDaoRepository().deleteAsync(dao))
                                            .orElseGet(() -> CompletableFuture.completedFuture(null)))
                                    .whenComplete((_, ex) -> {
                                        if (ex != null) {
                                            logDeleteFailure("zombie sweep", investigationId, ex);
                                        }
                                    }), 100L);
                })
                .exceptionally(ex -> {
                    logDeleteFailure("database rows", investigationId, ex);
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_ROWS_FAILED, Messages.value("error", ex.getMessage()));
                    return null;
                });
    }

    /**
     * Takes the case off the criminal records it touched - its charges, the jailings that answered
     * only for it, and the case's part of jailings that also answered for something else - and
     * reports what was kept.
     */
    private void eraseRecords(@NotNull CommandSender sender, @NotNull UUID investigationId, @NotNull List<UUID> perpetrators) {
        Optional<CaseRecordEraser> eraser = CaseRecordEraser.of(plugin);
        if (eraser.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASE_FAILED,
                    Messages.value("error", "the records or the jail are still starting up"));
            return;
        }

        eraser.get().erase(investigationId, perpetrators).whenComplete((outcome, throwable) -> {
            if (throwable != null) {
                logDeleteFailure("criminal records", investigationId, throwable);
                Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASE_FAILED, Messages.value("error", throwable.getMessage()));
                return;
            }

            Messages.send(sender, MessageKeys.ADMIN_INV_RECORDS_ERASED,
                    Messages.value("charges", String.valueOf(outcome.charges())),
                    Messages.value("jailings", String.valueOf(outcome.jailings())),
                    Messages.value("released", String.valueOf(outcome.released())));

            for (CaseRecordEraser.KeptJailingReport kept : outcome.kept()) {
                sendKeptJailing(sender, kept.player(), kept.jailedAtEpochMs(), kept.minutesRemoved());
                if (kept.reasonsNotFound() > 0) {
                    Messages.send(sender, MessageKeys.ADMIN_INV_KEPT_JAILING_REASON_NOT_FOUND,
                            Messages.value("player", PlayerNames.displayName(kept.player())),
                            Messages.value("date", DisplayValues.dateTime(kept.jailedAtEpochMs())),
                            Messages.value("count", String.valueOf(kept.reasonsNotFound())));
                }
            }
        });
    }

    private @Nullable Void logDeleteFailure(@NotNull String what, @NotNull UUID investigationId, @NotNull Throwable throwable) {
        StyledLog.warn(plugin.getComponentLogger(), Component.text(
                "Failed to delete " + what + " of investigation " + investigationId + ": " + throwable.getMessage(),
                NamedTextColor.RED));
        return null;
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

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", playerArg));
                return;
            }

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

            investigation.setDetectiveProgress(uuid, newProgress);
            investigationManager().saveInDatabase(investigation);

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

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", playerArg));
                return;
            }

            if (investigation.isDetective(uuid)) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ALREADY_ON_CASE);
                return;
            }
            PoliceRole detective = new DetectiveRoleImp(uuid, 0);
            investigation.assignDetective(detective);
            investigationManager().saveInDatabase(investigation);
            plugin.getDetectiveNotificationService().notifyAssignedByAdmin(uuid, investigation);
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_ADDED);
        });
    }

    private void executeDetectiveRemove(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;

        Investigation<?, ?> investigation = context.get("investigation");
        String playerArg = context.get("player");

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", playerArg));
                return;
            }

            if (!investigation.isDetective(uuid)) {
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NOT_ON_CASE);
                return;
            }
            investigation.removeDetective(uuid);
            investigationManager().saveInDatabase(investigation);
            plugin.getDetectiveNotificationService().notifyUnassignedByAdmin(uuid, investigation);
            Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_REMOVED);

            // An open case with nobody left on it is orphaned: only REPORTED is claimable, its
            // emergency report was withdrawn when it was claimed, and the list shows it to no one.
            // Removing the last detective releases it back to REPORTED, which re-issues the report
            // so another detective can pick it up.
            if (investigation.getDetectives().isEmpty()
                    && investigation.getStatus() == InvestigationStatus.OPEN) {
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        plugin.getInvestigationLifecycleService()
                                .releaseToReported(investigation, "last detective removed by an admin")
                                .exceptionally(throwable -> {
                                    StyledLog.warn(plugin.getComponentLogger(), Component.text(
                                            "Failed to release orphaned investigation " + investigation.getUniqueIdentifier()
                                                    + " back to REPORTED: " + throwable.getMessage(), NamedTextColor.RED));
                                    return null;
                                }));
                Messages.send(sender, MessageKeys.ADMIN_INV_DETECTIVE_NONE_LEFT);
            }
        });
    }

    // Helpers

    private @NotNull InvestigationManager investigationManager() {
        return plugin.getInvestigationManager();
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

    /**
     * Completes on the main thread, whichever thread the lookup finished on: every caller goes on
     * to change a case, and changing one fires synchronous Bukkit events.
     */
    private @NotNull CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenCompose(target -> {
                    CompletableFuture<UUID> onMainThread = new CompletableFuture<>();
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            onMainThread.complete(target != null ? target.uniqueIdentifier() : null));
                    return onMainThread;
                });
    }
}
