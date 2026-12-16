package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class SkinsTest {

    @Test
    @DisplayName("a blank texture value is no skin")
    void aBlankValueIsNoSkin() {
        Assertions.assertThat(Skins.of(" ")).isEmpty();
        Assertions.assertThat(Skins.of(" ", "signed")).isEmpty();
    }

    @Test
    @DisplayName("a skin keeps its value and signature")
    void aSkinKeepsItsValueAndSignature() {
        Optional<ProfileProperty> skin = Skins.of("texture", "signed");

        Assertions.assertThat(skin).isPresent();
        Assertions.assertThat(skin.orElseThrow().getName()).isEqualTo(Skins.TEXTURES);
        Assertions.assertThat(skin.orElseThrow().getValue()).isEqualTo("texture");
        Assertions.assertThat(skin.orElseThrow().getSignature()).isEqualTo("signed");
    }

    @Test
    @DisplayName("a blank signature is no signature, and a skin with none has none")
    void aBlankSignatureIsNone() {
        Assertions.assertThat(Skins.of("texture", "").orElseThrow().getSignature()).isNull();
        Assertions.assertThat(Skins.of("texture").orElseThrow().getSignature()).isNull();
    }
}
