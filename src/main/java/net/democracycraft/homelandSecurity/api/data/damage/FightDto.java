package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.*;

public interface FightDto extends Dto {

    SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    @NotNull TimestampDto getFightStart();

    @NotNull TimestampDto getFightEnd();

    @NotNull Collection<AttackDto> getAttacks();

    /**
     * @return manager for efficient typed damage queries (class/superclass/interface).
     */
    @NotNull DamageManager getDamageManager();

    @NotNull Collection<UUID> getInvolvedPlayers();

    @NotNull UUID getFightUniqueIdentifier();

    default @NotNull Map<String, String> getPlaceHolders(){
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", this.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%fight_start%", DATE_FORMAT.format(new Date(this.getFightStart().toEpochMilliUtc())));
        placeholders.put("%fight_end%", DATE_FORMAT.format(new Date(this.getFightEnd().toEpochMilliUtc())));
        placeholders.put("%attack_count%", String.valueOf(this.getAttacks().size()));
        placeholders.put("%involved_players%", String.valueOf(this.getInvolvedPlayers().size()));
        return placeholders;
    }

    default @NotNull Map<String, String> getPlaceholders(int page, int totalPages){
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", this.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(this.getAttacks().size()));
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(totalPages));
        return placeholders;
    }
}
