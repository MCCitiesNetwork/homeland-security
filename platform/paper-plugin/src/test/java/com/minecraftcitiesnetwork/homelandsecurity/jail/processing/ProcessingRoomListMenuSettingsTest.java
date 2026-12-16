package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * How a processing room's distance reads in its row.
 */
class ProcessingRoomListMenuSettingsTest {

    private static ProcessingRoomListMenuSettings settings() {
        return new ProcessingRoomListMenuSettings(
                "ESCORT %player_name%", "PROCESSING", "Processing rooms",
                "%room_name% | %distance%", "%blocks% blocks", "distance unknown", "No rooms");
    }

    @Test
    @DisplayName("a distance reads once as whole blocks")
    void readsAsWholeBlocks() {
        Assertions.assertThat(settings().distance(12.4)).isEqualTo("12 blocks");
        Assertions.assertThat(settings().distance(12.6)).isEqualTo("13 blocks");
    }

    @Test
    @DisplayName("a room that cannot be reached reads as unknown")
    void anUnreachableRoomReadsAsUnknown() {
        Assertions.assertThat(settings().distance(Double.POSITIVE_INFINITY)).isEqualTo("distance unknown");
        Assertions.assertThat(settings().distance(Double.NaN)).isEqualTo("distance unknown");
    }
}
