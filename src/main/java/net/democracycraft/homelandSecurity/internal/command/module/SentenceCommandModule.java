package net.democracycraft.homelandSecurity.internal.command.module;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailSentenceMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailSentenceMenu;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Command module for viewing active jail sentences.
 * <p>
 * Usage:
 * <ul>
 *   <li>/hs sentence - shows your own sentence (players only)</li>
 *   <li>/hs sentence &lt;player&gt; - shows another player's sentence; detectives and admins only</li>
 * </ul>
 */
public class SentenceCommandModule implements CommandModule {

    private final HomelandSecurity plugin;

    public SentenceCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "sentence";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Shows your own or another player's jail sentence");
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        // Any-of gate: detectives/admins viewing others must pass even without the self node.
        return List.of(
                HomelandSecurityPermission.JAIL_SENTENCE_SELF.getPermission(),
                HomelandSecurityPermission.DETECTIVE.getPermission(),
                HomelandSecurityPermission.ADMIN_TOOLS.getPermission()
        );
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length != 1 || !canViewOthers(sender)) {
            return List.of();
        }

        String partial = args[0].toLowerCase();
        JailingManager jailingManager;
        try {
            jailingManager = plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            return List.of(); // tab-completing before lateInit finished must not throw
        }
        return Bukkit.getOnlinePlayers().stream()
                .filter(player -> jailingManager.isJailed(player.getUniqueId()))
                .map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(partial))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("The jail system is still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text("Console must specify a player: /hs sentence <player>", NamedTextColor.RED));
                return false;
            }
            showSentence(sender, player.getUniqueId(), player.getName());
            return true;
        }

        // Others' sentences are for detectives and admins only.
        if (!canViewOthers(sender)) {
            sender.sendMessage(Component.text("Only detectives and admins can check other players' sentences.", NamedTextColor.RED));
            return false;
        }

        PlayerTargetResolver.resolve(plugin, args[0])
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found: " + args[0], NamedTextColor.RED));
                        return;
                    }
                    showSentence(sender, target.uniqueIdentifier(), target.name());
                }))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            sender.sendMessage(Component.text("Failed to resolve player: " + ex.getMessage(), NamedTextColor.RED)));
                    return null;
                });
        return true;
    }

    private boolean canViewOthers(@NotNull CommandSender sender) {
        return HomelandSecurityPermission.DETECTIVE.has(sender)
                || HomelandSecurityPermission.ADMIN_TOOLS.has(sender);
    }

    private void showSentence(@NotNull CommandSender sender, @NotNull UUID targetId, @NotNull String targetName) {
        JailingManager jailingManager = plugin.getJailingManager();

        var activeSentence = jailingManager.getActiveSentence(targetId);
        long remainingMs = jailingManager.getRemainingSentenceMs(targetId).orElse(0L);

        JailSentenceMenuConfig config = new JailSentenceMenuConfig(
                plugin.getJailMenuConfigProvider().getJailSentenceMenuConfig(),
                buildPlaceholders(targetName, remainingMs, activeSentence.orElse(null))
        );

        if (activeSentence.isEmpty() || remainingMs <= 0) {
            Component notServing = config.getNotServing();
            // An unfilled template renders empty and the command would answer with silence;
            // a command must always respond, so fall back to a plain default.
            if (PlainTextComponentSerializer.plainText().serialize(notServing).isBlank()) {
                notServing = Component.text(targetName + " has no active sentence.", NamedTextColor.YELLOW);
            }
            sender.sendMessage(notServing);
            return;
        }

        JailSentenceMenu.SentenceState state = resolveState(targetId, activeSentence.get().getServing());

        if (sender instanceof Player viewer) {
            Dialog dialog = DialogFactory.create(new JailSentenceMenu(config, state));
            if (dialog != null) {
                viewer.showDialog(dialog);
            }
            return;
        }

        // Console: text summary instead of a dialog.
        var row = activeSentence.get();
        sender.sendMessage(Component.text("=== Sentence of " + targetName + " ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Status: " + state.name(), NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("Remaining: " + DurationUtil.format(remainingMs), NamedTextColor.WHITE));
        sender.sendMessage(Component.text("Jail: " + (row.getJailRegionIdentifier() != null ? row.getJailRegionIdentifier() : "unknown"), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Reason: " + (row.getReason() != null ? row.getReason() : "N/A"), NamedTextColor.GRAY));
    }

    private @NotNull JailSentenceMenu.SentenceState resolveState(@NotNull UUID targetId, Boolean serving) {
        Player targetOnline = Bukkit.getPlayer(targetId);
        if (targetOnline != null
                && plugin.getJailingManager().getFugitiveManager().isFugitive(targetOnline)) {
            return JailSentenceMenu.SentenceState.FUGITIVE;
        }
        return Boolean.TRUE.equals(serving)
                ? JailSentenceMenu.SentenceState.SERVING
                : JailSentenceMenu.SentenceState.PAUSED;
    }

    private @NotNull Map<String, String> buildPlaceholders(
            @NotNull String targetName,
            long remainingMs,
            @org.jetbrains.annotations.Nullable JailHistoryDao row
    ) {
        // Read each nullable column once: re-calling the accessor after the null check leaves the
        // value unproven for the compiler, and the sentence length would unbox unchecked.
        Long sentenceLengthMs = row == null ? null : row.getSentenceLengthMs();
        String jailRegion = row == null ? null : row.getJailRegionIdentifier();
        String reason = row == null ? null : row.getReason();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", targetName);
        placeholders.put("%remaining_time%", DurationUtil.format(remainingMs));
        placeholders.put("%total_time%", DurationUtil.format(sentenceLengthMs != null ? sentenceLengthMs : 0L));
        placeholders.put("%jail_name%", jailRegion != null ? jailRegion : "unknown");
        placeholders.put("%reason%", reason != null ? reason : "N/A");
        return placeholders;
    }
}
