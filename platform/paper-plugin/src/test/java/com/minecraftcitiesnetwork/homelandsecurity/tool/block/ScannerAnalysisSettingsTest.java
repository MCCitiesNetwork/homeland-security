package com.minecraftcitiesnetwork.homelandsecurity.tool.block;

import java.util.ArrayList;
import java.util.List;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import net.kyori.adventure.key.Key;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class ScannerAnalysisSettingsTest {

    private static ScannerAnalysisSettings withSounds(String working, String complete) {
        return new ScannerAnalysisSettings(20, 40, working, 10, 0.8F, 1.1F, complete, 0.9F, 1.2F, "<bar>", 20);
    }

    private static List<String> refusals(ScannerAnalysisSettings config) {
        List<String> refused = new ArrayList<>();
        SoundKeys.refuseInvalid("scanner-analysis-config.yml", config, refused::add);
        return refused;
    }

    @Test
    void aSoundKeyPlaysAndIsNotReported() {
        ScannerAnalysisSettings config = withSounds("minecraft:block.stone.hit", "block.note_block.chime");

        Assertions.assertThat(SoundKeys.of(config.workingSound())).contains(Key.key("minecraft:block.stone.hit"));
        Assertions.assertThat(SoundKeys.of(config.completeSound())).contains(Key.key("minecraft:block.note_block.chime"));
        Assertions.assertThat(refusals(config)).isEmpty();
    }

    @Test
    void aBlankSoundIsOffAndNotReported() {
        ScannerAnalysisSettings config = withSounds("", " ");

        Assertions.assertThat(config.playsWorkingSound()).isFalse();
        Assertions.assertThat(config.playsCompleteSound()).isFalse();
        Assertions.assertThat(refusals(config)).isEmpty();
    }

    @Test
    void aSoundThatIsNotAKeyPlaysNothingAndIsReportedWithTheFix() {
        ScannerAnalysisSettings config = withSounds("Block Stone Hit", "minecraft:block.anvil.land");

        Assertions.assertThat(config.playsWorkingSound()).isFalse();
        Assertions.assertThat(refusals(config)).singleElement().asString()
                .contains("working-sound", "'Block Stone Hit'", "leave it blank for none");
    }
}
