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

    @ConfigValue(fieldName = "cooldown-minimessage", comment = "Chat line, so it opens with <prefix> - the shared prefix out of messages.yml. Sent to a player who tries to use a tool that is still on cooldown. Placeholders: %tool_name% (keeps the tool name formatting) and %remaining_time%. Leave empty to disable.")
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
     * <p>The tool name is composed into the template before either is parsed, so its own colours
     * survive - the two sides are both plugin-authored config, which is the case
     * {@link MiniMessageUtil#composeTemplate(String, Map)} exists for. Binding it as a value
     * instead would have printed the tool's markup at the player as literal text, since a value is
     * deliberately never parsed. The remaining time is runtime data and stays a value.
     *
     * @param toolNameMiniMessage the tool's display name, serialized back to MiniMessage
     * @param remainingTime       the formatted time left on the cooldown
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCooldownNotification(
            @NotNull String toolNameMiniMessage,
            @NotNull String remainingTime) {
        if (cooldownMiniMessage == null || cooldownMiniMessage.isBlank()) {
            return null;
        }
        String composed = MiniMessageUtil.composeTemplate(
                cooldownMiniMessage, Map.of("%tool_name%", toolNameMiniMessage));
        return MiniMessageUtil.parseOrPlain(composed, Map.of("%remaining_time%", remainingTime));
    }
}
