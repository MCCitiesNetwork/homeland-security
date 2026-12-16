import { itemText } from './attacks.js';
import { db, dbValue, until } from './world.js';

/**
 * What a case stores beside its hits, as every spec reads it: one reader each, so a column means
 * one thing whichever spec asks.
 */

/** One clue laid at a scene. */
export interface StoredClue {
    /** Which driven clue it is, such as `arrow`. */
    keyName: string;
    /** The clue's name as a detective reads it, such as `Chipped tooth`. */
    name: string;
    /** Whose it is. */
    owner: string;
    /** The item, as text once unpacked: '' for none. */
    item: string;
}

/** The item clues laid at the scene of the case about a victim, by name and then by owner. */
export function cluesOf(victimName: string): StoredClue[] {
    return db(`SELECT c.keyName, c.name, c.ownerUuid, HEX(c.itemBytes) FROM ItemClue c JOIN Investigation i ON i.investigationUniqueIdentifier = c.investigationUuid
               WHERE i.titlePlainText LIKE '${victimName} %' ORDER BY c.name, c.ownerUuid`)
        .map(row => ({ keyName: row[0], name: row[1], owner: row[2], item: itemText(row[3]) }));
}

/** Whether the case about a victim found their killer acting in self-defence, once it is stored. */
export async function selfDefenceOf(victimName: string): Promise<boolean> {
    const value = await until(`the self-defence flag of ${victimName}'s case`, () => dbValue(
        `SELECT m.isSelfDefence FROM MurderInvestigation m JOIN Investigation i ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${victimName} %'`) || undefined);
    return value === '1';
}
