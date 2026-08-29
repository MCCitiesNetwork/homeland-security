package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.DetectiveStepManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The step action bar's switches.
 * <p>
 * Usage:
 * <ul>
 *   <li>{@code /hs steps on} / {@code /hs steps off} - show or hide the step action bar</li>
 *   <li>{@code /hs steps set <investigation title>} - follow a specific investigation; only
 *       investigations the sender is a detective of are accepted, and the tab completer offers
 *       exactly those</li>
 * </ul>
 */
public class StepsCommandModule implements CommandModule {

    private final @NotNull HomelandSecurity plugin;

    public StepsCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "steps";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Controls your investigation step action bar");
    }

    @Override
    public int getMinArgs() {
        return 1; // on | off | set <title>
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(HomelandSecurityPermission.DETECTIVE.getPermission());
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase(Locale.ROOT);
            return List.of("on", "off", "set").stream()
                    .filter(option -> option.startsWith(partial))
                    .toList();
        }

        // The title may span several arguments, so everything after 'set' is matched as one prefix.
        if (args.length >= 2 && args[0].equalsIgnoreCase("set") && sender instanceof Player player) {
            String typedSoFar = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).toLowerCase(Locale.ROOT);
            return ownInvestigationTitles(player).stream()
                    .filter(title -> title.toLowerCase(Locale.ROOT).startsWith(typedSoFar))
                    .toList();
        }

        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players have a step action bar.", NamedTextColor.RED));
            return false;
        }

        DetectiveStepManager stepManager;
        try {
            stepManager = plugin.getDetectiveStepManager();
        } catch (IllegalStateException notReady) {
            sender.sendMessage(Component.text("The step system is still loading. Please try again in a moment.", NamedTextColor.YELLOW));
            return false;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                stepManager.setActionBarEnabled(player, true);
                player.sendMessage(Component.text("Step action bar enabled.", NamedTextColor.GREEN));
                yield true;
            }
            case "off" -> {
                stepManager.setActionBarEnabled(player, false);
                player.sendMessage(Component.text("Step action bar disabled.", NamedTextColor.YELLOW));
                yield true;
            }
            case "set" -> executeSet(player, stepManager, args);
            default -> {
                sendUsage(player);
                yield false;
            }
        };
    }

    private boolean executeSet(@NotNull Player player, @NotNull DetectiveStepManager stepManager, @NotNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /hs steps set <investigation title>", NamedTextColor.RED));
            return false;
        }

        // Titles contain spaces, so the rest of the line is the title; quotes are tolerated
        // because completions may be pasted quoted.
        String requestedTitle = String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                .replace("\"", "").trim();

        // Only own investigations are searched at all, so a title belonging to somebody else's
        // case answers not-found rather than leaking that it exists.
        for (Investigation<?, ?> investigation : ownInvestigations(player)) {
            if (plainTitle(investigation).equalsIgnoreCase(requestedTitle)) {
                stepManager.pinInvestigation(player, investigation.getUniqueIdentifier());
                stepManager.setActionBarEnabled(player, true);
                player.sendMessage(Component.text()
                        .append(Component.text("Your action bar now follows ", NamedTextColor.GREEN))
                        .append(investigation.getTitle())
                        .append(Component.text(".", NamedTextColor.GREEN))
                        .build());
                return true;
            }
        }

        player.sendMessage(Component.text("You are not a detective of any investigation titled '"
                + requestedTitle + "'.", NamedTextColor.RED));
        return false;
    }

    /**
     * The live investigations this player is a detective of - the only ones they may follow.
     */
    private @NotNull List<Investigation<?, ?>> ownInvestigations(@NotNull Player player) {
        if (!plugin.isInvestigationManagerReady()) {
            return List.of();
        }
        return plugin.getInvestigationManager()
                .getInvestigationsByDetectiveUniqueIdentifier(player.getUniqueId()).stream()
                .filter(investigation -> !investigation.getStatus().isClosed())
                .toList();
    }

    private @NotNull List<String> ownInvestigationTitles(@NotNull Player player) {
        return ownInvestigations(player).stream()
                .map(StepsCommandModule::plainTitle)
                .toList();
    }

    private static @NotNull String plainTitle(@NotNull Investigation<?, ?> investigation) {
        return PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
    }

    private void sendUsage(@NotNull Player player) {
        player.sendMessage(Component.text("Usage: /hs steps <on|off|set <investigation title>>", NamedTextColor.RED));
    }
}
