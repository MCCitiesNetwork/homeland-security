import { execSync } from 'node:child_process';
import type { Bot } from 'mineflayer';
import { Dialog, readDialog } from './dialogs.js';
import { pluginFile } from './style.js';

export { pluginFile } from './style.js';

export const wait = (ms: number) => new Promise<void>(resolve => setTimeout(resolve, ms));

/** Everything a bot is shown, in the order it arrived: chat lines, dialogs, action bar lines and boss bars. */
export interface Seen {
    chat: string[];
    dialogs: Dialog[];
    actionBars: string[];
    /** The title of each boss bar added or retitled, in order, and '(removed)' for each one taken away. */
    bossBars: string[];
    /** Chat, dialog titles and action bars together, tagged, for a failure message. */
    all: string[];
    stop(): void;
}

/** The plain text of a text component, as JSON or as NBT, read as {@code unknown} and checked as it goes. */
export function plainText(node: unknown): string {
    if (typeof node === 'string') return node;
    if (Array.isArray(node)) return node.map(plainText).join('');
    if (typeof node !== 'object' || node === null) return '';
    const fields = node as Record<string, unknown>;
    if (fields.type === 'string') return plainText(fields.value);
    if (fields.type === 'list') {
        const list = fields.value;
        return plainText(typeof list === 'object' && list !== null ? (list as Record<string, unknown>).value : undefined);
    }
    if (fields.type === 'compound') return plainText(fields.value);
    return plainText(fields.text) + plainText(fields.extra) + plainText(fields['']);
}

/** Starts recording what a bot is shown. */
export function watch(bot: Bot): Seen {
    const seen: Seen = { chat: [], dialogs: [], actionBars: [], bossBars: [], all: [], stop: () => undefined };
    const onMessage = (message: { toString(): string }) => {
        const line = message.toString();
        seen.chat.push(line); seen.all.push('chat: ' + line);
    };
    const onDialog = (packet: unknown) => {
        const dialog = readDialog(packet);
        seen.dialogs.push(dialog); seen.all.push('dialog: ' + dialog.title);
    };
    const onActionBar = (packet: unknown) => {
        const text = typeof packet === 'object' && packet !== null ? (packet as Record<string, unknown>).text : undefined;
        const line = plainText(text ?? packet);
        seen.actionBars.push(line); seen.all.push('actionbar: ' + line);
    };
    const onBossBar = (packet: unknown) => {
        const fields = typeof packet === 'object' && packet !== null ? packet as Record<string, unknown> : {};
        // Actions: 0 add, 1 remove, 2 health, 3 title, 4 style, 5 flags. Only add and title carry a title.
        const line = fields.action === 1 ? '(removed)' : fields.action === 0 || fields.action === 3 ? plainText(fields.title) : undefined;
        if (line === undefined) return;
        seen.bossBars.push(line); seen.all.push('bossbar: ' + line);
    };
    bot.on('message', onMessage);
    bot._client.on('show_dialog', onDialog);
    bot._client.on('action_bar', onActionBar);
    bot._client.on('boss_bar', onBossBar);
    seen.stop = () => {
        bot.removeListener('message', onMessage);
        bot._client.removeListener('show_dialog', onDialog);
        bot._client.removeListener('action_bar', onActionBar);
        bot._client.removeListener('boss_bar', onBossBar);
    };
    return seen;
}

/** Waits until {@code find} returns something, or fails saying what was seen instead. */
export async function until<T>(what: string, find: () => T | undefined | null | false, seen?: Seen, timeoutMs = 5000): Promise<T> {
    const deadline = Date.now() + timeoutMs;
    for (;;) {
        const found = find();
        if (found) return found;
        if (Date.now() > deadline) {
            throw new Error(`${what} did not happen within ${timeoutMs}ms.` + (seen ? ` Seen:\n  ${seen.all.slice(-25).join('\n  ')}` : ''));
        }
        await wait(50);
    }
}

/** Waits for a chat line that matches. */
export function chatLine(seen: Seen, pattern: RegExp, timeoutMs = 5000): Promise<string> {
    return until(`a chat line like ${pattern}`, () => seen.chat.find(line => pattern.test(line)), seen, timeoutMs);
}

/** Waits for a dialog whose title matches. */
export function dialogTitled(seen: Seen, pattern: RegExp, timeoutMs = 5000): Promise<Dialog> {
    return until(`a dialog titled like ${pattern}`, () => [...seen.dialogs].reverse().find(d => pattern.test(d.title)), seen, timeoutMs);
}

/**
 * The container of this run's database. The build names it after the lane it was given
 * (-Pe2eLane), which is the port it wrote into the plugin's config less the first lane's.
 */
const DATABASE = (() => {
    const config = pluginFile('config.yml');
    const lane = Number(/port:\s*(\d+)/.exec(config)?.[1] ?? 3311) - 3311;
    return lane === 0 ? 'hs-e2e-db' : `hs-e2e-db-${lane}`;
})();

