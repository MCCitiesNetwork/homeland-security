package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FinesSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitSettings;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PayoutsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCameraSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.ScannerAnalysisSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.ToolNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import java.util.stream.IntStream;
import org.assertj.core.api.Assertions;
import org.bukkit.GameMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;

/**
 * A value that is switched off by leaving it blank is a string that is never null: the record holds
 * the empty string, and a method says whether it is on. The shipped files are read through the
 * plugin's own loader with one key written as nothing, as whitespace, or left out, which is what
 * an operator's file can hold. A key written with nothing after it reads as blank; a key left out
 * is filled from the shipped file.
 */
class ConfigBlankSwitchTest {

    /**
     * The shipped file read into {@code type}. {@code edits} maps a key to the text written after
     * its colon, or to null to leave the key out.
     */
    static <T> T read(String resource, Class<T> type, Map<String, String> edits) throws IOException {
        String text;
        try (InputStream stream = ConfigBlankSwitchTest.class.getResourceAsStream("/" + resource)) {
            Assertions.assertThat(stream).as(resource + " ships in the jar").isNotNull();
            text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        edits.forEach((key, written) -> edit(lines, resource, key, written));
        return throughLoader(resource, type, String.join("\n", lines));
    }

    /**
     * {@code text}, as an operator's copy of {@code resource}, read the way the plugin reads it: keys
     * it lacks filled from the shipped file, keys written with nothing after them blanked by the
     * type, then mapped.
     */
    static <T> T throughLoader(String resource, Class<T> type, String text) throws IOException {
        Path dataFolder = Files.createTempDirectory("hs-config");
        try {
            Path file = dataFolder.resolve(resource);
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
            BundledYaml files = ShippedConfigs.files(dataFolder);
            ConfigManager.Peeked<T> peeked = ConfigManager.peekNow(files, resource, type);
            Assertions.assertThat(peeked.unreadable()).as(resource + " reads").isEmpty();
            return peeked.value();
        } finally {
            try (Stream<Path> walk = Files.walk(dataFolder)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
    }

    /** Writes {@code written} after {@code key}'s colon in {@code lines}, or takes the key out when it is null. */
    private static void edit(List<String> lines, String resource, String key, String written) {
        List<Integer> found = IntStream.range(0, lines.size())
                .filter(line -> lines.get(line).startsWith(key + ":"))
                .boxed().toList();
        Assertions.assertThat(found).as(key + " appears exactly once in " + resource).hasSize(1);
        int at = found.getFirst();
        // A list key's items sit on the lines under it, and go with it.
        while (at + 1 < lines.size() && (lines.get(at + 1).startsWith(" ") || lines.get(at + 1).startsWith("-"))) {
            lines.remove(at + 1);
        }
        if (written == null) {
            lines.remove(at);
        } else {
            lines.set(at, key + ":" + written);
        }
    }

    static <T> T read(String resource, Class<T> type, String key, String written) throws IOException {
        return read(resource, type, Map.of(key, written));
    }

    @Test
    @DisplayName("a replay particle key left blank or blank-looking draws nothing and does not throw; one left out is the shipped one")
    void aBlankParticleDrawsNothing() throws IOException {
        String resource = "game-config/replay/replay-config.yml";
        List<ReplaySettings> configs = new ArrayList<>();
        for (String written : List.of("", " '   '")) {
            configs.add(read(resource, ReplaySettings.class,
                    Map.of("firearm-tracer-particle", written, "firearm-muzzle-flash-particle", written)));
        }

        for (ReplaySettings config : configs) {
            Assertions.assertThat(config.firearmTracerParticle()).isEmpty();
            Assertions.assertThat(config.firearmMuzzleFlashParticle()).isEmpty();
            Assertions.assertThat(config.drawsFirearmTracer()).isFalse();
            Assertions.assertThat(config.drawsFirearmMuzzleFlash()).isFalse();
        }
        ReplaySettings absent = readWithout(resource, ReplaySettings.class, "firearm-tracer-particle", "firearm-muzzle-flash-particle");
        Assertions.assertThat(absent.firearmTracerParticle()).isEqualTo("end_rod");
        Assertions.assertThat(absent.firearmMuzzleFlashParticle()).isEqualTo("smoke");
    }

    @Test
    @DisplayName("a replay particle name is stripped and lower-cased, and is on")
    void aSetParticleIsUsed() throws IOException {
        ReplaySettings config = read("game-config/replay/replay-config.yml", ReplaySettings.class,
                Map.of("firearm-tracer-particle", " '  End_Rod '", "firearm-muzzle-flash-particle", " 'Flame'"));

        Assertions.assertThat(config.firearmTracerParticle()).isEqualTo("end_rod");
        Assertions.assertThat(config.firearmMuzzleFlashParticle()).isEqualTo("flame");
        Assertions.assertThat(config.drawsFirearmTracer()).isTrue();
        Assertions.assertThat(config.drawsFirearmMuzzleFlash()).isTrue();
    }

    static <T> T readWithout(String resource, Class<T> type, String... keys) throws IOException {
        Map<String, String> edits = new HashMap<>();
        for (String key : keys) {
            edits.put(key, null);
        }
        return read(resource, type, edits);
    }

    @Test
    @DisplayName("a replay gamemode that is blank, or absent and so the shipped 'current', leaves the viewer as they are; a real one is used")
    void theReplayGamemodeBlankMeansCurrent() throws IOException {
        String resource = "game-config/replay/replay-config.yml";
        for (String written : List.of("", " '  '")) {
            ReplaySettings config = read(resource, ReplaySettings.class, "gamemode-during-replay", written);
            Assertions.assertThat(config.gamemodeDuringReplay()).isEqualTo(ReplaySettings.GAMEMODE_CURRENT);
            Assertions.assertThat(config.gameModeDuringReplay()).isEmpty();
        }
        ReplaySettings absent = readWithout(resource, ReplaySettings.class, "gamemode-during-replay");
        Assertions.assertThat(absent.gameModeDuringReplay()).isEmpty();
        Assertions.assertThat(absent.isGameModeValueMalformed()).isFalse();

        ReplaySettings set = read(resource, ReplaySettings.class, "gamemode-during-replay", " ' Creative '");
        Assertions.assertThat(set.gameModeDuringReplay()).contains(GameMode.CREATIVE);
    }

    @Test
    @DisplayName("a lead-in of zero is kept, a negative one reads as three seconds, and the margin does the same at 0.75")
    void theLeadInAndMarginFloorsAreHeldByTheRecord() throws IOException {
        String resource = "game-config/replay/replay-config.yml";

        Assertions.assertThat(read(resource, ReplaySettings.class, "lead-in-seconds", " 0").leadInSeconds()).isZero();
        Assertions.assertThat(read(resource, ReplaySettings.class, "lead-in-seconds", " -1").leadInSeconds()).isEqualTo(3.0D);
        Assertions.assertThat(read(resource, ReplaySettings.class, "lead-in-seconds", " 2").leadInMs()).isEqualTo(2000L);
        Assertions.assertThat(read(resource, ReplaySettings.class, "pause-trim-margin-seconds", " -5").pauseTrimMarginMs())
                .isEqualTo(750L);
        Assertions.assertThat(read(resource, ReplaySettings.class, "pause-trim-margin-seconds", " 0").pauseTrimMarginMs()).isZero();
    }

    @Test
    @DisplayName("the camera's game mode and post-death behaviour hold their defaults when blank or absent")
    void theCameraDefaultsAreHeldByTheRecord() throws IOException {
        String camera = "game-config/replay/camera-config.yml";
        Assertions.assertThat(read(camera, ReplayCameraSettings.class, "camera-gamemode", "").cameraGameMode())
                .isEqualTo(GameMode.SPECTATOR);
        Assertions.assertThat(readWithout(camera, ReplayCameraSettings.class, "camera-gamemode").cameraGameMode())
                .isEqualTo(GameMode.SPECTATOR);
        Assertions.assertThat(read(camera, ReplayCameraSettings.class, "camera-gamemode", " 'nonsense'").cameraGameMode())
                .isEqualTo(GameMode.SPECTATOR);
        Assertions.assertThat(read(camera, ReplayCameraSettings.class, "camera-gamemode", " ' adventure '").cameraGameMode())
                .isEqualTo(GameMode.ADVENTURE);

        String path = "game-config/replay/camera-path.yml";
        Assertions.assertThat(read(path, CameraPathSettings.class, "post-death-behavior", "").postDeathBehaviorMode())
                .isEqualTo(CameraPathSettings.PostDeathBehavior.HOLD);
        Assertions.assertThat(readWithout(path, CameraPathSettings.class, "post-death-behavior").postDeathBehaviorMode())
                .isEqualTo(CameraPathSettings.PostDeathBehavior.HOLD);
        Assertions.assertThat(read(path, CameraPathSettings.class, "post-death-behavior", " 'Pull-Back'").postDeathBehaviorMode())
                .isEqualTo(CameraPathSettings.PostDeathBehavior.PULL_BACK);
    }

    @Test
    @DisplayName("each fugitive grace sound is off when blank, whitespace or not a key, the shipped one when absent, and on for a real key")
    void theGraceSoundsAreOffWhenBlank() throws IOException {
        String resource = "game-config/jailing-config.yml";
        for (String written : List.of("", " '   '", " 'Not A Key'")) {
            JailingSettings config = read(resource, JailingSettings.class, Map.of(
                    "fugitive-grace-sound-first", written, "fugitive-grace-sound-second", written,
                    "fugitive-grace-sound-third", written, "fugitive-grace-final-sound", written));
            Assertions.assertThat(config.playsFugitiveGraceSoundFirst()).as(written).isFalse();
            Assertions.assertThat(config.playsFugitiveGraceSoundSecond()).as(written).isFalse();
            Assertions.assertThat(config.playsFugitiveGraceSoundThird()).as(written).isFalse();
            Assertions.assertThat(config.playsFugitiveGraceFinalSound()).as(written).isFalse();
        }
        JailingSettings absent = readWithout(resource, JailingSettings.class, "fugitive-grace-sound-first",
                "fugitive-grace-sound-second", "fugitive-grace-sound-third", "fugitive-grace-final-sound");
        Assertions.assertThat(absent.playsFugitiveGraceSoundFirst()).isTrue();
        Assertions.assertThat(absent.fugitiveGraceSoundFirstKey().asString()).isEqualTo("minecraft:block.bell.use");
        Assertions.assertThat(absent.playsFugitiveGraceFinalSound()).isTrue();

        JailingSettings set = read(resource, JailingSettings.class, Map.of("fugitive-grace-sound-first", " ' minecraft:block.bell.use '",
                "fugitive-grace-final-sound", " 'block.note_block.hat'"));
        Assertions.assertThat(set.playsFugitiveGraceSoundFirst()).isTrue();
        Assertions.assertThat(set.fugitiveGraceSoundFirstKey().asString()).isEqualTo("minecraft:block.bell.use");
        Assertions.assertThat(set.fugitiveGraceFinalSoundKey().asString()).isEqualTo("minecraft:block.note_block.hat");
    }

    @Test
    @DisplayName("the release point is off when its world is blank or whitespace, is the shipped one when absent, and keeps a real name stripped")
    void theReleasePointIsOffWhenItsWorldIsBlank() throws IOException {
        String resource = "game-config/jailing-config.yml";
        for (String written : List.of("", " '  '")) {
            JailingSettings config = read(resource, JailingSettings.class, "release-teleport-world", written);
            Assertions.assertThat(config.isReleaseTeleportConfigured()).as(written).isFalse();
            Assertions.assertThat(config.releaseTeleportWorld()).isEmpty();
        }
        JailingSettings absent = readWithout(resource, JailingSettings.class, "release-teleport-world");
        Assertions.assertThat(absent.isReleaseTeleportConfigured()).isTrue();
        Assertions.assertThat(absent.releaseTeleportWorld()).isEqualTo("Reveille");

        JailingSettings set = read(resource, JailingSettings.class, "release-teleport-world", " '  Reveille '");
        Assertions.assertThat(set.isReleaseTeleportConfigured()).isTrue();
        Assertions.assertThat(set.releaseTeleportWorld()).isEqualTo("Reveille");
    }

    @Test
    @DisplayName("the serving task and the autosave are never faster than their floors, and a good value passes through")
    void theJailingIntervalFloorsAreHeldByTheRecord() throws IOException {
        String resource = "game-config/jailing-config.yml";

        Assertions.assertThat(read(resource, JailingSettings.class, "sentence-task-interval-seconds", " 0")
                .sentenceTaskIntervalSeconds()).isEqualTo(1);
        Assertions.assertThat(read(resource, JailingSettings.class, "sentence-task-interval-seconds", " 5")
                .sentenceTaskIntervalMillis()).isEqualTo(5000L);
        Assertions.assertThat(read(resource, JailingSettings.class, "sentence-autosave-interval-seconds", " 3")
                .sentenceAutosaveIntervalSeconds()).isEqualTo(10);
        Assertions.assertThat(read(resource, JailingSettings.class, "sentence-autosave-interval-seconds", " 90")
                .sentenceAutosaveIntervalMillis()).isEqualTo(90_000L);
    }

    @Test
    @DisplayName("the kill limit's decay times and sweep hold their defaults and floors in the record")
    void theKillLimitFloorsAreHeldByTheRecord() throws IOException {
        String resource = "game-config/kill-limit-config.yml";
        Assertions.assertThat(read(resource, KillLimitSettings.class, "per-victim-decay-minutes", " 0").perVictimDecayMinutes()).isEqualTo(60);
        Assertions.assertThat(read(resource, KillLimitSettings.class, "total-decay-minutes", " -4").totalDecayMillis())
                .isEqualTo(60L * 60_000L);
        Assertions.assertThat(read(resource, KillLimitSettings.class, "per-victim-decay-minutes", " 5").perVictimDecayMillis())
                .isEqualTo(5L * 60_000L);
        Assertions.assertThat(read(resource, KillLimitSettings.class, "sweep-interval-seconds", " 4").sweepIntervalSeconds()).isEqualTo(30);
        Assertions.assertThat(read(resource, KillLimitSettings.class, "sweep-interval-seconds", " 5").sweepIntervalTicks()).isEqualTo(100L);
        Assertions.assertThat(read(resource, KillLimitSettings.class, "sweep-interval-seconds", " 45").sweepIntervalTicks()).isEqualTo(900L);
    }

    @Test
    @DisplayName("the default fine government is off when blank, whitespace or absent (it ships blank), and trimmed when set")
    void theFineGovernmentIsOffWhenBlank() throws IOException {
        String resource = "game-config/fines-config.yml";
        for (String written : List.of("", " '   '")) {
            FinesSettings config = read(resource, FinesSettings.class, "default-fine-government", written);
            Assertions.assertThat(config.hasDefaultFineGovernment()).as(written).isFalse();
            Assertions.assertThat(config.defaultFineGovernment()).isEmpty();
        }
        Assertions.assertThat(readWithout(resource, FinesSettings.class, "default-fine-government").hasDefaultFineGovernment()).isFalse();

        FinesSettings set = read(resource, FinesSettings.class, "default-fine-government", " ' 42 '");
        Assertions.assertThat(set.hasDefaultFineGovernment()).isTrue();
        Assertions.assertThat(set.defaultFineGovernment()).isEqualTo("42");
        Assertions.assertThat(read(resource, FinesSettings.class, "collection-interval-seconds", " 1").collectionIntervalSeconds())
                .isEqualTo(FinesSettings.MINIMUM_COLLECTION_INTERVAL_SECONDS);
    }

    @Test
    @DisplayName("each default payout government is off when blank, whitespace or absent (they ship blank)")
    void thePayoutGovernmentsAreOffWhenBlank() throws IOException {
        String resource = "game-config/payouts-config.yml";
        for (String written : List.of("", " '   '")) {
            PayoutsSettings config = read(resource, PayoutsSettings.class, Map.of(
                    "default-arrest-government", written, "default-solved-case-government", written));
            Assertions.assertThat(config.hasDefaultArrestGovernment()).as(written).isFalse();
            Assertions.assertThat(config.hasDefaultSolvedCaseGovernment()).as(written).isFalse();
        }
        PayoutsSettings absent = readWithout(resource, PayoutsSettings.class, "default-arrest-government", "default-solved-case-government");
        Assertions.assertThat(absent.hasDefaultArrestGovernment()).isFalse();
        Assertions.assertThat(absent.hasDefaultSolvedCaseGovernment()).isFalse();

        PayoutsSettings set = read(resource, PayoutsSettings.class, Map.of(
                "default-arrest-government", " ' 7 '", "default-solved-case-government", " 'abc'"));
        Assertions.assertThat(set.hasDefaultArrestGovernment()).isTrue();
        Assertions.assertThat(set.defaultArrestGovernment()).isEqualTo("7");
        Assertions.assertThat(set.defaultSolvedCaseGovernment()).isEqualTo("abc");
    }

    @Test
    @DisplayName("the step-changed sound and the open-case link are off when blank or whitespace, and the shipped ones when absent")
    void theDetectiveSoundAndLinkAreOffWhenBlank() throws IOException {
        String resource = "game-config/notification-config/detective-notifications-config.yml";
        for (String written : List.of("", " '   '")) {
            DetectiveNotificationSettings config = read(resource, DetectiveNotificationSettings.class, Map.of(
                    "step-changed-sound", written, "open-case-link-minimessage", written));
            Assertions.assertThat(config.playsStepChangedSound()).as(written).isFalse();
            Assertions.assertThat(config.stepChangedSound()).isEmpty();
            Assertions.assertThat(config.hasOpenCaseLink()).as(written).isFalse();
            Assertions.assertThat(config.openCaseLinkMiniMessage()).isEmpty();
        }
        DetectiveNotificationSettings absent = readWithout(resource, DetectiveNotificationSettings.class,
                "step-changed-sound", "open-case-link-minimessage");
        Assertions.assertThat(absent.playsStepChangedSound()).isTrue();
        Assertions.assertThat(absent.stepChangedSound()).isEqualTo("minecraft:block.note_block.pling");
        Assertions.assertThat(absent.hasOpenCaseLink()).isTrue();

        DetectiveNotificationSettings shipped = read(resource, DetectiveNotificationSettings.class, Map.of());
        Assertions.assertThat(shipped.playsStepChangedSound()).isTrue();
        Assertions.assertThat(shipped.stepChangedSound()).isEqualTo("minecraft:block.note_block.pling");
        Assertions.assertThat(shipped.hasOpenCaseLink()).isTrue();
    }

    @Test
    @DisplayName("a notification template left blank switches that notification off without throwing; one left out is the shipped one")
    void aBlankTemplateSwitchesTheNotificationOff() throws IOException {
        String resource = "game-config/notification-config/detective-notifications-config.yml";
        DetectiveNotificationSettings blank = read(resource, DetectiveNotificationSettings.class, Map.of(
                "investigation-cold-minimessage", "", "investigation-reported-minimessage", " '  '"));
        Assertions.assertThat(blank.investigationColdMiniMessage()).isEmpty();
        Assertions.assertThat(blank.getInvestigationColdNotification(Map.of())).isEmpty();
        Assertions.assertThat(blank.getInvestigationReportedNotification(Map.of(), "")).isEmpty();

        DetectiveNotificationSettings absent = readWithout(resource, DetectiveNotificationSettings.class, "investigation-cold-minimessage");
        Assertions.assertThat(absent.investigationColdMiniMessage()).startsWith("<prefix> <white>%investigation_title%");
        Assertions.assertThat(absent.getInvestigationColdNotification(Map.of())).isPresent();

        ToolNotificationSettings tool = read("game-config/notification-config/tool-notifications-config.yml",
                ToolNotificationSettings.class, "cooldown-minimessage", "");
        Assertions.assertThat(tool.cooldownMiniMessage()).isEmpty();
        Assertions.assertThat(tool.getCooldownNotification("Taser", "5s")).isEmpty();
    }

    @Test
    @DisplayName("the scanner's sounds and action bar are off when blank or whitespace, and on when set or absent")
    void theScannerSwitchesAreOffWhenBlank() throws IOException {
        String resource = "game-config/tool-configs/scanner-analysis-config.yml";
        for (String written : List.of("", " '   '")) {
            ScannerAnalysisSettings config = read(resource, ScannerAnalysisSettings.class, Map.of(
                    "working-sound", written, "complete-sound", written, "actionbar-line", written));
            Assertions.assertThat(config.playsWorkingSound()).as(written).isFalse();
            Assertions.assertThat(config.playsCompleteSound()).as(written).isFalse();
            Assertions.assertThat(config.showsActionBar()).as(written).isFalse();
        }
        ScannerAnalysisSettings absent = readWithout(resource, ScannerAnalysisSettings.class,
                "working-sound", "complete-sound", "actionbar-line");
        Assertions.assertThat(absent.playsWorkingSound()).isTrue();
        Assertions.assertThat(absent.showsActionBar()).isTrue();

        ScannerAnalysisSettings shipped = read(resource, ScannerAnalysisSettings.class, Map.of());
        Assertions.assertThat(shipped.playsWorkingSound()).isTrue();
        Assertions.assertThat(shipped.playsCompleteSound()).isTrue();
        Assertions.assertThat(shipped.showsActionBar()).isTrue();
    }

    @Test
    @DisplayName("a batch's duration uses the floors the record holds: at least a tick per clue and a tick overall")
    void theAnalysisDurationUsesTheHeldFloors() throws IOException {
        String resource = "game-config/tool-configs/scanner-analysis-config.yml";
        ScannerAnalysisSettings floored = read(resource, ScannerAnalysisSettings.class, Map.of("ticks-per-clue", " 0", "minimum-ticks", " -3"));

        Assertions.assertThat(floored.ticksPerClue()).isEqualTo(1);
        Assertions.assertThat(floored.minimumTicks()).isEqualTo(1);
        Assertions.assertThat(floored.durationTicks(0)).isEqualTo(1L);
        Assertions.assertThat(floored.durationTicks(7)).isEqualTo(7L);

        ScannerAnalysisSettings good = read(resource, ScannerAnalysisSettings.class, Map.of("ticks-per-clue", " 30", "minimum-ticks", " 40"));
        Assertions.assertThat(good.durationTicks(1)).isEqualTo(40L);
        Assertions.assertThat(good.durationTicks(3)).isEqualTo(90L);
        Assertions.assertThat(read(resource, ScannerAnalysisSettings.class, "working-sound-pitch", " 0").workingSoundPitch()).isEqualTo(1.0F);
    }

    @Test
    @DisplayName("a tool's Nexo item, lore and model data read as empty, never null, when blank, and as shipped when absent")
    void aToolsBlankListsAndNexoItemAreEmpty() throws IOException {
        String resource = "game-config/tool-configs/baton-config.yml";
        BatonToolSettings absent = readWithout(resource, BatonToolSettings.class,
                "nexo-identifier", "item-lore-mini-message", "custom-model-data-component-tags");
        Assertions.assertThat(absent.nexoIdentifier()).isEqualTo("hs_baton");
        Assertions.assertThat(absent.itemLoreMiniMessage()).contains("<yellow>Type:</yellow> <white>Melee Weapon</white>");
        Assertions.assertThat(absent.customModelDataComponentStrings()).containsExactly("baton_model");

        BatonToolSettings blank = read(resource, BatonToolSettings.class, Map.of("nexo-identifier", "", "custom-model-data-component-tags", ""));
        Assertions.assertThat(blank.nexoIdentifier()).isEmpty();
        Assertions.assertThat(blank.customModelDataComponentStrings()).isEmpty();

        BatonToolSettings shipped = read(resource, BatonToolSettings.class, Map.of());
        Assertions.assertThat(shipped.nexoIdentifier()).isEqualTo("hs_baton");
        Assertions.assertThat(shipped.customModelDataComponentStrings()).containsExactly("baton_model");
    }

    @Test
    @DisplayName("a webhook is off when its url is blank or whitespace, and an event posts only with a title or body")
    void theWebhookSwitchesAreOffWhenBlank() throws IOException {
        DiscordWebhookSettings settings = throughLoader(WEBHOOKS, DiscordWebhookSettings.class, """
                webhooks:
                  blank:
                    url:
                    events: [case-solved]
                  absent:
                    events: [case-solved]
                  spaces:
                    url: '   '
                    events: [case-solved]
                  real:
                    url: ' https://discord.com/api/webhooks/1/abc '
                    events: [case-solved]
                events:
                  quiet:
                    title:
                    body: '  '
                    color:
                  titled:
                    title: 'Solved'
                    body:
                    color: ' #c0392b '
                """);

        Assertions.assertThat(settings.webhooks().get("blank").hasUrl()).isFalse();
        Assertions.assertThat(settings.webhooks().get("blank").url()).isEmpty();
        Assertions.assertThat(settings.webhooks()).as("an entry with no url is left out").doesNotContainKey("absent");
        Assertions.assertThat(settings.webhooks().get("spaces").hasUrl()).isFalse();
        Assertions.assertThat(settings.webhooks().get("real").hasUrl()).isTrue();
        Assertions.assertThat(settings.webhooks().get("real").url()).isEqualTo("https://discord.com/api/webhooks/1/abc");

        DiscordWebhookSettings.EventSettings off = settings.events().get("quiet");
        Assertions.assertThat(off.posts()).isFalse();
        Assertions.assertThat(off.hasColor()).isFalse();
        Assertions.assertThat(off.title()).isEmpty();
        DiscordWebhookSettings.EventSettings titled = settings.events().get("titled");
        Assertions.assertThat(titled.posts()).isTrue();
        Assertions.assertThat(titled.body()).isEmpty();
        Assertions.assertThat(titled.hasColor()).isTrue();
        Assertions.assertThat(titled.color()).isEqualTo("#c0392b");
    }

    private static final String WEBHOOKS = "game-config/notification-config/discord-webhooks-config.yml";

    @Test
    @DisplayName("a webhook the operator wrote without a url or events is left out with a warning naming it, the key and the fix")
    void aWebhookMissingAKeyIsLeftOutAlone() throws IOException {
        Path dataFolder = Files.createTempDirectory("hs-config");
        List<String> warnings = new ArrayList<>();
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        try {
            Path file = dataFolder.resolve(WEBHOOKS);
            Files.createDirectories(file.getParent());
            Files.writeString(file, """
                    webhooks:
                      no-events:
                        url: 'https://discord.com/api/webhooks/1/abc'
                      no-url:
                        events: [case-solved]
                      kept:
                        url: 'https://discord.com/api/webhooks/2/def'
                        events: [case-solved]
                    """);
            BundledYaml files = ShippedConfigs.files(dataFolder);
            DiscordWebhookSettings settings = ConfigManager.readNow(files, logger, WEBHOOKS, DiscordWebhookSettings.class);

            Assertions.assertThat(settings.webhooks()).containsOnlyKeys("kept");
            Assertions.assertThat(settings.webhooks().get("kept").events()).containsExactly("case-solved");
            Assertions.assertThat(settings.events()).as("the shipped events are filled in").containsKey("case-solved");
            Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                    .contains("webhooks.no-events", "'events'", "Write 'events:'"));
            Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                    .contains("webhooks.no-url", "'url'", "Write 'url:'"));
        } finally {
            try (Stream<Path> walk = Files.walk(dataFolder)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
    }

    @Test
    @DisplayName("config.yml's display texts read as blank, never null, and PlayerNames turns that into its text; the level holds info")
    void theDisplayTextsAndLogLevelNeverReadAsNull() throws IOException {
        PluginSettings blank = throughLoader("config.yml", PluginSettings.class, """
                display:
                  unknown-player-name:
                  no-players-text: '   '
                logging:
                  level:
                """);
        Assertions.assertThat(blank.display().unknownPlayerName()).isEmpty();
        Assertions.assertThat(blank.display().noPlayersText()).isEqualTo("   ");
        try {
            PlayerNames.configure(blank.display().unknownPlayerName(), blank.display().noPlayersText());
            Assertions.assertThat(PlayerNames.unknownName()).isEqualTo("Unknown Player");
            Assertions.assertThat(PlayerNames.displayNames(List.of())).isEqualTo("none");
        } finally {
            PlayerNames.configure("", "");
        }
        Assertions.assertThat(blank.logging().level()).isEqualTo("info");

        // The built-in names the api falls back on are the ones config.yml ships.
        PluginSettings shipped = throughLoader("config.yml", PluginSettings.class, "mysql:\n  enabled: true\n");
        PlayerNames.configureActors("", "");
        Assertions.assertThat(PlayerNames.displayActor("admin:console")).isEqualTo(shipped.display().consoleName());
        Assertions.assertThat(PlayerNames.displayActor("system:expiry")).isEqualTo(shipped.display().systemName());

        PluginSettings absent = throughLoader("config.yml", PluginSettings.class, "mysql:\n  enabled: true\n");
        Assertions.assertThat(absent.display()).as("a section left out is the shipped one").isEqualTo(PluginSettings.SHIPPED_FALLBACK.display());
        Assertions.assertThat(absent.logging()).isEqualTo(PluginSettings.SHIPPED_FALLBACK.logging());
        Assertions.assertThat(absent.audit()).isEqualTo(PluginSettings.SHIPPED_FALLBACK.audit());

        PluginSettings set = throughLoader("config.yml", PluginSettings.class, """
                display:
                  unknown-player-name: 'Nobody'
                  no-players-text: 'nobody here'
                logging:
                  level: warn
                """);
        Assertions.assertThat(set.display().unknownPlayerName()).isEqualTo("Nobody");
        Assertions.assertThat(set.display().noPlayersText()).isEqualTo("nobody here");
        Assertions.assertThat(set.logging().level()).isEqualTo("warn");
    }

    @Test
    @DisplayName("the rule used before the config loads is the rule the shipped lifecycle file writes")
    void theFallbackAttributionRuleIsTheShippedFile() throws IOException {
        InvestigationLifecycleSettings shipped = read("game-config/investigation-lifecycle.yml",
                InvestigationLifecycleSettings.class, Map.of());

        Assertions.assertThat(AttributionRules.from(shipped)).isEqualTo(AttributionRule.DEFAULT);
    }

    @Test
    @DisplayName("the fallback config.yml is built from real values and equals the shipped file")
    void theFallbackIsTheShippedFile() throws IOException {
        PluginSettings shipped = read("config.yml", PluginSettings.class, Map.of());

        Assertions.assertThat(PluginSettings.SHIPPED_FALLBACK).isEqualTo(shipped);
        Assertions.assertThat(PluginSettings.SHIPPED_FALLBACK.mysql().host()).isEqualTo("localhost");
        Assertions.assertThat(PluginSettings.SHIPPED_FALLBACK.logging().level()).isEqualTo("info");
    }
}
