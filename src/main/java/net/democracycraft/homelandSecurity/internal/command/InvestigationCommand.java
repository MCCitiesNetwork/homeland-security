package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.ClaimCaseConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.ClaimCaseConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseClaim;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.MurderInvestigationMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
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
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * {@code /hs investigation} - browses investigations and opens one.
 * <p>
 * The old module dispatched on a flat {@code String[]}: {@code args[0].equalsIgnoreCase("open")}
 * chose the by-identifier path, anything else was joined back into a title and searched for. Both
 * ended at the same investigation, so both are the same argument here, resolved once by
 * {@link InvestigationParser} - which accepts a UUID, a case reference or a title, and so covers
 * what the two branches used to accept separately.
 *
 * <h2>Why the wide parser</h2>
 * Resolution uses {@code investigationParser}, not {@code ownInvestigationParser}: the old view path
 * looked a case up across every investigation and only then asked whether the player was allowed to
 * open it. Narrowing the parser to the sender's own cases would hide searchable cases from officers
 * who are not detectives on them, and would make
 * {@link MessageKeys#INVESTIGATION_NOT_VIEWABLE} unreachable. The access gate stays where it was -
 * after resolution, in {@link #canOpen}.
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
                        .permission(HomelandSecurityPermission.INVESTIGATION_LIST.getPermission())
                        .handler(this::list)
                        .build(),

                investigation
                        .literal("open")
                        .required(CASE, InvestigationParser.investigationParser(plugin))
                        .commandDescription(Description.of("Opens an investigation by case reference"))
                        .permission(HomelandSecurityPermission.INVESTIGATION_VIEW.getPermission())
                        .handler(this::open)
                        .build(),

                // The bare argument form the old module reached by joining every arg into a title.
                // Cloud matches the "open" literal above first, so the two do not collide.
                investigation
                        .required(CASE, InvestigationParser.investigationParser(plugin))
                        .commandDescription(Description.of("Views an investigation's details"))
                        .permission(HomelandSecurityPermission.INVESTIGATION_VIEW.getPermission())
                        .handler(this::view)
                        .build()
        );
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
            // A reported case is not readable yet, it is claimable: the New-case notification's
            // click lands here, and the honest next step is the same claim dialog a body offers -
            // not a refusal for a menu that could never open.
            if (investigation.getStatus().isClaimable()) {
                offerClaim(player, investigation);
                return;
            }

            // Claimed under somebody else between the notification and the click: said plainly.
            // The case's own detectives and override holders read on as before, so the step
            // links that point at your own case keep working.
            if (investigation.getStatus() == InvestigationStatus.OPEN
                    && !investigation.isDetective(player.getUniqueId())
                    && !HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player)) {
                Messages.send(player, MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
                return;
            }

            if (canOpen(player, investigation)) {
                openDetailMenu(player, investigation);
            }
            return;
        }

        Messages.send(sender, MessageKeys.INVESTIGATION_HEADER, Messages.markup("title", investigation.getTitle()));
        Messages.send(sender, MessageKeys.INVESTIGATION_REFERENCE,
                Messages.value("reference", CaseReference.of(investigation.getUniqueIdentifier())));
        Messages.send(sender, MessageKeys.INVESTIGATION_STATUS,
                Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())));
    }

    /**
     * The claim dialog for a reported case, the same one a body offers on sight. Confirming runs
     * the one claim path with all its rules; a won claim opens the case the player just took.
     */
    private void offerClaim(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            Messages.send(player, MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
            return;
        }

        // The claim dialog names the victim, but the investigation's own placeholder set does not
        // carry %victim_name% - the body offer binds it off the corpse, so this path must too, or
        // the template renders it raw.
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        if (investigation instanceof MurderInvestigation murder) {
            placeholders.put("%victim_name%", PlainTextComponentSerializer.plainText()
                    .serialize(murder.getCorpse().getKeyedDescribable().getName()));
        }

        Dialog dialog = DialogFactory.create(new ClaimCaseConfirmMenu(
                new ClaimCaseConfirmMenuConfig(plugin.getClaimCaseConfirmMenuConfig(), placeholders),
                claiming -> CaseClaim.attempt(claiming, plugin, investigation.getUniqueIdentifier(),
                        () -> openDetailMenu(claiming, investigation)),
                Player::closeDialog
        ));

        if (dialog == null) {
            Messages.send(player, MessageKeys.EMERGENCY_CLAIM_MENU_FAILED);
            return;
        }
        player.showDialog(dialog);
    }

    /** {@code /hs investigation <case>} - the full case readout for console, the menu for players. */
    private void view(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Investigation<?, ?> investigation = context.get(CASE);

        if (sender instanceof ConsoleCommandSender) {
            viewForConsole(sender, investigation);
            return;
        }

        if (!(sender instanceof Player player)) {
            return;
        }

        if (canOpen(player, investigation)) {
            openDetailMenu(player, investigation);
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

    /**
     * A case still open to search is readable by anyone holding the view permission; once it is not,
     * only its detectives are - and an override holder, who is told they are using it.
     *
     * @return whether the caller should go on to open the menu
     */
    private boolean canOpen(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (investigation.getStatus().isSearchable()) {
            return true;
        }

        boolean isCaseDetective = investigation.isDetective(player.getUniqueId());
        boolean hasOverride = HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player);

        if (!isCaseDetective && !hasOverride) {
            Messages.send(player, MessageKeys.INVESTIGATION_NOT_VIEWABLE,
                    Messages.markup("status", DisplayValues.statusComponent(investigation.getStatus())));
            return false;
        }
        if (!isCaseDetective) {
            Messages.send(player, MessageKeys.INVESTIGATION_STATUS_OVERRIDE);
        }
        return true;
    }

    private void openDetailMenu(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (investigation instanceof MurderInvestigation murder) {
            openMurderInvestigationMenu(player, murder);
        } else {
            Messages.send(player, MessageKeys.INVESTIGATION_UNKNOWN_TYPE);
        }
    }

    /**
     * Opens the murder detail menu, resolving the victim's name through Mojang first so the dialog
     * never renders a raw account id.
     */
    private void openMurderInvestigationMenu(@NotNull Player player, @NotNull MurderInvestigation investigation) {
        MojangService<HomelandSecurity> mojangService = plugin.getMojangService();
        UUID victimUuid = investigation.getVictim().getUniqueIdentifier();

        mojangService.getName(victimUuid).thenAccept(victimName ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    String resolvedVictimName = PlayerNames.displayName(victimUuid, victimName);

                    // The investigation builds the same set already, including %investigation_id%,
                    // which the menu needs and a hand-built map here kept omitting.
                    Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
                    placeholders.put("%victim_name%", resolvedVictimName);

                    MenuNavigator.openRoot(player, murderMenu(investigation, placeholders, resolvedVictimName, player));
                })).exceptionally(ex -> {
            StyledLog.warn(plugin.getComponentLogger(), "Investigations",
                    "Failed to resolve victim name for " + victimUuid + ": " + ex.getMessage());

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                String fallbackVictimName = PlayerNames.displayName(victimUuid);

                Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
                placeholders.put("%investigation_title%",
                        PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
                placeholders.put("%victim_name%", fallbackVictimName);

                MenuNavigator.openRoot(player, murderMenu(investigation, placeholders, fallbackVictimName, player));
            });
            return null;
        });
    }

    private @NotNull MurderInvestigationMenu murderMenu(
            @NotNull MurderInvestigation investigation,
            @NotNull Map<String, String> placeholders,
            @NotNull String victimName,
            @NotNull Player player) {
        MurderInvestigationMenuConfig config = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders);

        return new MurderInvestigationMenu(
                plugin, investigation, config, investigationManager(), victimName, player);
    }

    private @NotNull InvestigationManager investigationManager() {
        return plugin.getInvestigationManager();
    }
}