/**
 * A bot's account id, as the server gave it at login and the database stores it. A query scoped
 * to it reads this spec's rows and no other spec's.
 */
export function uuidOf(bot: Bot): string {
    return bot.player.uuid;
}

/** Runs SQL against the test server's database and returns its rows, one array of columns each. */
export function db(sql: string): string[][] {
    // On one line: the client reads a line break inside -e as a command of its own.
    const out = execSync(`docker exec ${DATABASE} mariadb -uroot -pe2e-only -N -B homeland_security -e ${JSON.stringify(sql.replace(/\s+/g, ' '))}`, { stdio: ['ignore', 'pipe', 'pipe'] }).toString();
    return out.split('\n').filter(line => line !== '').map(line => line.split('\t'));
}

/** One value from the database, such as a count. */
export function dbValue(sql: string): string {
    return db(sql)[0]?.[0] ?? '';
}

/**
 * How long a save may take to reach the database: saves are written off the main thread. A wait for
 * a row and a wait to be sure no row came are both this long, so a slow save fails a test either way.
 */
const SAVED_WITHIN_MS = 6000;

/** Waits for the database to say so: saves are written off the main thread. */
export function dbUntil(what: string, sql: string, matches: (rows: string[][]) => boolean, timeoutMs = SAVED_WITHIN_MS): Promise<string[][]> {
    return until(what + ` (${sql})`, () => { const rows = db(sql); return matches(rows) ? rows : undefined; }, undefined, timeoutMs);
}

type Console = { execute(command: string): Promise<string> };

/**
 * How long a player shrugs off further hits after one lands. Inside it a second hit deals only what
 * it has over the first, so two blows a tick apart are one blow to the server. Every hit here waits
 * it out, which is also what makes the amounts in a test the amounts that were dealt.
 */
const AFTER_A_HIT_MS = 600;

/**
 * Damages one player as another, through the server's own /damage. It goes through the same
 * damage event a sword does, so the plugin sees a real hit with the attacker on it, for exactly
 * the amount asked, which is what a test about blame wants. It is not a swing: no cooldown, no
 * critical hit, no sweep, no enchantment, no knockback. For those, see combat.ts.
 */
export async function hit(server: Console, attacker: string, victim: string, amount: number, type = 'minecraft:player_attack'): Promise<void> {
    await server.execute(`damage ${victim} ${amount} ${type} by ${attacker}`);
    await wait(AFTER_A_HIT_MS);
}

/** Damages a player with nobody behind it: a fall, lava, a cactus. */
export async function hurt(server: Console, victim: string, amount: number, type: string, pauseAfter = true): Promise<void> {
    await server.execute(`damage ${victim} ${amount} ${type}`);
    if (pauseAfter) await wait(AFTER_A_HIT_MS);
}

let spotsTaken = 0;

/**
 * The floor the tests stand on: 48 blocks wide and four times that deep, built by
 * plugins/test-world.ts. A helper that wants room around a spot measures against these, never
 * against numbers of its own. North is -z, as in the game.
 */
export const FLOOR = { west: -32, east: 15, north: -176, south: 15 };

/**
 * One spot every three blocks: sixteen across, forty-eight down. The southmost quarter of the floor
 * is left to the specs that lay out lines of fire of their own (combat-ranged.ts).
 */
const SPOTS_ACROSS = 16;
const SPOTS = SPOTS_ACROSS * 48;

/** How far from the spawn a spot has to be: past the reach of an end crystal's blast. */
const NEAR_SPAWN = 14;

/**
 * Somewhere on the floor no test has stood yet. A crime scene is left where a body fell, and a
 * fight takes in hits near it, so a test that stood where another had would find a body it did not
 * make, or its first blow read as part of somebody else's fight. There are about 700 spots, which is
 * more than a whole run takes; it had 256, and a run of 450 tests came round to used ground.
 */
export function freshSpot(): string {
    for (;;) {
        const index = spotsTaken++ % SPOTS;
        const x = -30 + 3 * (index % SPOTS_ACROSS);
        const z = 12 - 3 * Math.floor(index / SPOTS_ACROSS);
        // Not near the spawn, at 0 0: a bot a test made and never moved stands there, and a blast
        // or a wolf at a spot beside it drew that bot into the test's fight.
        if (Math.hypot(x, z) > NEAR_SPAWN) return `${x} 100 ${z}`;
    }
}

/** Whether a spot has at least `margin` blocks of floor on every side of it. */
export function hasRoom(x: number, z: number, margin: number): boolean {
    return x >= FLOOR.west + margin && x <= FLOOR.east - margin && z >= FLOOR.north + margin && z <= FLOOR.south - margin;
}

/**
 * A fresh spot with at least `margin` blocks of floor on every side of it, for a test that stands
 * somebody that far from it. The spots nearer an edge are passed over.
 */
