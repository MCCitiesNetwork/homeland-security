package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardMenu;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * {@code /hs investigation} - browses investigations and opens one.
 * <p>
 * {@code open <case>} and the bare {@code <case>} take the same argument, resolved once by
 * {@link InvestigationParser}, which accepts a UUID, a case reference or a title.
 *
 * <h2>Who may open which case</h2>
 * The case board's rule, and nothing else. Every form needs what the board needs,
 * {@link CaseBoardMenu#PERMISSIONS}. A case then opens through {@link CaseScreens#openFromBoardOr}, as
 * its row on the player's board would open it - to claim, to change, or read-only - and a case their
 * board would not open for them is refused in chat. The argument still resolves every case, so the
 * refusal can say why, but only the cases their board shows are suggested.
 */
public record InvestigationCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String CASE = "case";

    public InvestigationCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> investigation = builder.literal("investigation");

        return List.of(
                investigation
                        .commandDescription(Description.of("Browses investigations"))
                        .permission(caseBoardPermission())
                        .handler(this::list)
                        .build(),

                investigation
                        .literal("open")
                        .required(CASE, InvestigationParser.boardInvestigationParser(plugin))
                        .commandDescription(Description.of("Opens an investigation by case reference"))
                        .permission(caseBoardPermission())
                        .handler(this::open)
                        .build(),

                // The bare argument form. Cloud matches the "open" literal above first, so the two
                // do not collide.
                investigation
                        .required(CASE, InvestigationParser.boardInvestigationParser(plugin))
                        .commandDescription(Description.of("Views an investigation's details"))
                        .permission(caseBoardPermission())
                        .handler(this::view)
                        .build()
        );
    }

    /**
     * The case board's own rule, {@link CaseBoardMenu#PERMISSIONS}: any one of them. Every way a command
     * opens the board or a case from it asks this, so none is narrower than the board.
     */
    static @NotNull Permission caseBoardPermission() {
        return CommandPlayers.anyOf(CaseBoardMenu.PERMISSIONS);
    }

    private void list(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
            return;
        }

        if (sender instanceof ConsoleCommandSender) {
            listForConsole(sender);
            return;
        }

        if (!(sender instanceof Player player)) {
            return;
        }

        // The list folded into the case board, which shows unclaimed cases beside your own.
        CaseBoardMenu.open(player, plugin);
    }

    private void listForConsole(@NotNull CommandSender sender) {
        Collection<Investigation<?, ?>> investigations = investigationManager().getInvestigations();

        if (investigations.isEmpty()) {
            Messages.send(sender, MessageKeys.INVESTIGATION_LIST_EMPTY);
            return;
        }

        Messages.send(sender, MessageKeys.INVESTIGATION_LIST_HEADER);
        for (Investigation<?, ?> investigation : investigations) {
            // Reference first: it is what commands and tab completion take, so this listing is
            // where an officer reads it off against the case it belongs to.
            Messages.send(sender, MessageKeys.INVESTIGATION_LIST_ENTRY,
                    Messages.value("reference", CaseReference.of(investigation.getUniqueIdentifier())),
                    Messages.value("title", InvestigationTitles.display(investigation.getTitle())),
                    Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())));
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
    private void open(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Investigation<?, ?> investigation = context.get(CASE);

        if (sender instanceof Player player) {
            openForPlayer(player, investigation);
            return;
        }

        Messages.send(sender, MessageKeys.INVESTIGATION_HEADER, Messages.markup("title", investigation.getTitle()));
        Messages.send(sender, MessageKeys.INVESTIGATION_REFERENCE,
                Messages.value("reference", CaseReference.of(investigation.getUniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_STATUS,
                Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())));
    }

    /**
     * Opens a case the way its row on the player's case board would: a reported case asks a detective
     * whether to claim it, which is where the New-case notification's click lands, and opens read-only
     * for anybody else. Another detective's case opens read-only, or to change with override. A case
     * the board would not show them is refused in chat, as one claimed by somebody else between the
     * notification and the click is.
     */
    private void openForPlayer(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (!(investigation instanceof MurderInvestigation)) {
            Messages.send(player, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
            return;
        }
        CaseScreens.openFromBoardOr(player, plugin, investigation, MenuNavigator.Placement.ROOT, () -> {
            boolean taken = investigation.getStatus() == InvestigationStatus.OPEN
                    && !investigation.isDetective(player.getUniqueId());
            Messages.send(player, taken ? MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN : MessageKeys.INVESTIGATION_NOT_ON_BOARD);
        });
    }

    /** {@code /hs investigation <case>} - the full case readout for console, the menu for players. */
    private void view(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Investigation<?, ?> investigation = context.get(CASE);

        if (sender instanceof ConsoleCommandSender) {
            viewForConsole(sender, investigation);
            return;
        }

        if (sender instanceof Player player) {
            openForPlayer(player, investigation);
        }
    }

    private void viewForConsole(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        Messages.send(sender, MessageKeys.INVESTIGATION_HEADER, Messages.value(
                "title", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle())));
        Messages.send(sender, MessageKeys.INVESTIGATION_REFERENCE,
                Messages.value("reference", CaseReference.of(investigation.getUniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_STATUS,
                Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())));
        Messages.send(sender, MessageKeys.INVESTIGATION_CLUES,
                Messages.value("clues", String.valueOf(investigation.getClues().size())));
        Messages.send(sender, MessageKeys.INVESTIGATION_SUSPECTS,
                Messages.value("suspects", String.valueOf(investigation.getPerpetrators().size())));
        // The victim was named by their account id here, which is the leak PlayerNames exists to
        // close, and the crime scene was a Bukkit Vector printed straight out of Java.
        Messages.send(sender, MessageKeys.INVESTIGATION_VICTIM,
                Messages.value("victim", PlayerNames.displayName(investigation.getVictim().getUniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_CRIME_LOCATION,
                Messages.value("x", String.valueOf(investigation.getCrimeLocation().getBlockX())),
                Messages.value("y", String.valueOf(investigation.getCrimeLocation().getBlockY())),
                Messages.value("z", String.valueOf(investigation.getCrimeLocation().getBlockZ())));
    }

    private @NotNull InvestigationManager investigationManager() {
        return plugin.getInvestigationManager();
    }
}
