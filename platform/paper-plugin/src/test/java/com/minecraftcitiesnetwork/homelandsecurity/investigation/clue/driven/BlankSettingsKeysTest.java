package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassSettings;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * A key an operator left blank is empty in a settings record: an empty string or an empty list. A Nexo
 * item needs no material or name, a plain item that lacks either is refused by name, and a blank list
 * is empty.
 */
class BlankSettingsKeysTest {

    private static DrivenItemClueSettings clue(String material, String name, List<String> lore, List<String> model,
                                               String nexo, List<String> triggers) {
        return new DrivenItemClueSettings("description", "name", "driven-clues", "blank", material, name, lore, false, model,
                nexo, "UNARMED", triggers);
    }

    private static MagnifiedGlassSettings glass(String material, String name, List<String> lore, List<String> model, String nexo) {
        return new MagnifiedGlassSettings("description", "name", "tools", "glass", material, name, lore, false, model, nexo);
    }

    @Test
    @DisplayName("a clue with no material and no Nexo item is refused by name")
    void aClueWithNoMaterialIsRefused() {
        for (String nexo : new String[] {"", "  "}) {
            Assertions.assertThatThrownBy(() -> DrivenItemClueDtoImp.of(clue("", "<white>Tooth", List.of(), List.of(), nexo, List.of())))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("field item-material is missing or null in driven-clues:blank");
        }
    }

    @Test
    @DisplayName("a clue with a material and no name is refused by name")
    void aClueWithNoNameIsRefused() {
        Assertions.assertThatThrownBy(() -> DrivenItemClueDtoImp.of(clue("QUARTZ", "", List.of(), List.of(), "", List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field item-name-mini-message is missing or null in driven-clues:blank");
    }

    @Test
    @DisplayName("a Nexo clue needs no material or name, and a blank Nexo key is no Nexo item")
    void aNexoClueNeedsNoMaterial() {
        DrivenItemClueDtoImp nexo = DrivenItemClueDtoImp.of(clue("", "", List.of(), List.of(), "tooth", List.of()));

        Assertions.assertThat(nexo.nexoIdentifier()).contains("tooth");
        Assertions.assertThat(nexo.itemMaterial()).isEmpty();
        Assertions.assertThat(nexo.itemNameMiniMessage()).isEmpty();
        Assertions.assertThat(nexo.triggerMaterials()).isEmpty();
    }

    @Test
    @DisplayName("a plain clue with blank lists has empty lists, and no Nexo item")
    void aPlainClueWithBlankLists() {
        DrivenItemClueDtoImp plain = DrivenItemClueDtoImp.of(clue("QUARTZ", "<white>Tooth", List.of(), List.of(), "", List.of()));

        Assertions.assertThat(plain.nexoIdentifier()).isEmpty();
        Assertions.assertThat(plain.itemMaterial()).contains("QUARTZ");
        Assertions.assertThat(plain.itemLoreMiniMessage()).isEmpty();
        Assertions.assertThat(plain.triggerMaterials()).isEmpty();
    }

    @Test
    @DisplayName("a tool item reads a blank key the same way")
    void aToolItemReadsBlankKeys() {
        Assertions.assertThatThrownBy(() -> new MagnifiedGlassConfig(glass("", "<white>Glass", List.of(), List.of(), "")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field item-material is missing or null in tools:glass");
        Assertions.assertThatThrownBy(() -> new MagnifiedGlassConfig(glass("GLASS", "", List.of(), List.of(), "")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field item-name-mini-message is missing or null in tools:glass");

        MagnifiedGlassConfig nexo = new MagnifiedGlassConfig(glass("", "", List.of(), List.of(), "glass"));
        Assertions.assertThat(nexo.nexoIdentifier()).contains("glass");
        // A tool with a Nexo item is called what its file says, not by its key and namespace.
        Assertions.assertThat(nexo.nameMiniMessage()).isEqualTo("name");
        Assertions.assertThat(nexo.descriptionMiniMessage()).isEqualTo("description");
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(nexo.keyedDescribable().name())).isEqualTo("name");
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(nexo.keyedDescribable().description()))
                .isEqualTo("description");

        MagnifiedGlassConfig plain = new MagnifiedGlassConfig(glass("GLASS", "<white>Glass", List.of(), List.of(), ""));
        Assertions.assertThat(plain.nexoIdentifier()).isEmpty();
        Assertions.assertThat(plain.itemLoreMiniMessage()).isEmpty();
    }
}
