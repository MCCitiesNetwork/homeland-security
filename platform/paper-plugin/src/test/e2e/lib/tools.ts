import { readFileSync, writeFileSync } from 'node:fs';
import type { Bot } from 'mineflayer';
import type { Item } from 'prismarine-item';
import type { PlayerWrapper } from '@plugwright/runner';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { clickCorpse } from './cases.js';
import { entityOf, use } from './combat.js';
import { chatLine, grant, until, wait, type Seen } from './world.js';

/**
 * The police tools in a player's hands: handcuffs, the baton, the taser, pepper spray. Each is an
 * item the plugin stamps with its key, handed out by `/hs tool police <key>`. Nexo is not on the
 * test server, so every tool is the plugin's stand-in, a sheet of paper named for its Nexo item.
 */

type Console = { execute(command: string): Promise<string> };
type Player = PlayerWrapper;

/** The display name the stand-in item of a tool carries, as `hs_handcuffs`. */
export const MOCK_NAMES: Record<string, string> = {
    handcuffs: 'hs_handcuffs', baton: 'hs_baton', taser: 'hs_taser',
    pepper_spray: 'hs_pepper_spray', magnifying_glass: 'hs_magnifying_glass',
};

/** The plain text of an item's custom name, as the bot sees it, or ''. */
export function itemName(item: Item | null | undefined): string {
    const raw: unknown = item?.customName ?? item?.displayName ?? '';
    return typeof raw === 'string' ? raw : JSON.stringify(raw);
}

/** An item's data components as the bot read them, which Mineflayer has and does not type. */
export function componentsOf(item: Item | undefined): unknown {
    return item === undefined ? undefined : (item as Item & { components?: unknown }).components;
}

/** Whether an item is the stand-in of the tool of this key. */
function isTool(item: Item, key: string): boolean {
    const stamped: unknown = componentsOf(item) ?? item.nbt ?? item.customName ?? '';
    return JSON.stringify(stamped).includes(MOCK_NAMES[key]) || itemName(item).includes(MOCK_NAMES[key]);
}

/** The tool item of this key in the bot's inventory, if it has one. */
export function toolIn(bot: Bot, key: string): Item | undefined {
    return bot.inventory.items().find(item => isTool(item, key));
}

/**
 * Lets a player hand themselves tools and be an officer, then gives them one and puts it in their
 * hand. The nodes are left on: a test that needs a player without them makes a fresh one.
 */
export async function armWith(server: Console, player: Player, key: string, officer = true): Promise<Item> {
    await grant(server, player.username, 'tool', 'tool.give', ...(officer ? ['officer'] : []));
    if (!toolIn(player.bot, key)) {
        player.chat(`/hs tool police ${key}`);
        await until(`${player.username} given the ${key}`, () => toolIn(player.bot, key), undefined, 5000);
    }
    return hold(player, key);
}

/** Puts a tool the bot carries in its main hand. */
export async function hold(player: Player, key: string): Promise<Item> {
    const item = toolIn(player.bot, key);
    if (!item) throw new Error(`${player.username} carries no ${key}`);
    await player.bot.equip(item, 'hand');
    await until(`${player.username} holding the ${key}`, () => {
        const held = player.bot.heldItem;
        return held !== null && isTool(held, key);
    });
    return item;
}

/** Right-clicks another player with whatever is in hand, the way a player uses handcuffs on somebody. */
export async function rightClick(actor: Player, target: Player): Promise<void> {
    const them = await entityOf(actor.bot, target);
    await actor.bot.lookAt(them.position.offset(0, 1.2, 0), true);
    clickCorpse(actor.bot, them);
    await wait(250);
}

/** Right-clicks the air with whatever is in hand: how the taser and pepper spray are fired. */
export async function useInAir(player: Player): Promise<void> {
    await use(player);
    await wait(150);
}

/** An officer cuffs somebody standing next to them, and waits until the officer is told so. */
export async function cuff(officer: Player, suspect: Player, so: Seen): Promise<void> {
    const before = so.chat.length;
    await hold(officer, 'handcuffs');
    await rightClick(officer, suspect);
    await until(`${officer.username} told ${suspect.username} is cuffed`,
        () => so.chat.slice(before).find(line => new RegExp(`Cuffed ${suspect.username} for`).test(line)), so, 5000);
    // The leash starts on the next tick.
    await wait(300);
}

/** The officer clicks the cuffed player again, which takes the cuffs off. */
export async function uncuff(officer: Player, suspect: Player, so: Seen): Promise<void> {
    // The cuffs ignore a second click inside half a second.
    await wait(600);
    const before = so.chat.length;
    await hold(officer, 'handcuffs');
    await rightClick(officer, suspect);
    await until(`${officer.username} told ${suspect.username} is uncuffed`,
        () => so.chat.slice(before).find(line => new RegExp(`Uncuffed ${suspect.username}`).test(line)), so, 5000);
}

/** Starts and stops sneaking once: one escape attempt for a cuffed player. */
export async function sneakOnce(player: Player): Promise<void> {
    player.bot.setControlState('sneak', true);
    await wait(120);
    player.bot.setControlState('sneak', false);
    await wait(120);
}

/** The level of a potion effect on a bot, 1 for level I, or 0 when it has none. */
export function effectLevel(bot: Bot, effect: string): number {
    const id = Object.values(bot.registry.effects).find(e => String(e.name).toLowerCase() === effect.toLowerCase())?.id;
    // Keyed by the effect's id: Mineflayer types it as a list and fills it as an object.
    const found = id === undefined ? undefined : bot.entity.effects[id];
    return found ? found.amplifier + 1 : 0;
}

/** Waits for a bot to have an effect at least at this level. */
export function effectUntil(player: Player, effect: string, level = 1, timeoutMs = 3000): Promise<unknown> {
    return until(`${player.username} with ${effect} ${level}, has ${effectLevel(player.bot, effect)}`,
        () => effectLevel(player.bot, effect) >= level, undefined, timeoutMs);
}

const GAME_CONFIG = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..', 'generated', 'local', 'run',
    'plugins', 'HomelandSecurity', 'game-config');

/**
 * Changes keys in one of the running server's config files and reloads. Returns the file as it
 * was, for `restoreConfig`. Only the server's copy is changed; the shipped file is not.
 */
export async function setConfig(server: Console, file: string, values: Record<string, string | number>): Promise<string> {
    const path = resolve(GAME_CONFIG, file);
    const original = readFileSync(path, 'utf8');
    let changed = original;
    for (const [key, value] of Object.entries(values)) {
        const line = new RegExp(`^${key}:.*$`, 'm');
        if (!line.test(changed)) throw new Error(`${file} has no key ${key}`);
        changed = changed.replace(line, `${key}: ${value}`);
    }
    writeFileSync(path, changed);
    await reload(server);
    return original;
}

/** Puts a config file back as it was, and reloads. */
export async function restoreConfig(server: Console, file: string, original: string): Promise<void> {
    writeFileSync(resolve(GAME_CONFIG, file), original);
    await reload(server);
}

async function reload(server: Console): Promise<void> {
    await server.execute('hs reload');
    await wait(1500);
}

export const HANDCUFFS = 'tool-configs/handcuffs-config.yml';
export const KILL_LIMIT = 'kill-limit-config.yml';

/** Waits for a chat line, and returns how many such lines there were by then. */
export async function linesLike(seen: Seen, pattern: RegExp, timeoutMs = 5000): Promise<string[]> {
    await chatLine(seen, pattern, timeoutMs);
    return seen.chat.filter(line => pattern.test(line));
}
