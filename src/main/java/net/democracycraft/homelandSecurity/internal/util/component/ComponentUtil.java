package net.democracycraft.homelandSecurity.internal.util.component;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class ComponentUtil {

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

    private static @NotNull Component buildFaceComponent(@NotNull Player player) {
        var headObject = ObjectContents
                .playerHead()
                .id(player.getUniqueId())
                .hat(true)
                .build();

        return Component.object(headObject);
    }

}
