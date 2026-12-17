import type { Bot } from 'mineflayer';
import type { Item } from 'prismarine-item';
import type { PlayerWrapper } from '@plugwright/runner';
import { Case, caseAbout, claim, clickCorpse, corpseSeenBy, goToScene, referenceOf, reportedMurder } from './cases.js';
import { forgetDialogs, nextDialog, press, protocolAt } from './dialogs.js';
import { follow, labels, open } from './files.js';
import { restoreConfig, setConfig } from './tools.js';
import { chatLine, db, dbValue, gather, hasRoom, hit, until, wait, watch, type Seen } from './world.js';

/**
 * The clue search played for real: a detective with a brush finds the clues the search buried and
 * brushes them out of the ground.
 *
 * A buried clue is a real block of suspicious sand on the server, holding the clue item, and every
 * player is told it is the block it replaced: the plugin rewrites each block change about it on the
 * way out. So a bot sees no sand. What it does see is the server telling it, as the search starts,
 * what is at each clue's block: one block change per clue, naming the block that was already there.
 * That is how a bot learns where to brush. The console's `execute if block` says whether the sand is
 * still there, which is the server's own answer.
 *
 * Brushing is vanilla's: a right-click on the block with a brush starts using the brush, and while
 * the player keeps looking at the block, the server strokes it every ten ticks. Ten strokes take it
 * out, and the item pops out of the face being brushed. Nothing else has to be sent: the server
 * reads the player's view each tick, and a look away, another item in hand or a release stops it.
 */

type Console = { execute(command: string): Promise<string> };
type Player = PlayerWrapper;

/** A block, as numbers. */
export interface Block { x: number; y: number; z: number }

export const key = (b: Block) => `${b.x} ${b.y} ${b.z}`;

/**
 * Starts writing down every block the server tells the bot about one at a time or in a batch. Call it
 * before the search starts; what it returns is everything told since, and `stop` ends it.
 */
export function blockChanges(bot: Bot): { seen: Block[]; stop(): void } {
    const seen: Block[] = [];
    const one = (packet: { location: Block }) => { seen.push({ x: packet.location.x, y: packet.location.y, z: packet.location.z }); };
    const batch = (packet: { chunkCoordinates: Block; records: number[] }) => {
        const section = packet.chunkCoordinates;
        for (const record of packet.records) {
            // Each record is the block state above twelve bits of position: x, z and y in four each.
            const local = Number(BigInt(record) & 0xfffn);
            seen.push({ x: section.x * 16 + (local >> 8), y: section.y * 16 + (local & 0xf), z: section.z * 16 + ((local >> 4) & 0xf) });
        }
    };
    bot._client.on('block_change', one);
    bot._client.on('multi_block_change', batch);
    return { seen, stop: () => { bot._client.removeListener('block_change', one); bot._client.removeListener('multi_block_change', batch); } };
}

/** Whether the server has suspicious sand at a block: a buried clue, as the server has it. */
export async function buried(server: Console, at: Block): Promise<boolean> {
    return /passed/i.test(await server.execute(`execute if block ${at.x} ${at.y} ${at.z} minecraft:suspicious_sand`));
}

/** The blocks of a list that the server has a clue buried in, each once. */
export async function buriedAmong(server: Console, blocks: Block[]): Promise<Block[]> {
    const unique = [...new Map(blocks.map(b => [key(b), b])).values()];
    const found: Block[] = [];
    for (const b of unique) if (await buried(server, b)) found.push(b);
    return found;
}

/** The item clues a case holds in the database: how many it has. */
export const itemCluesOf = (murder: Case) => Number(dbValue(`SELECT COUNT(*) FROM ItemClue WHERE investigationUuid = '${murder.id}'`));

/** A detective's progress on a case, as stored. */
export const progressOf = (murder: Case, detectiveId: string) =>
    Number(dbValue(`SELECT COALESCE(MAX(progress), 0) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}' AND detectiveUniqueIdentifier = '${detectiveId}'`));

/** What the progress tables say a detective found on a case, by how: BRUSHED or SCANNED, one per clue. */
export const foundBy = (murder: Case, detectiveId: string): string[][] =>
    db(`SELECT c.clueId, c.discoveryType FROM InvestigationSessionClue c JOIN InvestigationProgressSession s ON s.sessionId = c.sessionId
        WHERE s.investigationId = '${murder.id}' AND s.detectiveId = '${detectiveId}' ORDER BY c.discoveredAtEpochMs`);

/** The clues of a case the given detective has been credited with brushing. */
export const brushedBy = (murder: Case, detectiveId: string) => foundBy(murder, detectiveId).filter(row => row[1] === 'BRUSHED').map(row => row[0]);