export function spotWithRoom(margin: number): string {
    // Spots are dealt round and round, so one pass over all of them finds a spot with room or none ever will.
    for (let tried = 0; tried < SPOTS; tried++) {
        const spot = freshSpot();
        const [x, , z] = spot.split(' ').map(Number);
        if (hasRoom(x, z, margin)) return spot;
    }
    throw new Error(`no spot has ${margin} blocks of floor round it`);
}

/** Where killing is no crime: a region with murder cases switched off. */
export const NO_CRIME_ARENA = '-55 100 -55';

/**
 * Puts everybody at one spot, in survival, and returns where. A bot that has just joined is at full
 * health; one that has been hurt is healed with {@link heal}, which takes a moment and so is not
 * done here: a heal still running when the first blow lands heals it straight back.
 */
export async function gather(server: Console, names: string[], at = freshSpot()): Promise<string> {
    for (const name of names) {
        await server.execute(`gamemode survival ${name}`);
        await server.execute(`tp ${name} ${at}`);
    }
    return at;
}

/** Brings a bot back to full health and waits until the healing has stopped. */
export async function heal(server: Console, names: string[]): Promise<void> {
    for (const name of names) await server.execute(`effect give ${name} minecraft:instant_health 1 10 true`);
    await wait(1500);
    for (const name of names) await server.execute(`effect clear ${name}`);
}

/** Brings a dead bot back and waits until the server has it alive. */
export async function respawn(bot: Bot): Promise<void> {
    bot.respawn();
    bot._client.write('client_command', { actionId: 0 });
    await until('the respawn', () => bot.health > 0);
}

/** What no player should ever be shown: an id, an unfilled placeholder, markup, a missing value, a raw key. */
const LEAKS: [string, RegExp][] = [
    ['a raw UUID', /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i],
    ['an unfilled placeholder', /%[a-z][a-z0-9_]*%/],
    ['unrendered markup', /<\/?(red|green|gray|grey|white|yellow|gold|aqua|blue|bold|b|i|u|click|hover|color|gradient|prefix|newline|br|#[0-9a-fA-F]{6})(:[^>]*)?>/],
    ['the word null', /\bnull\b/],
    ['an arrow bullet', /→/],
    ['a raw message key', /^(?:[a-z][a-z0-9-]*\.){1,4}[a-z][a-z0-9-]*$/],
    ['an exception', /Exception|\bat com\.minecraftcitiesnetwork|java\.lang\./],
];

/** Every way a line of text leaks something a player should not read. Empty when it is clean. */
export function leaksIn(text: string): string[] {
    return LEAKS.filter(([, pattern]) => pattern.test(text)).map(([name]) => `${name} in "${text}"`);
}

/** Every leak in a dialog: its title, body, inputs and buttons with their tooltips. */
export function leaksInDialog(dialog: Dialog): string[] {
    const texts = [dialog.title, ...dialog.body, ...dialog.buttons.flatMap(b => [b.label, b.tooltip]), dialog.exit?.label ?? '', dialog.exit?.tooltip ?? ''];
    return texts.filter(text => text !== '').flatMap(leaksIn).map(leak => `${dialog.title}: ${leak}`);
}

/** Every leak in everything a bot was shown. */
export function leaksSeen(seen: Seen): string[] {
    return [...seen.chat.flatMap(leaksIn), ...seen.actionBars.flatMap(leaksIn), ...seen.dialogs.flatMap(leaksInDialog)];
}

/** How many cases there are about this victim's death. A case is titled after its victim. */
export function casesAbout(victim: string): number {
    return Number(dbValue(`SELECT COUNT(*) FROM Investigation WHERE titlePlainText LIKE '${victim} %'`));
}

/**
 * The stored self-defence flag of the murder case about this victim, as a query for `dbUntil`: one
 * row with the flag as '1' or '0', and none until a case is stored.
 */
export function selfDefenceOf(victim: string): string {
    return `SELECT m.isSelfDefence FROM MurderInvestigation m JOIN Investigation i
            ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${victim} %'`;
}

/** Waits until there are this many cases about a victim. */
export async function casesAboutUntil(victim: string, count: number, timeoutMs = SAVED_WITHIN_MS): Promise<unknown> {
    try {
        return await until(`${count} case(s) about ${victim}`, () => casesAbout(victim) === count, undefined, timeoutMs);
    } catch (error) {
        throw new Error(`${error instanceof Error ? error.message : String(error)} Found ${casesAbout(victim)}.`);
    }
}

/** Stays long enough to be sure something did not happen: as long as a save may take to arrive. */
export const settle = () => wait(SAVED_WITHIN_MS);

/** Gives a player one of the plugin's permission nodes, and nothing else. */
export async function grant(server: Console, name: string, ...nodes: string[]): Promise<void> {
    for (const node of nodes) await server.execute(`lp user ${name} permission set homelandsecurity.${node} true`);
    await wait(400);
}

/** Takes a node away again. */
export async function revoke(server: Console, name: string, ...nodes: string[]): Promise<void> {
    for (const node of nodes) await server.execute(`lp user ${name} permission unset homelandsecurity.${node}`);
    await wait(400);
}
