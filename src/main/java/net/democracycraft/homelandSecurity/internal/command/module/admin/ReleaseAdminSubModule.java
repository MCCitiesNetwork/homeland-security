package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

/**
 * Ends a sentence early as staff: {@code /hs admin release <player> [reason]}.
 * <p>
 * Goes through the ordinary release, so the {@code RELEASE} audit row, the wanted-level reset and
 * the release notification all happen exactly as they would when a sentence runs out. The player is
 * not teleported anywhere - like every other release, they simply walk out.
 * <p>
 * Works on offline players: the sentence lives in the database, not in the session.
 */
public class ReleaseAdminSubModule extends JailAdminSubModuleBase {

    private static final String DEFAULT_REASON = "Released by staff";

    public ReleaseAdminSubModule(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public @NotNull String getName() {
        return "release";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Releases a jailed player early, online or offline");
    }

    @Override
    public int getMinArgs() {
        return 1; // player
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        return completeJailedPlayers(args[0]);
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin release <player> [reason]", NamedTextColor.RED));
            return false;
        }

        JailingManager jailingManager = jailingManager(sender);
        if (jailingManager == null) {
            return false;
        }

        String reason = args.length > 1
                ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                : DEFAULT_REASON;
        String actor = actorIdentifier(sender);

        withTarget(sender, args[0], target -> {
            long remainingMs = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L);
            if (remainingMs <= 0) {
                sender.sendMessage(Component.text(target.name() + " is not serving a sentence.", NamedTextColor.YELLOW));
                return;
            }

            jailingManager.releaseSentence(target.uniqueIdentifier(), actor, reason)
                    .thenRun(() -> sender.sendMessage(Component.text(
                            "Released " + target.name() + ", waiving " + DurationUtil.format(remainingMs) + ".",
                            NamedTextColor.GREEN)))
                    .exceptionally(throwable -> {
                        sender.sendMessage(Component.text("Failed to release " + target.name() + ": "
                                + throwable.getMessage(), NamedTextColor.RED));
                        return null;
                    });
        });

        return true;
    }
}
