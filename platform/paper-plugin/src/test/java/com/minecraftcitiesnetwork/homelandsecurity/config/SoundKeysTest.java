package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import org.assertj.core.api.Assertions;
import org.bukkit.Particle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A sound or a particle a config file names: blank is off, and a value that is not one is refused once. */
class SoundKeysTest {

    @Test
    @DisplayName("a sound key reads with or without its namespace; blank, whitespace and a word that is not a key read as none")
    void readsASoundKey() {
        Assertions.assertThat(SoundKeys.of(" minecraft:block.bell.use ")).hasValueSatisfying(
                key -> Assertions.assertThat(key.asString()).isEqualTo("minecraft:block.bell.use"));
        Assertions.assertThat(SoundKeys.of("block.note_block.hat")).hasValueSatisfying(
                key -> Assertions.assertThat(key.asString()).isEqualTo("minecraft:block.note_block.hat"));
        Assertions.assertThat(SoundKeys.of("")).isEmpty();
        Assertions.assertThat(SoundKeys.of("   ")).isEmpty();
        Assertions.assertThat(SoundKeys.of("Not A Key")).isEmpty();
    }

    @Test
    @DisplayName("each written sound that is not a key is refused once, in file order; a blank one is not")
    void refusesInFileOrder() {
        List<String> refusals = new ArrayList<>();
        SoundSettings settings = () -> SoundSettings.ordered("first-sound", "Bad One", "second-sound", "", "third-sound", "Bad Two",
                "fourth-sound", "block.bell.use");

        SoundKeys.refuseInvalid("a.yml", settings, refusals::add);

        Assertions.assertThat(refusals).hasSize(2);
        Assertions.assertThat(refusals.get(0)).contains("a.yml", "'first-sound'", "'Bad One'", "leave it blank for none");
        Assertions.assertThat(refusals.get(1)).contains("'third-sound'", "'Bad Two'");
    }

    @Test
    @DisplayName("a particle name reads with or without its namespace; blank and a word that is not one read as none, refused once")
    void readsAParticleName() {
        Assertions.assertThat(ParticleNames.of("electric_spark")).contains(Particle.ELECTRIC_SPARK);
        Assertions.assertThat(ParticleNames.of(" minecraft:Dust_Plume ")).contains(Particle.DUST_PLUME);
        Assertions.assertThat(ParticleNames.of("")).isEmpty();
        Assertions.assertThat(ParticleNames.of("sparkles")).isEmpty();
        Assertions.assertThat(ParticleNames.of("Not A Particle")).isEmpty();

        List<String> refusals = new ArrayList<>();
        ParticleNames.refuseInvalid("taser.yml", () -> Map.of("particle", "sparkles"), refusals::add);
        Assertions.assertThat(refusals).singleElement().asString().contains("taser.yml", "'particle'", "'sparkles'", "minecraft:crit");
    }

    @Test
    @DisplayName("the replay's two particle names are checked at load like the tools' are")
    void theReplayParticlesAreRefused() throws IOException {
        ReplaySettings config = ConfigBlankSwitchTest.read("game-config/replay/replay-config.yml", ReplaySettings.class,
                "firearm-tracer-particle", " 'end_rodd'");
        List<String> refusals = new ArrayList<>();
        ParticleNames.refuseInvalid("replay-config.yml", config, refusals::add);
        Assertions.assertThat(refusals).singleElement().asString().contains("replay-config.yml", "'firearm-tracer-particle'", "'end_rodd'");
    }
}
