package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Message templates for tool notifications.
 * <p>
 * Every template is MiniMessage; a blank or missing template disables that notification entirely.
 * {@code %tool_name%} resolves to the tool's configured display name <em>with its own MiniMessage
 * formatting</em>, so a colored tool name renders colored inside the message.
 */
@Configurable(name = "GeneratedToolNotificationConfig")
public class ToolNotificationConfig {

    @ConfigValue(fieldName = "cooldown-minimessage", comment = "Sent to a player who tries to use a tool that is still on cooldown. Placeholders: %tool_name% (keeps the tool name formatting) and %remaining_time%. Example: <red>%tool_name% <gray>is on cooldown for <yellow>%remaining_time%</yellow>. Leave empty to disable.")
    private final String cooldownMiniMessage;

    public ToolNotificationConfig(@Nullable String cooldownMiniMessage) {
        this.cooldownMiniMessage = cooldownMiniMessage;
    }

    public ToolNotificationConfig(@NotNull GeneratedToolNotificationConfig generated) {
        this(generated.getCooldownMiniMessage());
    }

    /**
     * Message for a player whose tool use was refused because the tool is on cooldown.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCooldownNotification(@NotNull Map<String, String> placeholders) {
        if (cooldownMiniMessage == null || cooldownMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(cooldownMiniMessage, placeholders);
    }
}
