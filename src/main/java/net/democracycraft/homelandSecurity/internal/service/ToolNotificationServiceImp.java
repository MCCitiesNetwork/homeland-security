package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.service.ToolNotificationService;
import net.democracycraft.homelandSecurity.internal.data.config.notification.ToolNotificationConfig;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Config-driven implementation of {@link ToolNotificationService}.
 * <p>
 * This layer only resolves templates from {@link ToolNotificationConfig} — delivery, including the
 * offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to {@code null}, which the delivery layer drops, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class ToolNotificationServiceImp extends AbstractNotificationService implements ToolNotificationService {

    public ToolNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void notifyCooldown(@NotNull Player player, @NotNull Tool<?> tool, long remainingMs) {
        ToolNotificationConfig config = config();
        if (config == null) {
            return;
        }

        // Serialized back to MiniMessage so the tool name keeps its configured formatting when
        // substituted into the template before parsing.
        String toolName = MiniMessage.miniMessage().serialize(tool.getKeyedDescribable().getName());

        notify(player.getUniqueId(), config.getCooldownNotification(Map.of(
                "%tool_name%", toolName,
                "%remaining_time%", DurationUtil.format(remainingMs)
        )));
    }

    private @Nullable ToolNotificationConfig config() {
        try {
            return plugin.getToolNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
