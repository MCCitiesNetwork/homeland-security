import { gunzipSync } from 'node:zlib';
import { db } from './world.js';

/**
 * The Attack table as the live tests read it: one row type and one select, so a renamed column
 * breaks one place, and every spec reads a case's hits in the order they were dealt.
 */

/** One stored hit, with every column a test reads. */
export interface StoredAttack {
    /** The case it is stored under. */
    caseId: string;
    damageType: string; damage: number; wasHit: boolean; wasLethal: boolean; lawful: boolean | null;
    /** Why it was no crime: CRIME, DUEL, CONSENT, PLACE or UNKNOWN (a row from before V13), or null when the row holds none. */
    lawfulness: string | null;
    /** Who was there: the player, or the entity type of an entity's hit, or the hazard of a hazard's. */
    attacker: string | null; damager: string | null;
    /** Who answers for it, and whose side the victim is on. Null when nobody does. */
    answering: string | null; answeringVictim: string | null;
    victim: string;
    /** The item it was dealt with and the item it threw, as text once unpacked: '' for none. */
    weaponText: string; projectileText: string;
    /** The id of the item it was dealt with, such as `minecraft:iron_sword`, or null for none. */
    weapon: string | null;
    hasWeapon: boolean; hasProjectile: boolean;
    /** How far a shot was fired from, or null when the row holds none. */
    distance: number | null;
    /** When it was dealt, in epoch milliseconds. */
    at: number;
    /** Which life of whoever answers for it its harm was begun in, or null for not recorded. */
    attackerLife: number | null;
    /** Which life of whoever's side it is on it lands on, or null for not recorded. */
    victimSideLife: number | null;
}

const COLUMNS = `a.investigationUuid, a.damageType, a.damagerEntityType, a.damage, a.wasHit, a.wasLethal, a.lawfulness,
                 a.attackerUuid, a.answeringAttackerUuid, a.answeringVictimUuid, a.victimUuid,
                 HEX(COALESCE(a.weaponBytes, '')), HEX(COALESCE(a.projectileBytes, '')), a.distance, a.timestampEpochMs, a.attackerLife,
                 a.victimSideLife`;

/**
 * The stored hits of the cases a condition on the Attack row `a` and its Investigation `i` keeps,
 * case by case in the order the cases were opened, and in each case in the order its hits were
 * dealt. A case id is random, so ordering by it put a victim's two cases in no order at all.
 */
export function storedAttacks(where: string): StoredAttack[] {
    const nullable = (value: string) => (value === 'NULL' ? null : value);
    return db(`SELECT ${COLUMNS}
               FROM Attack a JOIN Investigation i ON i.investigationUniqueIdentifier = a.investigationUuid
               WHERE ${where}
               ORDER BY i.createdAtEpochMs, a.investigationUuid, a.dealtOrder`).map(row => {
        const weaponText = itemText(row[11]);
        return {
            caseId: row[0], damageType: row[1], damager: nullable(row[2]), damage: Number(row[3]),
            wasHit: row[4] === '1', wasLethal: row[5] === '1', lawful: row[6] === 'NULL' ? null : row[6] !== 'CRIME', lawfulness: nullable(row[6]),
            attacker: nullable(row[7]), answering: nullable(row[8]), answeringVictim: nullable(row[9]), victim: row[10],
            weaponText, projectileText: itemText(row[12]),
            weapon: /minecraft:[a-z_]+/.exec(weaponText)?.[0] ?? null,
            hasWeapon: row[11] !== '', hasProjectile: row[12] !== '',
            distance: row[13] === 'NULL' ? null : Number(row[13]),
            at: Number(row[14]),
            attackerLife: row[15] === 'NULL' ? null : Number(row[15]),
            victimSideLife: row[16] === 'NULL' ? null : Number(row[16]),
        };
    });
}

/**
 * Every hit stored for the cases about a victim, in the order dealt. Hits are written when a case
 * opens, so this is empty until the victim has died and a case was made. A case keeps the hits of
 * the fight it closed, whoever they landed on.
 */
export function attacksOf(victimName: string): StoredAttack[] {
    return storedAttacks(`i.titlePlainText LIKE '${victimName} %'`);
}

/** Every hit stored for one case, in the order dealt. */
export function attacksOfCase(caseId: string): StoredAttack[] {
    return storedAttacks(`a.investigationUuid = '${caseId}'`);
}

/**
 * Stored item bytes as text. The server writes an item as gzipped NBT, whose names read as plain
 * text once unpacked; bytes that are not gzipped are read as they are. Bytes that start as gzip
 * does and do not unpack are broken, and say so rather than read as no match.
 */
export function itemText(hex: string): string {
    if (hex === '' || hex === 'NULL') return '';
    const bytes = Buffer.from(hex, 'hex');
    const gzipped = bytes.length >= 2 && bytes[0] === 0x1f && bytes[1] === 0x8b;
    if (!gzipped) return bytes.toString('latin1');
    try {
        return gunzipSync(bytes).toString('latin1');
    } catch (failure) {
        throw new Error(`stored item bytes start as gzip does and do not unpack: ${hex.slice(0, 32)}...`, { cause: failure });
    }
}

/** A row as one line, for a failure message. */
export const described = (rows: StoredAttack[]) =>
    rows.map(r => `${r.damageType} ${r.damager ?? ''} ${r.damage} hit=${r.wasHit} lethal=${r.wasLethal} lawful=${r.lawfulness}`
        + ` by=${r.answering?.slice(0, 8)} on=${r.victim.slice(0, 8)} with=${r.weapon}`).join('\n');
