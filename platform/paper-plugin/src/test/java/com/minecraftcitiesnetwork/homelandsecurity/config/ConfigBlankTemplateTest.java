package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.text.DisplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.command.HelpSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedWorldsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedWorldsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.PayoutNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.VictimNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettingsMenuSettings;
import net.kyori.adventure.text.Component;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;

/**
 * A string a record holds is never null: blank and whitespace read as empty or blank, absent reads
 * as the shipped value, and a set value comes through. Each case is one key of one shipped file,
 * read through the plugin's loader.
 */
class ConfigBlankTemplateTest {

    private static final String GAME = "game-config/";
    private static final String NOTES = GAME + "notification-config/";
    private static final String TOOLS = GAME + "tool-configs/";

    @TempDir
    Path dataFolder;

    /** Blank reads as empty, absent as the shipped value, whitespace as blank, and a set value is kept. */
    private static <T> void stringKey(String resource, Class<T> type, String key, Function<T, String> component) throws IOException {
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.read(resource, type, key, ""))).as(key + " blank").isEmpty();
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.readWithout(resource, type, key))).as(key + " absent")
                .isEqualTo(component.apply(ConfigBlankSwitchTest.read(resource, type, Map.of())));
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.read(resource, type, key, " '   '"))).as(key + " spaces").isBlank();
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.read(resource, type, key, " 'Set value'")))
                .as(key + " set").isEqualTo("Set value");
    }

    /** The lore and model data of an item settings record read as empty lists when blank, and as shipped when absent. */
    private static <T> void listKey(String resource, Class<T> type, String key, Function<T, List<String>> component) throws IOException {
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.read(resource, type, key, ""))).as(key + " blank").isEmpty();
        Assertions.assertThat(component.apply(ConfigBlankSwitchTest.readWithout(resource, type, key))).as(key + " absent")
                .isEqualTo(component.apply(ConfigBlankSwitchTest.read(resource, type, Map.of())));
    }

    @Test
    @DisplayName("the yes, no and date texts never read as null")
    void theDisplayTextsAreNeverNull() throws IOException {
        String resource = GAME + "display-config.yml";
        stringKey(resource, DisplaySettings.class, "yes-text", DisplaySettings::yesText);
        stringKey(resource, DisplaySettings.class, "no-text", DisplaySettings::noText);
        stringKey(resource, DisplaySettings.class, "date-format", DisplaySettings::dateFormat);
    }

    @Test
    @DisplayName("each help template reads as blank when switched off, and the line is empty then")
    void theHelpTemplatesAreNeverNull() throws IOException {
        String resource = GAME + "help-config.yml";
        stringKey(resource, HelpSettings.class, "header-minimessage", HelpSettings::headerMiniMessage);
        stringKey(resource, HelpSettings.class, "line-minimessage", HelpSettings::lineMiniMessage);
        stringKey(resource, HelpSettings.class, "footer-minimessage", HelpSettings::footerMiniMessage);
        stringKey(resource, HelpSettings.class, "no-commands-minimessage", HelpSettings::noCommandsMiniMessage);
        Assertions.assertThat(ConfigBlankSwitchTest.read(resource, HelpSettings.class, "header-minimessage", "").getHeader(Map.of()))
                .isEmpty();
    }

    @Test
    @DisplayName("a jail, officer, payout or victim notification template is never null")
    void theNotificationTemplatesAreNeverNull() throws IOException {
        stringKey(NOTES + "jail-notifications-config.yml", JailNotificationSettings.class, "released-minimessage",
                JailNotificationSettings::releasedMiniMessage);
        stringKey(NOTES + "jail-notifications-config.yml", JailNotificationSettings.class, "belongings-held-minimessage",
                JailNotificationSettings::belongingsHeldMiniMessage);
        stringKey(NOTES + "officer-notifications-config.yml", OfficerNotificationSettings.class, "player-wanted-minimessage",
                OfficerNotificationSettings::playerWantedMiniMessage);
        stringKey(NOTES + "payout-notifications-config.yml", PayoutNotificationSettings.class, "arrest-paid-minimessage",
                PayoutNotificationSettings::arrestPaidMiniMessage);
        stringKey(NOTES + "payout-notifications-config.yml", PayoutNotificationSettings.class, "not-paid-refused-minimessage",
                PayoutNotificationSettings::notPaidRefusedMiniMessage);
        stringKey(NOTES + "victim-notifications-config.yml", VictimNotificationSettings.class, "case-solved-minimessage",
                VictimNotificationSettings::caseSolvedMiniMessage);
    }

    @Test
    @DisplayName("a blank jail, officer, payout or victim template sends no message, and the shipped one sends one")
    void aBlankNotificationTemplateSendsNothing() throws IOException {
        String jail = NOTES + "jail-notifications-config.yml";
        Assertions.assertThat(ConfigBlankSwitchTest.read(jail, JailNotificationSettings.class, "released-minimessage", "")
                .getReleasedNotification(Map.of())).isEmpty();
        Assertions.assertThat(ConfigBlankSwitchTest.read(jail, JailNotificationSettings.class, Map.of())
                .getReleasedNotification(Map.of())).isPresent();

        String officer = NOTES + "officer-notifications-config.yml";
        Assertions.assertThat(ConfigBlankSwitchTest.read(officer, OfficerNotificationSettings.class, "player-wanted-minimessage", " '  '")
                .getPlayerWantedNotification(Map.of())).isEmpty();
        Assertions.assertThat(ConfigBlankSwitchTest.read(officer, OfficerNotificationSettings.class, Map.of())
                .getPlayerWantedNotification(Map.of())).isPresent();

        String payout = NOTES + "payout-notifications-config.yml";
        PayoutNotificationSettings noArrestLine = ConfigBlankSwitchTest.read(payout, PayoutNotificationSettings.class, "arrest-paid-minimessage", "");
        Assertions.assertThat(noArrestLine.getPaidNotification(true, Map.of())).isEmpty();
        Assertions.assertThat(noArrestLine.getPaidNotification(false, Map.of())).isPresent();
        Assertions.assertThat(noArrestLine.getNotPaidNotification(PayoutService.PayoutResult.SUCCESS, Map.of())).as("nothing went wrong").isEmpty();
        Assertions.assertThat(noArrestLine.getNotPaidNotification(PayoutService.PayoutResult.REFUSED, Map.of())).isPresent();

        String victim = NOTES + "victim-notifications-config.yml";
        VictimNotificationSettings noSolvedLine = ConfigBlankSwitchTest.read(victim, VictimNotificationSettings.class, "case-solved-minimessage", "");
        Assertions.assertThat(noSolvedLine.getCaseSolvedNotification(Map.of())).isEmpty();
        Assertions.assertThat(noSolvedLine.getCaseSolvedNoPerpetratorNotification(Map.of())).isPresent();
    }

    @Test
    @DisplayName("a blank action bar template shows no bar, and the broken compass falls back to the plain one")
    void aBlankActionBarShowsNothing() throws IOException {
        String tracking = GAME + "player-tracking-config.yml";
        PlayerTrackingSettings noBar = ConfigBlankSwitchTest.read(tracking, PlayerTrackingSettings.class, Map.of(
                "actionbar-minimessage", "", "actionbar-broken-line", ""));
        Assertions.assertThat(noBar.getActionBar(Map.of())).isEmpty();
        Assertions.assertThat(noBar.getBrokenActionBar(Map.of())).isEmpty();
        PlayerTrackingSettings noBrokenBar = ConfigBlankSwitchTest.read(tracking, PlayerTrackingSettings.class, "actionbar-broken-line", "");
        Assertions.assertThat(noBrokenBar.getBrokenActionBar(Map.of())).isEqualTo(noBrokenBar.getActionBar(Map.of())).isPresent();

        Assertions.assertThat(ConfigBlankSwitchTest.read(GAME + "processing-guide-config.yml", ProcessingGuideSettings.class,
                "actionbar-minimessage", "").getActionBar(Map.of())).isEmpty();
        Assertions.assertThat(ConfigBlankSwitchTest.read(GAME + "jailing-config.yml", JailingSettings.class,
                "fugitive-grace-actionbar-minimessage", "").getFugitiveGraceActionBar(Map.of())).isEmpty();
        Assertions.assertThat(ConfigBlankSwitchTest.read(GAME + "jailing-config.yml", JailingSettings.class, Map.of())
                .getFugitiveGraceActionBar(Map.of())).isPresent();

        String steps = GAME + "investigation-steps-config.yml";
        InvestigationStepsConfig noStepBars = new InvestigationStepsConfig(ConfigBlankSwitchTest.read(steps, InvestigationStepsSettings.class,
                Map.of("visit-scene-actionbar-minimessage", "", "all-steps-complete-actionbar-minimessage", "")));
        Assertions.assertThat(noStepBars.getStepActionBar("visit-scene", Map.of())).isEmpty();
        Assertions.assertThat(noStepBars.getStepActionBar("search-scene", Map.of())).isPresent();
        Assertions.assertThat(noStepBars.getStepActionBar("not-a-step", Map.of())).as("a step with no texts").isEmpty();
        Assertions.assertThat(noStepBars.getAllStepsCompleteActionBar(Map.of())).isEmpty();
    }

    @Test
    @DisplayName("with every help template blank, each surface is left to the renderer's plain default")
    void theBlankHelpConfigLeavesEverySurfaceToTheDefault() {
        Assertions.assertThat(HelpSettings.BLANK.getHeader(Map.of())).isEmpty();
        Assertions.assertThat(HelpSettings.BLANK.getFooter(Map.of())).isEmpty();
        Assertions.assertThat(HelpSettings.BLANK.getNoCommands(Map.of())).isEmpty();
        Assertions.assertThat(HelpSettings.BLANK.getLine(Map.of(), Component.text("name"), Component.text("description"))).isEmpty();
    }

    @Test
    @DisplayName("a blank ejection world names no world to send anybody to")
    void aBlankEjectionWorldIsNowhere() throws IOException {
        String resource = GAME + "wanted-worlds-config.yml";
        WantedWorldsConfig blank = new WantedWorldsConfig(ConfigBlankSwitchTest.read(resource, WantedWorldsSettings.class, "ejection-world", ""));
        Assertions.assertThat(blank.ejectionWorldName()).isEmpty();
        Server server = Mockito.mock(Server.class);
        Assertions.assertThat(blank.ejectionWorld(server)).isEmpty();
        Mockito.verifyNoInteractions(server);

        WantedWorldsConfig shipped = new WantedWorldsConfig(ConfigBlankSwitchTest.read(resource, WantedWorldsSettings.class, Map.of()));
        Assertions.assertThat(shipped.ejectionWorldName()).contains("Reveille");
        Assertions.assertThat(shipped.ejectionWorld(server)).as("no world by that name is loaded").isEmpty();
    }

    @Test
    @DisplayName("the screen texts that switch a reply or a reason off are never null")
    void theScreenTextsAreNeverNull() throws IOException {
        String bail = GAME + "menu-config/jail/bail-menu.yml";
        stringKey(bail, BailMenuSettings.class, "not-jailed-minimessage", BailMenuSettings::notJailedMiniMessage);
        stringKey(bail, BailMenuSettings.class, "bails-disabled-minimessage", BailMenuSettings::bailsDisabledMiniMessage);
        String surrender = GAME + "menu-config/jail/surrender-confirm-menu.yml";
        stringKey(surrender, SurrenderConfirmMenuSettings.class, "left-room-text", SurrenderConfirmMenuSettings::leftRoomText);
        stringKey(surrender, SurrenderConfirmMenuSettings.class, "not-available-text", SurrenderConfirmMenuSettings::notAvailableText);
        String wanted = GAME + "menu-config/record/wanted-list-menu.yml";
        stringKey(wanted, WantedListMenuSettings.class, "charges-header-minimessage", WantedListMenuSettings::chargesHeaderMiniMessage);
        stringKey(wanted, WantedListMenuSettings.class, "charges-more-minimessage", WantedListMenuSettings::chargesMoreMiniMessage);
        String replay = GAME + "menu-config/replay/replay-settings-menu.yml";
        stringKey(replay, ReplaySettingsMenuSettings.class, "state-playing-label", ReplaySettingsMenuSettings::statePlayingLabel);
        stringKey(replay, ReplaySettingsMenuSettings.class, "direction-reverse-label",
                ReplaySettingsMenuSettings::directionReverseLabel);
    }

    @Test
    @DisplayName("a tool's and a driven clue's Nexo item, lore and model data are never null")
    void theItemSettingsAreNeverNull() throws IOException {
        stringKey(TOOLS + "taser-config.yml", TaserToolSettings.class, "nexo-identifier", TaserToolSettings::nexoIdentifier);
        stringKey(TOOLS + "pepperspray-config.yml", PepperSprayToolSettings.class, "nexo-identifier",
                PepperSprayToolSettings::nexoIdentifier);
        stringKey(TOOLS + "magnified-glass-config.yml", MagnifiedGlassSettings.class, "nexo-identifier",
                MagnifiedGlassSettings::nexoIdentifier);
        stringKey(TOOLS + "handcuffs-config.yml", HandCuffsSettings.class, "nexo-identifier", HandCuffsSettings::nexoIdentifier);
        stringKey(GAME + "driven-clues/casing.yml", DrivenItemClueSettings.class, "nexo-identifier", DrivenItemClueSettings::nexoIdentifier);

        listKey(TOOLS + "taser-config.yml", TaserToolSettings.class, "item-lore-mini-message", TaserToolSettings::itemLoreMiniMessage);
        listKey(TOOLS + "pepperspray-config.yml", PepperSprayToolSettings.class, "custom-model-data-component-tags",
                PepperSprayToolSettings::customModelDataComponentStrings);
        listKey(TOOLS + "magnified-glass-config.yml", MagnifiedGlassSettings.class, "item-lore-mini-message",
                MagnifiedGlassSettings::itemLoreMiniMessage);
        listKey(TOOLS + "handcuffs-config.yml", HandCuffsSettings.class, "custom-model-data-component-tags",
                HandCuffsSettings::customModelDataComponentStrings);
        listKey(GAME + "driven-clues/casing.yml", DrivenItemClueSettings.class, "item-lore-mini-message",
                DrivenItemClueSettings::itemLoreMiniMessage);
        listKey(GAME + "driven-clues/casing.yml", DrivenItemClueSettings.class, "trigger-materials",
                DrivenItemClueSettings::triggerMaterials);
    }

    @Test
    @DisplayName("a blank wanted-award reason reads as the bare case reference, and so does the shipped one an absent key takes")
    void aBlankAwardReasonIsTheCase() throws IOException {
        String resource = GAME + "investigation-lifecycle.yml";

        Assertions.assertThat(ConfigBlankSwitchTest.read(resource, InvestigationLifecycleSettings.class, "wanted-award-reason", "")
                .getWantedAwardReason("F524")).isEqualTo("F524");
        Assertions.assertThat(ConfigBlankSwitchTest.readWithout(resource, InvestigationLifecycleSettings.class, "wanted-award-reason")
                .getWantedAwardReason("F524")).isEqualTo("F524");
    }

    @Test
    @DisplayName("through the plugin's loader, a key the operator's file lacks is filled from the shipped file, and a blank one stays off")
    void theLoaderFillsAMissingKeyAndKeepsABlankOne() throws IOException {
        String file = NOTES + "detective-notifications-config.yml";
        Path folder = dataFolder.resolve(NOTES);
        Files.createDirectories(folder);
        BundledYaml yaml = ShippedConfigs.files(dataFolder);

        Files.writeString(dataFolder.resolve(file), "step-changed-sound-volume: 0.7\n");
        DetectiveNotificationSettings lacking = yaml.load(file, DetectiveNotificationSettings.class).node().get(DetectiveNotificationSettings.class);
        Assertions.assertThat(lacking.playsStepChangedSound()).as("filled from the shipped file").isTrue();
        Assertions.assertThat(lacking.stepChangedSound()).isEqualTo("minecraft:block.note_block.pling");
        Assertions.assertThat(lacking.stepChangedSoundVolume()).as("the operator's value wins").isEqualTo(0.7F);

        Files.writeString(dataFolder.resolve(file), "step-changed-sound:\nopen-case-link-minimessage: ''\n");
        DetectiveNotificationSettings blank = yaml.load(file, DetectiveNotificationSettings.class).node().get(DetectiveNotificationSettings.class);
        Assertions.assertThat(blank.playsStepChangedSound()).isFalse();
        Assertions.assertThat(blank.hasOpenCaseLink()).isFalse();
    }
}
