package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearches;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.AdminSearchMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.EnumParser;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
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
                clues(base),
                searchOpen(base),
                searchTyped(base));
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
        if (!(sender instanceof Player admin)) {
            Messages.send(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
            return;
        }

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

    // Search

    private @NotNull Command<Source> searchOpen(@NotNull Command.Builder<Source> base) {
        return base
                .literal("search")
                .permission(HomelandSecurityPermission.AUDIT.getPermission())
                .commandDescription(Description.of("Opens the case search menu"))
                .handler(this::executeSearchOpen)
                .build();
    }

    private void executeSearchOpen(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;
        if (!(sender instanceof Player admin)) {
            Messages.send(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
            return;
        }
        AdminSearchMenu.open(plugin, admin, AdminInvestigationSearch.SUSPECT);
    }

    private @NotNull Command<Source> searchTyped(@NotNull Command.Builder<Source> base) {
        return base
                .literal("search")
                .permission(HomelandSecurityPermission.AUDIT.getPermission())
                .required("type", EnumParser.enumParser(AdminInvestigationSearch.class))
                .required("player", StringParser.stringParser(), onlinePlayerNames())
                .commandDescription(Description.of("Searches cases by suspect, victim or detective"))
                .handler(this::executeSearchTyped)
                .build();
    }

    private void executeSearchTyped(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;
        if (!(sender instanceof Player admin)) {
            Messages.send(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
            return;
        }
        AdminInvestigationSearch type = context.get("type");
        String playerArg = context.get("player");
        AdminSearches.run(plugin, admin, type, playerArg);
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
                    Messages.send(sender, MessageKeys.ADMIN_INV_DELETE_CONFIRM_HINT);
                })
                .build();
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
     * displays, brushable blocks, corpse NPC), every runtime index, and every database row (the
     * base row's foreign keys cascade over the subtype, fights, attacks, clues and detectives).
     * Irreversible, hence the mandatory trailing confirm.
     */
    private void deleteInvestigation(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        UUID investigationId = investigation.getUniqueIdentifier();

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
                                    .whenComplete((ignored, ex) -> {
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
                .required("player", StringParser.stringParser(), onlinePlayerNames())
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
                .required("player", StringParser.stringParser(), onlinePlayerNames());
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
     * A player argument stays a plain string: the resolver behind it accepts a UUID, an offline
     * name from the server cache and a Mojang lookup, none of which Cloud's player parsers reach.
     * Completion still offers the online names, which is what it offered before.
     */
    private @NotNull SuggestionProvider<Source> onlinePlayerNames() {
        return SuggestionProvider.blockingStrings((context, input) -> {
            String partial = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(partial))
                    .toList();
        });
    }

    private @NotNull CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenApply(target -> target != null ? target.uniqueIdentifier() : null);
    }
}
