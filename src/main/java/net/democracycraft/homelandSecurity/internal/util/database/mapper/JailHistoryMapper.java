package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code jail_history}.
 */
public interface JailHistoryMapper {

    @Select("""
            SELECT change_uuid, criminal_unique_identifier, event_type, event_at_epoch_ms,
                   actor_identifier, reason, jail_region_identifier, sentence_length_ms,
                   release_reason, metadata, remaining_ms, checkpoint_at_epoch_ms, serving
            FROM jail_history
            """)
    @NotNull List<JailHistoryRow> selectAll();

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    @Insert("""
            INSERT INTO jail_history (change_uuid, criminal_unique_identifier, event_type,
                                      event_at_epoch_ms, actor_identifier, reason,
                                      jail_region_identifier, sentence_length_ms, release_reason,
                                      metadata, remaining_ms, checkpoint_at_epoch_ms, serving)
            VALUES (#{changeUuid}, #{criminalUniqueIdentifier}, #{eventType}, #{eventAtEpochMs},
                    #{actorIdentifier}, #{reason}, #{jailRegionIdentifier}, #{sentenceLengthMs},
                    #{releaseReason}, #{metadata}, #{remainingMs}, #{checkpointAtEpochMs}, #{serving})
            ON DUPLICATE KEY UPDATE
                criminal_unique_identifier = VALUES(criminal_unique_identifier),
                event_type = VALUES(event_type),
                event_at_epoch_ms = VALUES(event_at_epoch_ms),
                actor_identifier = VALUES(actor_identifier),
                reason = VALUES(reason),
                jail_region_identifier = VALUES(jail_region_identifier),
                sentence_length_ms = VALUES(sentence_length_ms),
                release_reason = VALUES(release_reason),
                metadata = VALUES(metadata),
                remaining_ms = VALUES(remaining_ms),
                checkpoint_at_epoch_ms = VALUES(checkpoint_at_epoch_ms),
                serving = VALUES(serving)
            """)
    void upsert(@NotNull JailHistoryRow row);

    /** Writes only the three columns that change while a sentence is served. */
    @Update("""
            UPDATE jail_history
            SET remaining_ms = #{remainingMs},
                checkpoint_at_epoch_ms = #{checkpointAtEpochMs},
                serving = #{serving}
            WHERE change_uuid = #{changeUuid}
            """)
    int updateServing(@Param("changeUuid") @NotNull UUID changeUuid,
                      @Param("remainingMs") long remainingMs,
                      @Param("checkpointAtEpochMs") long checkpointAtEpochMs,
                      @Param("serving") boolean serving);

    @Delete("DELETE FROM jail_history WHERE change_uuid = #{changeUuid}")
    int delete(@Param("changeUuid") @NotNull UUID changeUuid);
}
