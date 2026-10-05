package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.jail.FugitiveManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What a fugitive goes back to serving when they are caught: what was left of the sentence they
 * escaped, plus a minute for each minute they spent at large.
 * <p>
 * The plugin works this out; nobody types it. The jail dialog and the surrender screen show it,
 * and the recapture adds the time at large for real.
 *
 * @param owedMs    what was left of the sentence when they escaped
 * @param atLargeMs how long they have been at large, counted while online
 */
public record RecaptureSentence(long owedMs, long atLargeMs) {

    public long totalMs() {
        return owedMs + atLargeMs;
    }

    /**
     * @return what this player would serve if caught now, or empty when they are not a fugitive
     */
    public static @NotNull Optional<RecaptureSentence> of(@NotNull JailingManager jailingManager, @NotNull Player player) {
        FugitiveManager fugitiveManager = jailingManager.getFugitiveManager();
        if (!fugitiveManager.isFugitive(player)) {
            return Optional.empty();
        }
        return Optional.of(new RecaptureSentence(
                jailingManager.getRemainingSentenceMs(player.getUniqueId()).orElse(0L),
                fugitiveManager.getTimeAtLargeMs(player.getUniqueId()).orElse(0L)));
    }
}