/** The id of a case's corpse clue, which the search credits as brushed the moment it starts. */
export const corpseClueOf = (murder: Case) =>
    dbValue(`SELECT clueUniqueIdentifier FROM PlayerCorpseClue WHERE investigationUuid = '${murder.id}'`);

/** The item clue ids of a case. */
export const itemClueIdsOf = (murder: Case) =>
    db(`SELECT clueUniqueIdentifier FROM ItemClue WHERE investigationUuid = '${murder.id}'`).map(row => row[0]);

/** The clue items a bot is carrying: anything the search hands out is a clue of one of these kinds. */
export const cluesCarried = (bot: Bot): Item[] => bot.inventory.items().filter(item => item.name !== 'brush');

/**
 * Puts a detective at a case's body, opens the search from it and starts it, and returns the blocks
 * the clues were buried in as the server has them. The bot has to be the case's detective already.
 */
export async function startSearch(server: Console, detective: Player, murder: Case, seen: Seen): Promise<Block[]> {
    await goToScene(server, detective.username, murder);
    const corpse = await corpseSeenBy(detective.bot, murder.spot);
    const told = blockChanges(detective.bot);
    try {
        forgetDialogs(detective.bot);
        const offered = nextDialog(detective.bot, 5000);
        clickCorpse(detective.bot, corpse);
        const search = await offered;
        const start = search.buttons.find(button => button.label === 'Start Search');
        if (!start) throw new Error(`the body offered no search: ${search.title} ${search.buttons.map(b => b.label).join(', ')}`);
        await press(detective.bot, start);
        await chatLine(seen, /The search has begun\./);
        // The clues are told again two ticks after they are placed: wait for that too.
        await wait(800);
    } finally {
        told.stop();
    }
    return buriedAmong(server, told.seen);
}

/** A murder, reported and claimed by this detective: the case the search is played on. */
export async function claimedMurder(server: Console, detective: Player, killer: Player, victim: Player, blows?: number[]): Promise<Case> {
    const murder = await reportedMurder(server, killer, victim, blows);
    await claim(detective, victim.username);
    return murder;
}

/** The hand field of a packet, as this bot's version writes it. */
function handOf(bot: Bot, packet: string): string | number {
    const fields = protocolAt(bot, 'play', 'toServer', 'types', packet, 1);
    const hand = Array.isArray(fields)
        ? fields.find((field: unknown) => typeof field === 'object' && field !== null && 'name' in field && field.name === 'hand')
        : undefined;
    const type: unknown = typeof hand === 'object' && hand !== null && 'type' in hand ? hand.type : undefined;
    return Array.isArray(type) && type[0] === 'mapper' ? 'main_hand' : 0;
}

/** The block a bot stands in to brush a clue: on the floor beside it, toward the middle of the floor. */
export function besideClue(clue: Block): Block {
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        if (hasRoom(clue.x + dx, clue.z + dz, 1)) return { x: clue.x + dx, y: clue.y + 1, z: clue.z + dz };
    }
    return { x: clue.x, y: clue.y + 1, z: clue.z };
}

/** Stands a bot on the block beside a clue and looks at the clue's top. */
export async function standToBrush(server: Console, player: Player, clue: Block): Promise<void> {
    const at = besideClue(clue);
    await server.execute(`tp ${player.username} ${at.x + 0.5} ${at.y} ${at.z + 0.5}`);
    await until(`${player.username} beside the clue`, () => {
        const p = player.bot.entity.position;
        return Math.abs(p.x - (at.x + 0.5)) < 0.2 && Math.abs(p.z - (at.z + 0.5)) < 0.2 && player.bot.entity.onGround;
    }, undefined, 4000);
    await player.bot.lookAt(player.bot.entity.position.offset(clue.x + 0.5 - player.bot.entity.position.x, clue.y + 1 - player.bot.entity.position.y, clue.z + 0.5 - player.bot.entity.position.z), true);
    await wait(250);
}

let sequence = 1000;

/**
 * Right-clicks the top of a block with what is in hand and keeps looking at it, as a player holding
 * the button does: with a brush, that is brushing. Sent by hand because Mineflayer's `activateBlock`
 * writes the hand as a number, and looks at the block's middle on the way, where the bot is already
 * looking at its top.
 */
export function rightClickTop(player: Player, at: Block): void {
    player.bot._client.write('block_place', {
        hand: handOf(player.bot, 'packet_block_place'), location: { x: at.x, y: at.y, z: at.z }, direction: 1,
        cursorX: 0.5, cursorY: 1, cursorZ: 0.5, insideBlock: false, worldBorderHit: false, sequence: sequence++,
    });
    player.bot._client.write('arm_animation', { hand: handOf(player.bot, 'packet_arm_animation') });
}

