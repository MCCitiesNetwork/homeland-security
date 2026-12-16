package com.minecraftcitiesnetwork.homelandsecurity.jail;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;

/**
 * {@link JailHistoryMapper} for MariaDB and MySQL.
 */
public interface MariaJailHistoryMapper extends JailHistoryMapper {

    @Override
    @Select("""
            SELECT changeUuid, criminalUniqueIdentifier, eventType, eventAtEpochMs,
                   actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs,
                   releaseReason, metadata, remainingMs, checkpointAtEpochMs, serving
            FROM JailHistory
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "eventType", javaType = String.class),
            @Arg(column = "eventAtEpochMs", javaType = long.class),
            @Arg(column = "actorIdentifier", javaType = String.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "jailRegionIdentifier", javaType = String.class),
            @Arg(column = "sentenceLengthMs", javaType = Long.class),
            @Arg(column = "releaseReason", javaType = String.class),
            @Arg(column = "metadata", javaType = String.class),
            @Arg(column = "remainingMs", javaType = Long.class),
            @Arg(column = "checkpointAtEpochMs", javaType = Long.class),
            @Arg(column = "serving", javaType = Boolean.class)
    })
    @NotNull List<JailHistoryEntity> selectAll();

    @Override
    @Insert("""
            INSERT INTO JailHistory (changeUuid, criminalUniqueIdentifier, eventType,
                                      eventAtEpochMs, actorIdentifier, reason,
                                      jailRegionIdentifier, sentenceLengthMs, releaseReason,
                                      metadata, remainingMs, checkpointAtEpochMs, serving)
            VALUES (#{entity.changeUuid}, #{entity.criminalUniqueIdentifier}, #{entity.eventType}, #{entity.eventAtEpochMs},
                    #{entity.actorIdentifier}, #{entity.reason}, #{entity.jailRegionIdentifier}, #{entity.sentenceLengthMs},
                    #{entity.releaseReason}, #{entity.metadata}, #{entity.remainingMs}, #{entity.checkpointAtEpochMs}, #{entity.serving})
            ON DUPLICATE KEY UPDATE
                criminalUniqueIdentifier = VALUES(criminalUniqueIdentifier),
                eventType = VALUES(eventType),
                eventAtEpochMs = VALUES(eventAtEpochMs),
                actorIdentifier = VALUES(actorIdentifier),
                reason = VALUES(reason),
                jailRegionIdentifier = VALUES(jailRegionIdentifier),
                sentenceLengthMs = VALUES(sentenceLengthMs),
                releaseReason = VALUES(releaseReason),
                metadata = VALUES(metadata),
                remainingMs = VALUES(remainingMs),
                checkpointAtEpochMs = VALUES(checkpointAtEpochMs),
                serving = VALUES(serving)
            """)
    void upsert(@Param("entity") @NotNull JailHistoryEntity entity);

    @Override
    @Update("""
            UPDATE JailHistory
            SET remainingMs = #{remainingMs},
                checkpointAtEpochMs = #{checkpointAtEpochMs},
                serving = #{serving}
            WHERE changeUuid = #{changeUuid}
            """)
    int updateServing(@Param("changeUuid") @NotNull UUID changeUuid,
                      @Param("remainingMs") long remainingMs,
                      @Param("checkpointAtEpochMs") long checkpointAtEpochMs,
                      @Param("serving") boolean serving);

    @Override
    @Delete("""
            DELETE
            FROM JailHistory
            WHERE changeUuid = #{changeUuid}
            """)
    int delete(@Param("changeUuid") @NotNull UUID changeUuid);
}
