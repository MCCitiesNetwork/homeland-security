import type { Bot } from 'mineflayer';
import type { PlayerWrapper } from '@plugwright/runner';
import { Dialog } from './dialogs.js';
import { follow, open } from './files.js';
import { serverAt } from './jail.js';
import { restoreConfig, setConfig } from './tools.js';
import { plainText, until, wait } from './world.js';

type Console = { execute(command: string): Promise<string> };
type Player = PlayerWrapper;

/**
 * Tracking a player: the compass an officer's action bar shows, started from a player's file or
 * their wanted points and ended by /hs track cancel. The compass is an action bar and nothing else:
 * no item, no chat line to the target, and no Directions guidance.
 */

/** One action bar line as the bot received it. */
export interface Bar {
    text: string;
    /** Whether any part of it is drawn obfuscated: how a broken compass hides its details. */
    obfuscated: boolean;
    /** The plain text of only the obfuscated parts. */
    hidden: string;
    at: number;
}

/** A component's fields, once it is known to be an object. */
const fieldsOf = (node: unknown): Record<string, unknown> | null =>
    typeof node === 'object' && node !== null && !Array.isArray(node) ? node as Record<string, unknown> : null;

/** Whether a style flag is set, as JSON (true) or NBT (a byte of 1) writes it. */
const flagged = (value: unknown): boolean =>
    value === 1 || value === true || fieldsOf(value)?.value === 1 || fieldsOf(value)?.value === true;

/** The text of every part of a component drawn obfuscated, its children included. */
function hiddenText(node: unknown, inherited = false): string {
    if (typeof node === 'string') return inherited ? node : '';
    if (Array.isArray(node)) return node.map(child => hiddenText(child, inherited)).join('');
    const fields = fieldsOf(node);
    if (!fields) return '';
    if (fields.type === 'list') return hiddenText(fieldsOf(fields.value)?.value ?? [], inherited);
    if (fields.type === 'compound') return hiddenText(fields.value, inherited);
    if (fields.type === 'string') return inherited ? plainText(fields.value) : '';
    const own = fields.obfuscated !== undefined ? flagged(fields.obfuscated) : inherited;
    return hiddenText(fields[''], own) + hiddenText(fields.text, own) + hiddenText(fields.extra, own);
}

/** Records every action bar a bot is sent, with whether it is obfuscated. */
export function bars(bot: Bot): Bar[] {
    const seen: Bar[] = [];
    bot._client.on('action_bar', (packet: unknown) => {
        const node = fieldsOf(packet)?.text ?? packet;
        const hidden = hiddenText(node);
        seen.push({ text: plainText(node), obfuscated: hidden !== '', hidden, at: Date.now() });
    });
    return seen;
}

/** A tracking bar, read. */
export interface Compass { target: string; heading: string; facing: string; distance: number; vertical: string }

/** Reads a tracking bar as shipped, or null for any other line. */
export function compassOf(bar: Bar | undefined): Compass | null {
    // A broken compass sends question marks where its details would be, so the distance may be none.
    const parts = /^Tracking (\S+) \| heading: (\S+) yours: (\S+) \| (\d+m|\?+) ?(.*)$/.exec(bar?.text ?? '');
    return parts ? { target: parts[1], heading: parts[2], facing: parts[3], distance: parseInt(parts[4], 10), vertical: parts[5] } : null;
}

/** The newest tracking bar since a moment, or undefined. */
export const compassSince = (seen: Bar[], since: number) => [...seen].reverse().find(bar => bar.at >= since && compassOf(bar));

/** Waits for a tracking bar that matches, and returns it read. */
export async function compassUntil(seen: Bar[], what: string, matches: (compass: Compass, bar: Bar) => boolean, timeoutMs = 5000): Promise<Compass> {
    const since = Date.now();
    const bar = await until(what, () => [...seen].reverse().find(b => b.at >= since && compassOf(b) && matches(compassOf(b)!, b)), undefined, timeoutMs)
        .catch(error => { throw new Error(`${error.message} Bars since: ${seen.filter(b => b.at >= since).slice(-6).map(b => JSON.stringify(b.text)).join(' ; ')}`); });
    return compassOf(bar)!;
}

const COMPASS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'];

