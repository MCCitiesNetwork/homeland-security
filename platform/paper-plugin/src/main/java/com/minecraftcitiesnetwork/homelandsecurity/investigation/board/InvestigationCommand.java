package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Collection;
import java.util.Optional;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.InvestigationArgument;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;

/**
 * {@code /hs investigation} - browses investigations and opens one.
 * <p>
 * {@code open <case>} and the bare {@code <case>} take the same argument, resolved once by
 * {@link InvestigationArgument}, which accepts a UUID, a case reference or a title.
 *
 * <h2>Who may open which case</h2>
 * The case board's rule, and nothing else. Every form needs what the board needs,
 * {@link CaseBoardMenu#PERMISSIONS}. A case then opens through {@link CaseScreens#openFromBoardOr}, as
 * its row on the player's board would open it - to claim, to change, or read-only - and a case their
 * board would not open for them is refused in chat. The argument still resolves every case, so the
 * refusal can say why, but only the cases their board shows are suggested.
 */
public final class InvestigationCommand {

    private static final @NotNull String CASE = "case";

    private InvestigationCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull InvestigationHost plugin) {
        InvestigationArgument cases = InvestigationArgument.onBoard(plugin);

        commands.hs().then(Commands.literal("investigation")
                .requires(caseBoardPermission())
                .executes(context -> list(plugin, context))
                .then(Commands.literal("open")
                        .then(cases.node(CASE).executes(context -> open(plugin, cases, context))))
                // The bare argument form. Brigadier tries the "open" literal first, so the two
                // do not collide.
                .then(cases.node(CASE).executes(context -> view(plugin, cases, context))));
        commands.help("/hs investigation", "Browses investigations", CaseBoardMenu.PERMISSIONS);
        commands.help("/hs investigation open <case>", "Opens an investigation by case reference", CaseBoardMenu.PERMISSIONS);
        commands.help("/hs investigation <case>", "Views an investigation's details", CaseBoardMenu.PERMISSIONS);
    }

    /**
     * The case board's own rule, {@link CaseBoardMenu#PERMISSIONS}: any one of them. Every way a command
     * opens the board or a case from it asks this, so none is narrower than the board.
     */
    static @NotNull Predicate<CommandSourceStack> caseBoardPermission() {
        return CommandGates.anyOf(CaseBoardMenu.PERMISSIONS);
    }

    private static int list(@NotNull InvestigationHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
            return Command.SINGLE_SUCCESS;
        }

        if (sender instanceof ConsoleCommandSender) {
            listForConsole(plugin, sender);
            return Command.SINGLE_SUCCESS;
        }

        if (!(sender instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }

        // The list folded into the case board, which shows unclaimed cases beside your own.
        CaseBoardMenu.open(player, plugin);
        return Command.SINGLE_SUCCESS;
    }

    private static void listForConsole(@NotNull InvestigationHost plugin, @NotNull CommandSender sender) {
        Collection<Investigation<?, ?>> investigations = plugin.investigationManager().investigations();

        if (investigations.isEmpty()) {
            Messages.send(sender, MessageKeys.INVESTIGATION_LIST_EMPTY);
            return;
        }

        Messages.send(sender, MessageKeys.INVESTIGATION_LIST_HEADER);
        for (Investigation<?, ?> investigation : investigations) {
            // Reference first: it is what commands and tab completion take, so this listing is
            // where an officer reads it off against the case it belongs to.
            Messages.send(sender, MessageKeys.INVESTIGATION_LIST_ENTRY,
                    Messages.value("reference", CaseReference.label(investigation.uniqueIdentifier())),
                    Messages.value("title", InvestigationTitles.display(investigation.title())),
                    Messages.markup("status", DisplayValues.statusComponent(investigation.status())));
        }
        Messages.send(sender, MessageKeys.INVESTIGATION_LIST_TOTAL,
                Messages.value("total", String.valueOf(investigations.size())));
    }

    /**
     * {@code /hs investigation open <case>} - the identifier path, which reported a case in three
     * lines to anything that is not a player. Deliberately terser than {@link #view}: this form is
     * what chat links and placeholders click through to, so it confirms the case rather than
     * dumping it.
     */
    private static int open(
            @NotNull InvestigationHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        CommandSender sender = CommandArguments.sender(context);
        Investigation<?, ?> investigation = found.get();

        if (sender instanceof Player player) {
            openForPlayer(plugin, player, investigation);
            return Command.SINGLE_SUCCESS;
        }

        Messages.send(sender, MessageKeys.INVESTIGATION_HEADER, Messages.markup("title", investigation.title()));
        Messages.send(sender, MessageKeys.INVESTIGATION_REFERENCE,
                Messages.value("reference", CaseReference.label(investigation.uniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_STATUS,
                Messages.markup("status", DisplayValues.statusComponent(investigation.status())));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Opens a case the way its row on the player's case board would: a reported case asks a detective
     * whether to claim it, which is where the New-case notification's click lands, and opens read-only
     * for anybody else. Another detective's case opens read-only, or to change with override. A case
     * the board would not show them is refused in chat, as one claimed by somebody else between the
     * notification and the click is.
     */
    private static void openForPlayer(
            @NotNull InvestigationHost plugin,
            @NotNull Player player,
            @NotNull Investigation<?, ?> investigation) {
        if (!(investigation instanceof MurderInvestigation)) {
            Messages.send(player, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
            return;
        }
        CaseScreens.openFromBoardOr(player, plugin, investigation, MenuNavigator.Placement.ROOT, () -> {
            boolean taken = investigation.status() == InvestigationStatus.OPEN
                    && !investigation.isDetective(player.getUniqueId());
            Messages.send(player, taken ? MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN : MessageKeys.INVESTIGATION_NOT_ON_BOARD);
        });
    }

    /** {@code /hs investigation <case>} - the full case readout for console, the menu for players. */
    private static int view(
            @NotNull InvestigationHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Investigation<?, ?>> found = cases.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        CommandSender sender = CommandArguments.sender(context);
        Investigation<?, ?> investigation = found.get();

        if (sender instanceof ConsoleCommandSender) {
            viewForConsole(sender, investigation);
            return Command.SINGLE_SUCCESS;
        }

        if (sender instanceof Player player) {
            openForPlayer(plugin, player, investigation);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static void viewForConsole(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        Messages.send(sender, MessageKeys.INVESTIGATION_HEADER, Messages.value(
                "title", PlainTextComponentSerializer.plainText().serialize(investigation.title())));
        Messages.send(sender, MessageKeys.INVESTIGATION_REFERENCE,
                Messages.value("reference", CaseReference.label(investigation.uniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_STATUS,
                Messages.markup("status", DisplayValues.statusComponent(investigation.status())));
        Messages.send(sender, MessageKeys.INVESTIGATION_CLUES,
                Messages.value("clues", String.valueOf(investigation.clues().size())));
        Messages.send(sender, MessageKeys.INVESTIGATION_SUSPECTS,
                Messages.value("suspects", String.valueOf(investigation.perpetrators().size())));
        // The victim was named by their account id here, which is the leak PlayerNames exists to
        // close, and the crime scene was a Bukkit Vector printed straight out of Java.
        Messages.send(sender, MessageKeys.INVESTIGATION_VICTIM,
                Messages.value("victim", PlayerNames.displayName(investigation.victim().uniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_CRIME_LOCATION,
                Messages.value("x", String.valueOf(investigation.crimeLocation().getBlockX())),
                Messages.value("y", String.valueOf(investigation.crimeLocation().getBlockY())),
                Messages.value("z", String.valueOf(investigation.crimeLocation().getBlockZ())));
    }
}
