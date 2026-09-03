package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.CombatState;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * {@code /consent}, also reachable as {@code /hs consent} - whether the player's own death is
 * treated as a crime.
 * <p>
 * With consent on, dying opens no case: no scene, no clues, no search, and nobody charged for it.
 * It is the player's own choice about their own death, so there is no permission on it and no
 * target argument - consenting on somebody else's behalf is the one thing consent cannot mean.
 *
 * <h2>Three forms, not a toggle</h2>
 * Bare {@code /consent} reports the current state and changes nothing; {@code on} and {@code off}
 * set it. A bare toggle would be shorter, but a mistyped or repeated command would silently flip a
 * player into having consented, and finding that out costs them a case they wanted opened.
 *
 * <h2>Not while fighting</h2>
 * Both {@code on} and {@code off} are refused mid-fight, and for opposite reasons: turning it on
 * would erase the case for a fight already underway, and turning it off would spring one on
 * somebody who started swinging at a consenting player. The state a fight starts under is the
 * state it is judged by.
 */
public final class ConsentCommand implements HomelandSecurityCommandBean {

    private final @NotNull HomelandSecurity plugin;

    public ConsentCommand(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> consent = builder.literal("consent");

        return List.of(
                consent
                        .commandDescription(Description.of("Show whether you have consented to being killed"))
                        .handler(this::status)
                        .build(),
                consent.literal("on")
                        .commandDescription(Description.of("Consent to being killed: your death opens no case"))
                        .handler(context -> set(context, true))
                        .build(),
                consent.literal("off")
                        .commandDescription(Description.of("Withdraw consent: your death opens a case again"))
                        .handler(context -> set(context, false))
                        .build()
        );
    }

    /**
     * The same three commands under the top-level {@code /consent} name, on the very handlers the
     * subcommands run, so the short name and the long one cannot drift apart.
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        Command.Builder<Source> consent = manager.commandBuilder("consent");

        return List.of(
                consent
                        .commandDescription(Description.of("Show whether you have consented to being killed"))
                        .handler(this::status)
                        .build(),
                consent.literal("on")
                        .commandDescription(Description.of("Consent to being killed: your death opens no case"))
                        .handler(context -> set(context, true))
                        .build(),
                consent.literal("off")
                        .commandDescription(Description.of("Withdraw consent: your death opens a case again"))
                        .handler(context -> set(context, false))
                        .build()
        );
    }

    private void status(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player == null) {
            return;
        }

        Messages.send(player, plugin.getKillConsentManager().hasConsented(player.getUniqueId())
                ? MessageKeys.CONSENT_STATUS_ON
                : MessageKeys.CONSENT_STATUS_OFF);
    }

    private void set(@NotNull CommandContext<Source> context, boolean on) {
        Player player = player(context);
        if (player == null) {
            return;
        }

        if (CombatState.isInCombat(plugin.getFightManager(), plugin.getServer(), player.getUniqueId())) {
            Messages.send(player, MessageKeys.CONSENT_IN_COMBAT);
            return;
        }

        plugin.getKillConsentManager().setConsenting(player, on);
        // Confirms the state either way: repeating the command is an idempotent no-op, not an error.
        Messages.send(player, on ? MessageKeys.CONSENT_ON : MessageKeys.CONSENT_OFF);
    }

    private @Nullable Player player(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (sender instanceof Player player) {
            return player;
        }
        Messages.send(sender, MessageKeys.CONSENT_PLAYERS_ONLY);
        return null;
    }
}
