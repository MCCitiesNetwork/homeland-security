package com.minecraftcitiesnetwork.homelandsecurity.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public final class ComponentUtil {

    private ComponentUtil() {
    }

    public static @NotNull Optional<Component> getPlayerFaceComponent(@NotNull Player player) {
        if (!player.isOnline()) {
            return Optional.empty();
        }

        try {
            return Optional.of(buildFaceComponent(player));
        } catch (NoSuchMethodError e) {
            return Optional.of(Component.empty());
        }
    }

    /**
     * The player's head as a {@code <face>} slot for a message template, followed by a space, or
     * nothing when there is no head to show.
     * <p>
     * A slot rather than a hand-built line, because the messages that carry a face are chat and
     * chat carries the plugin's prefix. Binding it means the face joins the message rather than
     * replacing it: a player whose head cannot be resolved still gets told what happened, which is
     * not what the {@code ifPresent} this replaced did.
     */
    public static @NotNull Component faceSlot(@NotNull Player player) {
        return getPlayerFaceComponent(player)
                .map(head -> head.color(NamedTextColor.WHITE).append(Component.space()))
                .orElse(Component.empty());
    }

    private static @NotNull Component buildFaceComponent(@NotNull Player player) {
        var headObject = ObjectContents
                .playerHead()
                .id(player.getUniqueId())
                .hat(true)
                .build();

        return Component.object(headObject);
    }

}
