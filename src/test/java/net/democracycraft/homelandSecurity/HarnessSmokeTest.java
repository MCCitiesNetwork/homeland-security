package net.democracycraft.homelandSecurity;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

/**
 * Proves the test source set links against the compileOnly dependencies. Paper's API is
 * compileOnly for the main source set, so without configurations.testImplementation extending
 * compileOnly nothing here compiles.
 */
class HarnessSmokeTest {

    @Test
    void paperApiIsOnTheTestClasspath() {
        assertThat(Location.class.getName()).isEqualTo("org.bukkit.Location");
    }
}
