package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * Message templates for tool notifications.
 * <p>
 * Every template is MiniMessage; a blank or missing template disables that notification entirely.
 * {@code %tool_name%} resolves to the tool's configured display name <em>with its own MiniMessage
 * formatting</em>, so a colored tool name renders colored inside the message.
 */
@ConfigSerializable
public record ToolNotificationSettings(
        @Setting("cooldown-minimessage") @Required @NotNull String cooldownMiniMessage
) {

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
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getCooldownNotification(
            @NotNull String toolNameMiniMessage,
            @NotNull String remainingTime) {
        if (cooldownMiniMessage.isBlank()) {
            return Optional.empty();
        }
        String composed = MiniMessageUtil.composeTemplate(
                cooldownMiniMessage, Map.of("%tool_name%", toolNameMiniMessage));
        return Optional.of(MiniMessageUtil.parseOrPlain(composed, Map.of("%remaining_time%", remainingTime)));
    }
}
