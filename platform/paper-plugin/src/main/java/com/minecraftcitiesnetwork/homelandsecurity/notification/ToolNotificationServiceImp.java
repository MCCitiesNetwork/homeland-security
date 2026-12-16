package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.ToolNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Config-driven implementation of {@link ToolNotificationService}.
 * <p>
 * This layer only resolves templates from {@link ToolNotificationSettings} — delivery, including the
 * offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to nothing, and nothing is sent, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class ToolNotificationServiceImp extends AbstractNotificationService implements ToolNotificationService {

    private final @NotNull Supplier<ToolNotificationSettings> toolNotificationConfig;

    public ToolNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService,
            @NotNull Supplier<ToolNotificationSettings> toolNotificationConfig) {
        super(plugin, offlineMessageService);
        this.toolNotificationConfig = toolNotificationConfig;
    }

    @Override
    public void notifyCooldown(@NotNull Player player, @NotNull Tool<?> tool, long remainingMs) {
        Optional<ToolNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        ToolNotificationSettings config = loaded.orElseThrow();

        // Serialized back to MiniMessage so the tool name keeps its configured formatting when
        // composed into the template before parsing.
        String toolName = MiniMessage.miniMessage().serialize(tool.keyedDescribable().name());

        config.getCooldownNotification(toolName, DurationUtil.format(remainingMs))
                .ifPresent(message -> notify(player.getUniqueId(), message));
    }

    private @NotNull Optional<ToolNotificationSettings> config() {
        try {
            return Optional.of(toolNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