/** The compass point of a yaw, as the plugin works it out (CompassPoints.indexOfYaw). */
export function pointOfYaw(yaw: number): string {
    const normalised = ((yaw % 360) + 360) % 360;
    const southFirst = Math.floor((normalised + 22.5) / 45) % 8;
    return COMPASS[(southFirst + 4) % 8];
}

/** Where a compass held at one place points for another, and how far, as the plugin works it out. */
export function bearing(from: { x: number; z: number }, to: { x: number; z: number }): { heading: string; distance: number } {
    const dx = to.x - from.x, dz = to.z - from.z;
    return { heading: pointOfYaw(Math.atan2(-dx, dz) * 180 / Math.PI), distance: Math.round(Math.hypot(dx, dz)) };
}

/** Where the server says each of two players is, and so what a compass should read between them. */
export async function expected(server: Console, officer: string, target: string): Promise<{ heading: string; distance: number }> {
    return bearing(await serverAt(server, officer), await serverAt(server, target));
}

/** Two spots on the floor, apart along x, for an officer and the one they follow. */
let pairs = 0;
export function farApart(): { officer: string; target: string; officerAt: { x: number; z: number }; targetAt: { x: number; z: number } } {
    // A row of the floor of its own, far from the grid freshSpot hands out first: z from 12 down.
    const index = pairs++ % 12;
    const z = 13 - 3 * Math.floor(index / 2);
    const officerAt = { x: index % 2 === 0 ? -30 : -8, z };
    const targetAt = { x: officerAt.x + 18, z };
    return { officer: `${officerAt.x + 0.5} 100 ${z + 0.5}`, target: `${targetAt.x + 0.5} 100 ${z + 0.5}`, officerAt, targetAt };
}

/** Puts an officer and their target on the floor, facing as asked, both in survival. */
export async function place(server: Console, officer: Player, target: Player, yaw = 0): Promise<ReturnType<typeof farApart>> {
    const spots = farApart();
    await server.execute(`gamemode survival ${officer.username}`);
    await server.execute(`gamemode survival ${target.username}`);
    await server.execute(`tp ${officer.username} ${spots.officer} ${yaw} 0`);
    await server.execute(`tp ${target.username} ${spots.target}`);
    await wait(300);
    return spots;
}

/** The nodes an officer needs to open a player's file and track from it. */
export const OFFICER = ['officer', 'record.criminal.other'];

/**
 * Starts a track from the target's file, as an officer does: Track, then Start Tracking. Returns the
 * file it lands on.
 */
export async function trackFromFile(officer: Player, target: string): Promise<Dialog> {
    const file = await open(officer, `/hs player ${target}`);
    const confirm = await follow(officer, file, 'Track');
    return follow(officer, confirm, 'Start Tracking');
}

/** The player's wanted points screen, from their file. */
export async function wantedPoints(officer: Player, target: string): Promise<Dialog> {
    return follow(officer, await open(officer, `/hs player ${target}`), 'Wanted Points');
}

const TRACKING_CONFIG = 'player-tracking-config.yml';

/** Changes keys of the running server's tracking config and reloads. Returns the file as it was. */
export const setTrackingConfig = (server: Console, values: Record<string, string>) =>
    setConfig(server, TRACKING_CONFIG, values);

/** Puts the tracking config back as it was, and reloads. */
export const restoreTrackingConfig = (server: Console, original: string) =>
    restoreConfig(server, TRACKING_CONFIG, original);

/**
 * A stone platform high in the Nether for a player to stand on, so a test can put somebody in
 * another world. The chunk is kept loaded, since a fill in an unloaded chunk does nothing.
 */
export async function netherSpot(server: Console): Promise<string> {
    await server.execute('execute in minecraft:the_nether run forceload add 0 0');
    await server.execute('execute in minecraft:the_nether run fill -2 199 -2 2 199 2 minecraft:stone');
    await server.execute('execute in minecraft:the_nether run fill -2 200 -2 2 203 2 minecraft:air');
    return '0.5 200 0.5';
}

/** Sends a player to the Nether platform. */
export async function toNether(server: Console, name: string): Promise<void> {
    const spot = await netherSpot(server);
    await server.execute(`execute in minecraft:the_nether run tp ${name} ${spot}`);
    await wait(800);
}
