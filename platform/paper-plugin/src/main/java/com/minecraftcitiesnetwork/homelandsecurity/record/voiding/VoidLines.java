package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** The charge lines of a void screen, as one component. */
final class VoidLines {

    private VoidLines() {
    }

    /**
     * {@code lines} in order, each appended to the one before it, as the void screens have always joined
     * them. At least one line.
     */
    static @NotNull Component joined(@NotNull List<Component> lines) {
        Component joined = lines.getFirst();
        for (Component line : lines.subList(1, lines.size())) {
            joined = joined.append(line);
        }
        return joined;
    }
}
