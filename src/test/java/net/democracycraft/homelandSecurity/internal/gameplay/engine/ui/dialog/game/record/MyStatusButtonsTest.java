package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService.Availability;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * When My Status offers Turn Yourself In: only where the surrender screen itself would open.
 */
class MyStatusButtonsTest {

    @Test
    @DisplayName("offered to a permitted player in a processing room with a jail, when surrender is allowed")
    void offeredWhereSurrenderApplies() {
        assertThat(MyStatusMenu.offersSurrender(true, true, true, Availability.ALLOWED)).isTrue();
    }

    @Test
    @DisplayName("not offered without the surrender permission")
    void notOfferedWithoutPermission() {
        assertThat(MyStatusMenu.offersSurrender(false, true, true, Availability.ALLOWED)).isFalse();
    }

    @Test
    @DisplayName("not offered outside a processing room")
    void notOfferedOutsideAProcessingRoom() {
        assertThat(MyStatusMenu.offersSurrender(true, false, true, Availability.ALLOWED)).isFalse();
    }

    @Test
    @DisplayName("not offered in a processing room with no jail bound to it")
    void notOfferedWithoutAJail() {
        assertThat(MyStatusMenu.offersSurrender(true, true, false, Availability.ALLOWED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = Availability.class, names = "ALLOWED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("not offered when the surrender rules refuse it")
    void notOfferedWhenRefused(Availability refused) {
        assertThat(MyStatusMenu.offersSurrender(true, true, true, refused)).isFalse();
    }

    @Test
    @DisplayName("not offered when the surrender rules could not be asked")
    void notOfferedWhenUnknown() {
        assertThat(MyStatusMenu.offersSurrender(true, true, true, null)).isFalse();
    }
}
