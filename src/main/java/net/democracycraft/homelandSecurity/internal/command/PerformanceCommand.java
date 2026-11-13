package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs performance on|off} - the per-player performance mode.
 * <p>
 * While on, scene corpses render only when the player stands inside the crime scene. No
 * permission on purpose: what a player's own client renders is theirs to decide.
 */
public record PerformanceCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    public PerformanceCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> performance = builder.literal("performance");

        return List.of(
                performance
                        .literal("on")
                        .commandDescription(Description.of("Only render scene corpses while you are inside the scene"))
                        .handler(context -> toggle(context, true))
                        .build(),
                performance
                        .literal("off")
                        .commandDescription(Description.of("Render scene corpses normally again"))
                        .handler(context -> toggle(context, false))
                        .build()
        );
    }

    private void toggle(@NotNull CommandContext<Source> context, boolean on) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.PERFORMANCE_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        plugin.getPerformanceModeManager().setEnabled(player, on);
        // Confirms the state either way: repeating the command is an idempotent no-op, not an error.
        Messages.send(player, on ? MessageKeys.PERFORMANCE_ON : MessageKeys.PERFORMANCE_OFF);
    }
}
