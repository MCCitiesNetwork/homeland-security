package net.democracycraft.homelandSecurity.internal.util.weapon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * What a weapon is called on a case screen.
 * <p>
 * A gun is an iron hoe with a title on it, and a case that says the victim was beaten with an
 * iron hoe is wrong in the way that gets noticed. Resolution order: the firearms plugin's title,
 * then the item's own name, then the material said plainly. Names are player-visible so nothing
 * here is markup; bind the result as a value, never compose it into a template.
 */
public final class WeaponLabels {

    /**
     * Compared by constant rather than {@code Material.isAir()}, which reaches into the block
     * registry and needs a running server for a question three constants answer.
     */
    private static final Set<Material> AIR = Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);

    private WeaponLabels() {
    }

    /** Empty for an empty hand, so the caller can say 'bare hands' in its own words. */
    public static @NotNull Optional<String> name(@Nullable ItemStack item) {
        if (item == null || AIR.contains(item.getType())) return Optional.empty();
        Optional<String> title = Firearms.weaponTitle(item).map(WeaponLabels::humaniseTitle);
        if (title.isPresent()) return title;
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            Component display = meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
            if (display != null) {
                String plain = PlainTextComponentSerializer.plainText().serialize(display).strip();
                if (!plain.isEmpty()) return Optional.of(plain);
            }
        }
        return Optional.of(humaniseMaterial(item.getType().name()));
    }

    /** {@code AK_47} reads as {@code AK 47}; a title somebody wrote with spaces is left alone. */
    static @NotNull String humaniseTitle(@NotNull String title) {
        return title.replace('_', ' ').strip();
    }

    /** {@code IRON_SWORD} reads as {@code iron sword}, the way the suspect screen always has. */
    static @NotNull String humaniseMaterial(@NotNull String material) {
        return material.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
