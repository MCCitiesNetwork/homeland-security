package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.CaseAuditor;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.Optional;

/**
 * {@code /hs admin audit} - judges every case again and lists the wanted points that no longer
 * hold; {@code /hs admin audit apply} voids them.
 * <p>
 * A case's suspects are worked out from its hits on every load, so a corrected rule reaches them at
 * the next restart. A wanted point already on a record does not move. This is how the two are
 * brought back together after a rule is fixed, without anybody editing the database by hand.
 * <p>
 * The first form changes nothing and can be run as often as wanted. The second needs the void
 * permission as well, and a player to run it, since every void records who made it.
 */
public final class AuditAdminCommand {

    private AuditAdminCommand() {
    }

    public static void register(
            @NotNull CommandRegistration commands, @NotNull AdminHost plugin, @NotNull CaseAuditor auditor) {
        commands.admin().then(Commands.literal("audit")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                .executes(context -> find(plugin, auditor, context))
                .then(Commands.literal("apply")
                        .requires(CommandGates.allOf(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.VOID))
                        .executes(context -> apply(plugin, auditor, context))));
        commands.help("/hs admin audit", "Lists the wanted points the blame rule no longer holds, changing nothing",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.helpAllOf("/hs admin audit apply", "Voids the wanted points and cases the audit lists",
                HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.VOID).playersOnly();
    }

    private static int find(
            @NotNull AdminHost plugin,
            @NotNull CaseAuditor auditor,
            @NotNull CommandContext<CommandSourceStack> context
    ) {
        CommandSender sender = CommandArguments.sender(context);
        Messages.send(sender, MessageKeys.ADMIN_AUDIT_STARTED);
        try {
            auditor.find().whenComplete((report, failure) -> {
                if (failure != null) {
                    failed(plugin, sender, failure);
                    return;
                }
                if (report.settled() > 0) {
                    Messages.send(sender, MessageKeys.ADMIN_AUDIT_SETTLED,
                            Messages.value("settled", String.valueOf(report.settled())));
                }
                if (report.found().isEmpty()) {
                    Messages.send(sender, MessageKeys.ADMIN_AUDIT_NOTHING,
                            Messages.value("judged", String.valueOf(report.judged())));
                    return;
                }
                Messages.send(sender, MessageKeys.ADMIN_AUDIT_SUMMARY,
                        Messages.value("judged", String.valueOf(report.judged())),
                        Messages.value("cases", String.valueOf(report.casesToVoid())),
                        Messages.value("points", String.valueOf(report.pointsToVoid())));
                Messages.send(sender, MessageKeys.ADMIN_AUDIT_REPORT,
                        Messages.value("file", shown(report.report())));
            });
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.ADMIN_AUDIT_NOT_READY);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int apply(
            @NotNull AdminHost plugin,
            @NotNull CaseAuditor auditor,
            @NotNull CommandContext<CommandSourceStack> context
    ) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> player = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_AUDIT_PLAYERS_ONLY);
        if (player.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        if (auditor.isRunning()) {
            Messages.send(sender, MessageKeys.ADMIN_AUDIT_BUSY);
            return Command.SINGLE_SUCCESS;
        }

        String reason = PlainTextComponentSerializer.plainText()
                .serialize(Messages.withoutPrefix(MessageKeys.ADMIN_AUDIT_VOID_REASON));
        try {
            auditor.apply(player.get(), reason).whenComplete((applied, failure) -> {
                if (failure != null) {
                    failed(plugin, sender, failure);
                    return;
                }
                Messages.send(sender, MessageKeys.ADMIN_AUDIT_APPLIED,
                        Messages.value("cases", String.valueOf(applied.cases())),
                        Messages.value("points", String.valueOf(applied.points())),
                        Messages.value("notcleared", String.valueOf(applied.notCleared())),
                        Messages.value("failed", String.valueOf(applied.failed())));
            });
            Messages.send(sender, MessageKeys.ADMIN_AUDIT_APPLYING);
        } catch (IllegalStateException notReady) {
            Messages.send(sender, auditor.isRunning() ? MessageKeys.ADMIN_AUDIT_BUSY : MessageKeys.ADMIN_AUDIT_NOT_READY);
        }
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Where the auditor wrote the report, as the console's working folder reads it: under the server's
     * folder it is relative to it, as {@code plugins/HomelandSecurity/audit-report.tsv}, and otherwise whole.
     */
    static @NotNull String shown(@NotNull Path written) {
        Path server = Path.of("").toAbsolutePath().normalize();
        Path report = written.toAbsolutePath().normalize();
        Path shown = report.startsWith(server) ? server.relativize(report) : report;
        return shown.toString().replace('\\', '/');
    }

    private static void failed(@NotNull AdminHost plugin, @NotNull CommandSender sender, @NotNull Throwable failure) {
        StyledLog.entry("Audit", "The audit failed")
                .error(plugin.plugin().getLogger(), Failures.unwrap(failure));
        Messages.send(sender, MessageKeys.ADMIN_AUDIT_FAILED, Messages.value("error", Failures.messageOf(failure)));
    }
}
