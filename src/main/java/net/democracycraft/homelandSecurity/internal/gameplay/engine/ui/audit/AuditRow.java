package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/**
 * One row an audit filter produces: what it says, how wide, and what a click does. Kept filter-
 * agnostic so the menu renders every mode the same way and a new filter needs no menu change.
 */
public record AuditRow(@NotNull Component label, int width, @NotNull Consumer<Player> onClick) {
}
