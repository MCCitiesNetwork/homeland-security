package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/**
 * Rewrites an outstanding sentence as staff:
 * {@code /hs admin sentence <player> <add|reduce|set> <duration> [reason]}.
 * <p>
 * Only ever edits a sentence that already exists - there is no way to sentence somebody who was
 * never jailed, because a sentence without a jail has no region to serve it in and no arrest behind
 * it. Use {@code /hs admin jail} for that.
 * <p>
 * Works on offline players: the sentence lives in the database, not in the session. Reducing or
 * setting a sentence down to nothing releases the player through the normal release flow, credited
 * to the staff member who ran the command.
 */
public class SentenceAdminSubModule extends JailAdminSubModuleBase {

    private static final String DEFAULT_REASON = "Adjusted by staff";

    public SentenceAdminSubModule(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public @NotNull String getName() {
        return "sentence";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Adds, reduces or sets a player's remaining jail sentence");
    }

    @Override
    public int getMinArgs() {
        return 3; // player action duration
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        return switch (args.length) {
            case 1 -> completeJailedPlayers(args[0]);
            case 2 -> List.of("add", "reduce", "set").stream()
                    .filter(action -> action.startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
            // Examples rather than completions: the argument is free-form, and showing the shape is
            // the only way an admin learns a unit is required.
            case 3 -> List.of("30s", "10m", "1h", "1h30m", "2d").stream()
                    .filter(example -> example.startsWith(args[2].toLowerCase(Locale.ROOT)))
                    .toList();
            default -> List.of();
        };
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 3) {
            sendUsage(sender);
            return false;
        }

        JailingManager.SentenceAdjustment adjustment = parseAdjustment(args[1]);
        if (adjustment == null) {
            sender.sendMessage(Component.text("Unknown action: " + args[1] + ". Use add, reduce or set.", NamedTextColor.RED));
            return false;
        }

        OptionalLong amount = DurationUtil.parseMillis(args[2]);
        if (amount.isEmpty()) {
            sender.sendMessage(Component.text("Invalid duration: " + args[2]
                    + ". Every number needs a unit, e.g. 30s, 10m, 1h30m, 2d.", NamedTextColor.RED));
            return false;
        }

        JailingManager jailingManager = jailingManager(sender);
        if (jailingManager == null) {
            return false;
        }

        long amountMs = amount.getAsLong();
        String reason = args.length > 3
                ? String.join(" ", Arrays.copyOfRange(args, 3, args.length))
                : DEFAULT_REASON;
        String actor = actorIdentifier(sender);

        withTarget(sender, args[0], target -> {
            long remainingMs = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L);
            if (remainingMs <= 0) {
                sender.sendMessage(Component.text(target.name()
                        + " is not serving a sentence, so there is nothing to adjust. Use /hs admin jail to jail them.",
                        NamedTextColor.YELLOW));
                return;
            }

            jailingManager.adjustSentence(target.uniqueIdentifier(), adjustment, amountMs, actor, reason)
                    // Back to main to read the result: the remaining time advances the sentence row
                    // as it is read, which is a mutation and does not belong on a database thread.
                    .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () ->
                            reportOutcome(sender, target.name(), adjustment, amountMs, remainingMs,
                                    jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L))))
                    .exceptionally(throwable -> {
                        sender.sendMessage(Component.text("Failed to adjust the sentence of " + target.name()
                                + ": " + throwable.getMessage(), NamedTextColor.RED));
                        return null;
                    });
        });

        return true;
    }

    /**
     * Reports what the adjustment did, including the release it may have caused: an admin who
     * reduces a sentence past its end needs to see that the player walked, not just a new total.
     */
    private void reportOutcome(
            @NotNull CommandSender sender,
            @NotNull String targetName,
            @NotNull JailingManager.SentenceAdjustment adjustment,
            long amountMs,
            long previousMs,
            long currentMs
    ) {
        String change = switch (adjustment) {
            case ADD -> "Added " + DurationUtil.format(amountMs) + " to";
            case REDUCE -> "Took " + DurationUtil.format(amountMs) + " off";
            case SET -> "Set";
        };

        sender.sendMessage(Component.text(change + " the sentence of " + targetName + ": "
                + DurationUtil.format(previousMs) + " -> " + DurationUtil.format(currentMs) + ".", NamedTextColor.GREEN));

        if (currentMs <= 0) {
            sender.sendMessage(Component.text("That ended the sentence: " + targetName + " has been released.", NamedTextColor.YELLOW));
        }
    }

    private @Nullable JailingManager.SentenceAdjustment parseAdjustment(@NotNull String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "add" -> JailingManager.SentenceAdjustment.ADD;
            case "reduce" -> JailingManager.SentenceAdjustment.REDUCE;
            case "set" -> JailingManager.SentenceAdjustment.SET;
            default -> null;
        };
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("Usage: /hs admin sentence <player> <add|reduce|set> <duration> [reason]", NamedTextColor.RED));
        sender.sendMessage(Component.text("Durations take a unit: 30s, 10m, 1h30m, 2d.", NamedTextColor.GRAY));
    }
}
