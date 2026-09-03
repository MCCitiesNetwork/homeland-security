package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * Belongings taken off a prisoner, held until they are freed.
 * <p>
 * Keyed by the prisoner: <strong>one row each, and the database enforces it.</strong> Two rows for
 * one player means two sets of belongings claiming the same inventory slots, and reconciling them
 * is how a prisoner loses half of what they own - which is exactly what happened when this was
 * keyed by the jailing instead. A fugitive is recaptured into the sentence they ran from rather
 * than a new one, and what they were carrying at large never comes in with them, so there is never
 * a second set to hold.
 * <p>
 * {@code jail_change_uuid} still records which jailing took them. It is what a deferred search
 * checks itself against on the owner's next login.
 * <p>
 * The row is deleted once everything in it is back in the owner's hands; {@code status} says where
 * in that life it is.
 */
@Table("jail_inventory")
public interface JailInventoryDao {

	/** The jailing that took these belongings: the {@code change_uuid} of its {@code JAIL} row. */
	@Column(name = "jail_change_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
	UUID getJailChangeUuid();

	/** The prisoner they belong to, and the key: one prisoner, one set of belongings. */
	@Column(name = "player_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
	@PrimaryKey
	UUID getPlayerUniqueIdentifier();

	/**
	 * Where these belongings are in their life: {@code AWAITING_CONFISCATION} (sentenced while
	 * offline, nothing taken yet), {@code HELD} (taken, sentence running) or
	 * {@code AWAITING_RETURN} (freed, still to be handed back).
	 */
	@Column(name = "status", nullable = false, type = SqlType.VARCHAR, length = 24)
	String getStatus();

	/** The 36 main inventory slots, as {@code ItemStack.serializeItemsAsBytes}. */
	@Column(name = "storage_bytes", nullable = true, type = SqlType.MEDIUMBLOB)
	byte[] getStorageBytes();

	/** The four armor slots, in the same encoding. */
	@Column(name = "armor_bytes", nullable = true, type = SqlType.MEDIUMBLOB)
	byte[] getArmorBytes();

	/** The off hand slot, in the same encoding. */
	@Column(name = "off_hand_bytes", nullable = true, type = SqlType.MEDIUMBLOB)
	byte[] getOffHandBytes();

	@Column(name = "confiscated_at_epoch_ms", nullable = true, type = SqlType.BIGINT)
	Long getConfiscatedAtEpochMs();

	@Column(name = "released_at_epoch_ms", nullable = true, type = SqlType.BIGINT)
	Long getReleasedAtEpochMs();
}
