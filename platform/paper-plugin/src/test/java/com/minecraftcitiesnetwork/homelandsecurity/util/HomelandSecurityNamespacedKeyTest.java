package com.minecraftcitiesnetwork.homelandsecurity.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.assertj.core.api.Assertions;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

/**
 * These keys are written onto entities and items that outlive a restart. A key that reads back
 * under another namespace finds nothing: every corpse and clue already in a world is orphaned.
 */
class HomelandSecurityNamespacedKeyTest {

    @Test
    void aKeyIsWhatTheServerMakesFromThePluginItself() {
        Assertions.assertThat(HomelandSecurityNamespacedKey.CORPSE.key())
                .isEqualTo(NamespacedKey.fromString("homelandsecurity:corpse"));
        Assertions.assertThat(HomelandSecurityNamespacedKey.CLUE_UNIQUE_IDENTIFIER.key())
                .isEqualTo(NamespacedKey.fromString("homelandsecurity:clue_unique_identifier"));
    }

    @Test
    void theNamespaceIsThePluginsNameInLowerCase() throws IOException {
        String descriptor;
        try (InputStream stream = getClass().getResourceAsStream("/paper-plugin.yml")) {
            descriptor = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher name = Pattern.compile("(?m)^name: (\\S+)$").matcher(descriptor);
        Assertions.assertThat(name.find()).isTrue();

        Assertions.assertThat(HomelandSecurityNamespacedKey.NAMESPACE)
                .isEqualTo(name.group(1).toLowerCase(Locale.ROOT));
    }

    @Test
    void aKeyBuiltFromAnyNameIsFoldedToLowerCaseAsTheServerFoldsIt() {
        Assertions.assertThat(HomelandSecurityNamespacedKey.of("corpse_Tamed_Wolf"))
                .isEqualTo(NamespacedKey.fromString("homelandsecurity:corpse_tamed_wolf"));
    }
}