/** Lets go of the use button: the brush stops. */
export function letGo(player: Player): void {
    player.bot._client.write('block_dig', { status: 5, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 });
}

/** Ten strokes at one every ten ticks, with room for a slow tick. */
export const FULL_BRUSH_MS = 6500;

/**
 * Brushes a clue for a while and lets go. The brush in hand is the caller's: this only stands,
 * looks, holds and lets go.
 */
export async function brushFor(server: Console, player: Player, clue: Block, ms: number): Promise<void> {
    await standToBrush(server, player, clue);
    rightClickTop(player, clue);
    await wait(ms);
    letGo(player);
    await wait(200);
}

/**
 * Brushes a clue until the server has it out of the ground, trying again if a brushing came to
 * nothing. Now and then the first right-click after a teleport is not taken as a brush: the
 * server has the bot a moment behind where it stands. A person would just click again.
 */
export async function brushOut(server: Console, player: Player, clue: Block): Promise<void> {
    for (let tries = 0; tries < 3; tries++) {
        await brushFor(server, player, clue, FULL_BRUSH_MS);
        if (!(await buried(server, clue))) return;
    }
    throw new Error(`${player.username} brushed ${key(clue)} three times and it is still in the ground`);
}

const SEARCH_CONFIG = 'murder-clue-capture-minigame.yml';

/** Sets keys of the running server's search config and reloads. Returns the file as it was. */
export const setSearchConfig = (server: Console, values: Record<string, string>) =>
    setConfig(server, SEARCH_CONFIG, values);

/** Puts the search config back as it was, and reloads. */
export const restoreSearchConfig = (server: Console, original: string) =>
    restoreConfig(server, SEARCH_CONFIG, original);

/**
 * A murder by two players' bare hands, ten points each, reported by the victim: a case with two
 * clues, a chipped tooth for each of them. `at` puts the victim somewhere of the test's own.
 */
export async function twoKillerMurder(server: Console, a: Player, b: Player, victim: Player, at?: string): Promise<Case> {
    const seen = watch(victim.bot);
    const spot = await gather(server, [a.username, b.username, victim.username], at);
    await hit(server, a.username, victim.username, 10);
    await hit(server, b.username, victim.username, 10);
    await chatLine(seen, /You were killed/);
    await wait(700);
    victim.chat('/911');
    await chatLine(seen, /You reported .+'s corpse\. Detectives have been notified/);
    seen.stop();
    const { id } = await caseAbout(victim.username);
    return { reference: referenceOf(id), id, victim: victim.username, killer: b.username, spot };
}

/** The case's steps, as its detective's steps screen lists them: each step's name and state. */
export const steps = async (player: Player, murder: Case) =>
    labels(await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'My steps')).map(label => label.replace(/^\d+\/\d+ /, ''));

/** The clue count the search's action bar showed last, as "1/2". */
export const lastCount = (seen: Seen): string | undefined =>
    [...seen.actionBars].reverse().map(line => /Clues: (\d+\/\d+)/.exec(line)?.[1]).find(found => found !== undefined);

/** The running searches, as staff list them. */
export const searchesListed = async (server: Console) => (await server.execute('hs admin minigame list')).replace(/§./g, '');

/** The level event a brushed block gives off when its item comes out. */
export const BRUSHED_OUT = 3008;

/** Starts writing down every brushed-out burst a bot is shown, by block. */
export function burstsSeen(bot: Bot): { seen: string[]; stop(): void } {
    const seen: string[] = [];
    const on = (packet: { effectId: number; location: Block }) => { if (packet.effectId === BRUSHED_OUT) seen.push(key(packet.location)); };
    bot._client.on('world_event', on);
    return { seen, stop: () => bot._client.removeListener('world_event', on) };
}

/** What the server has at a block, by name, for the ones a test asks about. */
export async function isBlock(server: Console, at: Block, block: string): Promise<boolean> {
    return /passed/i.test(await server.execute(`execute if block ${at.x} ${at.y} ${at.z} ${block}`));
}

/** Waits until an answer the server has to be asked for comes true. */
export async function eventually(what: string, check: () => Promise<boolean>, timeoutMs = 6000): Promise<void> {
    const deadline = Date.now() + timeoutMs;
    while (!(await check())) {
        if (Date.now() > deadline) throw new Error(`${what} did not happen within ${timeoutMs}ms.`);
        await wait(200);
    }
}

export { watch };
