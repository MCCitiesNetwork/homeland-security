package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.DetectiveStepManager;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The step action bar's switches.
 * <ul>
 *   <li>{@code /hs steps on} / {@code /hs steps off} - show or hide the step action bar</li>
 *   <li>{@code /hs steps set <investigation>} - follow a specific case</li>
 * </ul>
 */
public record StepsCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String INVESTIGATION = "investigation";

    public StepsCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> steps = builder
                .literal("steps")
                .permission(HomelandSecurityPermission.DETECTIVE.getPermission());

        return List.of(
                steps.literal("on")
                        .commandDescription(Description.of("Shows your investigation step action bar"))
                        .handler(context -> setEnabled(context, true))
                        .build(),
                steps.literal("off")
                        .commandDescription(Description.of("Hides your investigation step action bar"))
                        .handler(context -> setEnabled(context, false))
                        .build(),
                steps.literal("set")
                        .commandDescription(Description.of("Follows a specific investigation in the step action bar"))
                        .required(INVESTIGATION, InvestigationParser.ownInvestigationParser(plugin))
                        .handler(this::set)
                        .build()
        );
    }

    private void setEnabled(@NotNull CommandContext<Source> context, boolean enabled) {
        CommandSender sender = context.sender().source();
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.STEPS_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        DetectiveStepManager stepManager = stepManager(sender);
        if (stepManager == null) {
            return;
        }

        stepManager.setActionBarEnabled(player, enabled);
        Messages.send(player, enabled ? MessageKeys.STEPS_ACTION_BAR_ENABLED : MessageKeys.STEPS_ACTION_BAR_DISABLED);
    }

    private void set(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.STEPS_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        DetectiveStepManager stepManager = stepManager(sender);
        if (stepManager == null) {
            return;
        }

        Investigation<?, ?> investigation = context.get(INVESTIGATION);

        // The parser widens to every case for anyone holding the override permission, and it does
        // not care whether a case is closed. Following one is narrower than seeing one: the action
        // bar walks the sender's own open work, so both are still checked here.
        if (!investigation.isDetective(player.getUniqueId()) || investigation.getStatus().isClosed()) {
            Messages.send(player, MessageKeys.STEPS_NOT_A_DETECTIVE,
                    Messages.value("title", InvestigationTitles.display(investigation.getTitle())));
            return;
        }

        stepManager.pinInvestigation(player, investigation.getUniqueIdentifier());
        stepManager.setActionBarEnabled(player, true);
        Messages.send(player, MessageKeys.STEPS_NOW_FOLLOWING, Messages.markup("title", investigation.getTitle()));
    }

    /** Null once the sender has been told the step system is still coming up. */
    private @Nullable DetectiveStepManager stepManager(@NotNull CommandSender sender) {
        try {
            return plugin.getDetectiveStepManager();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.STEPS_SYSTEM_LOADING);
            return null;
        }
    }
}
