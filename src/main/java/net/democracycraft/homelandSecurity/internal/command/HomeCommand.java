package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeMenu;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A bare {@code /hs} - opens Home for a player. The console gets the {@code /hs help} list instead.
 * <p>
 * The command is the root itself, with no literal. Cloud matches a literal after the root before it
 * falls back to the root's own handler, so every {@code /hs <name>} command still runs as before.
 */
public record HomeCommand(@NotNull HomelandSecurity plugin, @NotNull HelpCommand help)
        implements HomelandSecurityCommandBean.Single {

    public HomeCommand {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(help, "help");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        // Unpermissioned: Home shows only the buttons the viewer may use.
        return builder
                .commandDescription(Description.of("Opens Home, with a button for each screen you may use"))
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            help.show(context);
            return;
        }

        HomeMenu.openRoot(player, plugin);
    }
}
