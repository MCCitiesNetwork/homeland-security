package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.DescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * Factory for corpse-related describables.
 * <p>
 * Currently uses static english strings so they can later be made configurable.
 */
public final class CorpseKeyedDescribables {

    private static final @NotNull String DEFAULT_NAMESPACE = "homelandsecurity";

    private CorpseKeyedDescribables() {
    }

    /**
     * Default describable for corpse clues.
     */
    public static @NotNull KeyedDescribableDto defaultCorpseKeyedDescribable() {
        // Static key for now; will be replaced by configurable/localized source.
        final String keyNamespace = DEFAULT_NAMESPACE;
        final String keyValue = "corpse_generic";

        final Component name = Component.text("Corpse");
        final Component description = Component.text("A corpse can be used as a clue.");

        return new KeyedDescribableDto(keyNamespace, keyValue, toDto(name, description));
    }

    private static @NotNull DescribableDto toDto(@NotNull Component name, @NotNull Component description) {
        return new DescribableDto(
                PlainTextComponentSerializer.plainText().serialize(name),
                PlainTextComponentSerializer.plainText().serialize(description)
        );
    }
}
