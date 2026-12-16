package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every {@code @Setting} key is read into a component named as the key is: {@code filed-result} into
 * {@code filedResult}. When a key is renamed, because its shipped line changed, the component is
 * renamed with it, so the code names the line the file has and nobody reads {@code bodyText} looking
 * for {@code body-text} that is no longer there.
 */
class SettingComponentNamesTest {

    /**
     * The pairs left apart, each with why. Most were already apart on master: a key on master keeps
     * its name, since an operator's file has it, and these components were named for what they hold
     * rather than for the key. One is apart because an interface fixes the accessor's name. An entry
     * that matches no pair any more fails, so the list stays true.
     */
    private static final Map<String, String> APART_ON_MASTER = Map.ofEntries(
            Map.entry("AuditEntryMenuSettings.titleSubject",
                    "ScreenSettings fixes the accessor's name; the key is title-subject-line in audit-entry-menu.yml, renamed when its line changed"),
            Map.entry("DrivenItemClueSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("TaserToolSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("BatonToolSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("HandCuffsSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("MagnifiedGlassSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("PepperSprayToolSettings.customModelDataComponentStrings", "custom-model-data-component-tags, named on master"),
            Map.entry("TaserToolSettings.potionEffectTypeIdentifiers", "potion-effect-types, named on master"),
            Map.entry("BatonToolSettings.effectTypeIdentifiers", "effect-types, named on master"),
            Map.entry("DialogStyleSettings.actionColour", "action-button-colour, named on master"),
            Map.entry("DialogStyleSettings.settingColour", "setting-button-colour, named on master"),
            Map.entry("DialogStyleSettings.irreversibleColour", "irreversible-button-colour, named on master"),
            Map.entry("DialogStyleSettings.exitColour", "exit-button-colour, named on master"),
            Map.entry("DialogStyleSettings.pagingColour", "paging-button-colour, named on master"),
            Map.entry("DialogStyleSettings.successColour", "success-status-colour, named on master"),
            Map.entry("DialogStyleSettings.errorColour", "error-status-colour, named on master"),
            Map.entry("PoliceRegionsSettings.jailMineFlag", "jail-mine, named on master"),
            Map.entry("ScannerAnalysisSettings.actionBarLength", "actionbar-bar-length, named on master"));

    private record Pair(String component, String key) {

        boolean agrees() {
            return key.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT)
                    .equals(component.substring(component.indexOf('.') + 1).toLowerCase(Locale.ROOT));
        }
    }

    private static List<Pair> pairs() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("com.minecraftcitiesnetwork.homelandsecurity")
                .enableAnnotationInfo()
                .scan()) {
            return scan.getClassesWithAnnotation("org.spongepowered.configurate.objectmapping.ConfigSerializable")
                    .loadClasses().stream()
                    .flatMap(type -> Arrays.stream(type.getDeclaredFields()).map(field -> pair(type, field)))
                    .filter(pair -> !pair.key().isEmpty())
                    .toList();
        }
    }

    private static Pair pair(Class<?> type, Field field) {
        Setting setting = field.getAnnotation(Setting.class);
        String key = setting == null ? "" : setting.value();
        return new Pair(type.getSimpleName() + '.' + field.getName(), key);
    }

    @Test
    @DisplayName("every setting's component is named as its key is")
    void everyComponentIsNamedForItsKey() {
        List<Pair> pairs = pairs();
        Assertions.assertThat(pairs).as("the scan finds the settings").hasSizeGreaterThan(1000);

        List<String> apart = pairs.stream()
                .filter(pair -> !pair.agrees())
                .map(Pair::component)
                .filter(component -> !APART_ON_MASTER.containsKey(component))
                .toList();

        Assertions.assertThat(apart)
                .as("components named otherwise than their key: rename the component with the key")
                .isEmpty();
    }

    @Test
    @DisplayName("every pair left apart is still apart")
    void theListIsNotStale() {
        Set<String> stillApart = pairs().stream()
                .filter(pair -> !pair.agrees())
                .map(Pair::component)
                .collect(Collectors.toSet());

        Assertions.assertThat(APART_ON_MASTER.keySet())
                .as("entries that are no longer apart: take them off the list")
                .filteredOn(component -> !stillApart.contains(component))
                .isEmpty();
    }
}
