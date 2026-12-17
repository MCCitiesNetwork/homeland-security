import type { Bot } from 'mineflayer';
import type { Entity } from 'prismarine-entity';
import type { PlayerWrapper } from '@plugwright/runner';
import { protocolAt } from './dialogs.js';
import { chatLine, db, dbValue, gather, hit, until, wait, watch } from './world.js';

type Player = PlayerWrapper;
type Console = { execute(command: string): Promise<string> };

/** A case as the tests need it: its reference as players read it, and its id in the database. */
export interface Case { reference: string; id: string; victim: string; killer: string; /** Where the victim fell, as "x y z". */ spot: string }

/** The case about a victim's death, once it is stored. */
export async function caseAbout(victim: string): Promise<{ id: string; status: string }> {
    const row = await until(`a stored case about ${victim}`,
        () => db(`SELECT investigationUniqueIdentifier, status FROM Investigation WHERE titlePlainText LIKE '${victim} %' ORDER BY createdAtEpochMs DESC LIMIT 1`)[0]);
    return { id: row[0], status: row[1] };
}

/** A case's status in the database. */
export const statusOf = (id: string) => dbValue(`SELECT status FROM Investigation WHERE investigationUniqueIdentifier = '${id}'`);

/** Waits until the stored status is this one. */
export async function statusUntil(id: string, status: string): Promise<unknown> {
    try {
        return await until(`case status ${status}`, () => statusOf(id) === status, undefined, 8000);
    } catch (error) {
        throw new Error(`${error instanceof Error ? error.message : String(error)} It was ${statusOf(id)}.`);
    }
}

/** A case reference as players read it: the first eight characters of the id, upper case, in two fours. */
export const referenceOf = (id: string) => `${id.slice(0, 4)}-${id.slice(4, 8)}`.toUpperCase();

/**
 * One player kills another and the victim reports it, which is how a murder reaches the case board.
 * Returns the case.
 */
export async function reportedMurder(server: Console, killer: Player, victim: Player, blows: number[] = [4, 100]): Promise<Case> {
    const seen = watch(victim.bot);
    const spot = await gather(server, [killer.username, victim.username]);
    for (const blow of blows) await hit(server, killer.username, victim.username, blow);
    await chatLine(seen, /You were killed/);
    await wait(700);
    victim.chat('/911');
    // The reference in that line is the report's, not the case's; the case's is read from its id.
    await chatLine(seen, /You reported .+'s corpse\. Detectives have been notified/);
    seen.stop();
    const { id } = await caseAbout(victim.username);
    const reference = referenceOf(id);
    return { reference, id, victim: victim.username, killer: killer.username, spot };
}

/** Claims a reported murder from the case board and returns its case file. */
export async function claim(detective: Player, victim: string) {
    const { follow, open } = await import('./files.js');
    // By its reference, which asks what its row on the Unclaimed list asks: other tests leave
    // cases of their own there, and the list has more than one page.
    const { id } = await caseAbout(victim);
    return follow(detective, await open(detective, `/hs investigation open ${referenceOf(id)}`), 'Claim case');
}

/**
 * The body at a spot, as the bot sees it: a mannequin left where the victim fell. Other tests leave
 * bodies a few blocks away, so it is the one at this spot and no other.
 */
export async function corpseSeenBy(bot: Bot, spot: string): Promise<Entity> {
    const [x, , z] = spot.split(' ').map(Number);
    const off = (entity: Entity) => Math.hypot(entity.position.x - (x + 0.5), entity.position.z - (z + 0.5));
    // The nearest one. A neighbouring test's victim can die a block or two from where they were
    // stood, which is within reach of this spot, and clicking their body reports their case.
    return until(`a body at ${spot}`, () => Object.values(bot.entities)
        .filter(entity => entity.name === 'mannequin' && off(entity) < 1.2)
        .sort((a, b) => off(a) - off(b))[0], undefined, 8000);
}

/** Right-clicks a body, the way a player does to search it or to report it. */
export function clickCorpse(bot: Bot, corpse: Entity): void {
    // 26.1 made this packet one shape for every click on an entity: a hand and where on it. Before
    // that it said which kind of click it was, and only a click at a point carried one.
    const fields = protocolAt(bot, 'play', 'toServer', 'types', 'packet_use_entity', 1);
    if (!Array.isArray(fields)) throw new Error(`Minecraft ${bot.version} has no use_entity packet where a bot looks for it`);
    const named = (field: unknown) => typeof field === 'object' && field !== null && 'name' in field && field.name === 'mouse';
    if (fields.some(named)) {
        bot._client.write('use_entity', { target: corpse.id, mouse: 2, x: 0, y: 0.5, z: 0, hand: 0, sneaking: false });
    } else {
        bot._client.write('use_entity', { target: corpse.id, hand: 'main_hand', location: { x: 0, y: 0.5, z: 0 }, sneaking: false });
    }
}

/** Stands a player two blocks from where a victim fell, which is close enough to see the body. */
export async function goToScene(server: Console, name: string, murder: Case): Promise<void> {
    const [x, y, z] = murder.spot.split(' ').map(Number);
    // Two blocks away, on the side the floor is on: the spots reach its east edge.
    await server.execute(`tp ${name} ${x > 10 ? x - 2 : x + 2} ${y} ${z}`);
    await wait(1200);
}
