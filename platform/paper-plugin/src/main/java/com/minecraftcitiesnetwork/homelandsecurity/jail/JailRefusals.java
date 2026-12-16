package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The red line a refused jailing shows at the top of the screen it was asked from: the jailing form
 * and Surrender.
 * <p>
 * The jail refuses before it moves anybody, and says why in chat. A dialog covers the chat, so the
 * screen says it too: its own line, then the jail's own words, read from the same lines without the
 * chat prefix: {@code messages.yml} for a jail with no room, no teleport point or a sentence of no
 * length, and the {@code already-jailed-minimessage} template of the jail notifications for a player
 * already serving. A refusal the jail says nothing more about, {@code PlayerOffline}, which no jailing
 * answers today, is the screen's line alone.
 */
public final class JailRefusals {

    private JailRefusals() {
    }

    /**
     * @param refusal    what the jail answered
     * @param jail       the jail asked for
     * @param playerName who was to be jailed
     * @param notifications the jail notification templates, for the already-jailed line
     * @param screenLine the screen's own line, such as "Could not jail Steve."
     */
    public static @NotNull Component line(@NotNull JailResult.Refused refusal, @NotNull Region jail, @NotNull String playerName,
                                          @NotNull JailNotificationSettings notifications, @NotNull Component screenLine) {
        List<Component> parts = new ArrayList<>();
        parts.add(screenLine);
        switch (refusal) {
            case JailResult.NoRegionsAvailable _ -> {
                parts.add(Messages.withoutPrefix(MessageKeys.JAIL_NO_SOLITARY,
                        Messages.value("jail", jail.identifier()), Messages.value("player", playerName)));
                parts.add(Messages.withoutPrefix(MessageKeys.JAIL_ASK_STAFF));
            }
            case JailResult.NoTeleportLocation _ -> {
                parts.add(Messages.withoutPrefix(MessageKeys.JAIL_NO_TELEPORT_LOCATION, Messages.value("jail", jail.identifier())));
                parts.add(Messages.withoutPrefix(MessageKeys.JAIL_ASK_STAFF));
            }
            case JailResult.InvalidSentence _ -> parts.add(Messages.withoutPrefix(MessageKeys.JAIL_SENTENCE_TOO_SHORT));
            case JailResult.Failed failed -> parts.add(Messages.withoutPrefix(failed.messageKey()));
            case JailResult.AlreadyJailed _ ->
                    notifications.alreadyJailedLine(Map.of("%player_name%", playerName)).ifPresent(parts::add);
            case JailResult.PlayerOffline _ -> {
            }
        }
        return Component.join(JoinConfiguration.separator(Component.space()), parts);
    }
}
