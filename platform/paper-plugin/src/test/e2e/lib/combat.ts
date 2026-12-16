import type { Bot } from 'mineflayer';
import type { Entity } from 'prismarine-entity';
import type { PlayerWrapper } from '@plugwright/runner';
import pathfinderPackage from 'mineflayer-pathfinder';
import pvpPackage from 'mineflayer-pvp';
import { chatLine, until, wait, type Seen } from './world.js';

const { pathfinder, Movements, goals } = pathfinderPackage;
const { plugin: pvp } = pvpPackage;

type Console = { execute(command: string): Promise<unknown> };
type Player = PlayerWrapper;

/**
 * Fighting as a player does: an item in hand, a swing, a shot. The server works a real swing out
 * itself - the attack cooldown, a critical hit, sweeping, enchantments, knockback - where /damage
 * only applies a number. Use these when a test is about the blow, and `hit` when it is about who
 * is blamed.
 */

/** A player's account id, as the database stores it. */
export const idOf = (player: Player): string => player.bot.player.uuid;

/** Puts an item in a slot, such as `weapon.mainhand` or `armor.chest`, and waits for the bot to hold it. */
export async function give(server: Console, player: Player, item: string, slot = 'weapon.mainhand', count = 1): Promise<void> {
    await server.execute(`item replace entity ${player.username} ${slot} with ${item} ${count}`);
    if (slot === 'weapon.mainhand') {
        const name = item.replace(/^minecraft:/, '').split('[')[0];
        await until(`${player.username} holding ${name}`, () => player.bot.heldItem?.name === name);
    } else {
        await wait(150);
    }
}

/** How far apart where a bot sees another and where that other is may be, for the sight to count. */
const IN_SIGHT_BLOCKS = 1;

/**
 * The other player as this bot sees them, once it sees them where they are. A bot only sees who is
 * near and loaded. And it learns of a teleport a tick or more after the player teleported does: a
 * test that aimed at once aimed at where the victim had joined: the spawn, where every test's idle
 * `player` bot stands. A thrown trident missed the victim that way and hit that bot sixteen blocks on.
 */
export function entityOf(bot: Bot, other: Player): Promise<Entity> {
    return until(`${bot.username} seeing ${other.username} where they are`, () => {
        const seen = bot.players[other.username]?.entity;
        const actual = other.bot.entity?.position;
        return seen && actual && seen.position.distanceTo(actual) <= IN_SIGHT_BLOCKS ? seen : undefined;
    });
}

/** Turns to look at another player's chest. */
export async function face(attacker: Player, victim: Player): Promise<Entity> {
    const target = await entityOf(attacker.bot, victim);
    await attacker.bot.lookAt(target.position.offset(0, 1.2, 0), true);
    return target;
}

/**
 * One swing at another player with whatever is in hand. The attacker must be within three blocks.
 * A swing sooner than the item's cooldown lands for less, as it does for a person: `rested` waits
 * it out first.
 */
export async function swing(attacker: Player, victim: Player): Promise<void> {
    const target = await face(attacker, victim);
    attacker.bot.attack(target);
    await wait(120);
}

/** Long enough for any weapon's attack cooldown to run out, and for the last hit's invulnerability to end. */
export const rested = () => wait(1300);

/**
 * Draws a bow at another player and lets go. `drawMs` of 1100 is a full draw. `aim` moves the
 * point aimed at, in blocks, so a shot can be made to pass beside somebody.
 */
export async function shoot(archer: Player, victim: Player, drawMs = 1100, aim = { x: 0, y: 0, z: 0 }): Promise<void> {
    const target = await entityOf(archer.bot, victim);
    const from = archer.bot.entity.position;
    const flat = Math.hypot(target.position.x - from.x, target.position.z - from.z);
    // An arrow drops: aim a little above the chest, more the further away.
    await archer.bot.lookAt(target.position.offset(aim.x, 1.3 + flat * 0.03 + aim.y, aim.z), true);
    archer.bot.activateItem();
    await wait(drawMs);
    archer.bot.deactivateItem();
    await wait(200);
}

/** Uses the held item once: throws a potion, a snowball, a wind charge or an ender pearl where the bot looks. */
export async function use(player: Player): Promise<void> {
    player.bot.activateItem();
    await wait(150);
    player.bot.deactivateItem();
}

/** Looks at a point. */
export const lookAt = (player: Player, x: number, y: number, z: number) =>
    player.bot.lookAt(player.bot.entity.position.offset(x - player.bot.entity.position.x, y - player.bot.entity.position.y, z - player.bot.entity.position.z), true);

/**
 * Loads the pathfinder and the pvp add-on into a bot. After this `bot.pvp.attack(entity)` chases a
 * target and swings on the cooldown until it dies or `bot.pvp.stop()`, and `walkTo` finds a way.
 */
export function fighter(player: Player): void {
    const bot = player.bot;
    if (bot.hasPlugin(pvp)) return;
    bot.loadPlugin(pathfinder);
    bot.loadPlugin(pvp);
    const movements = new Movements(bot);
    movements.canDig = false;
    movements.allow1by1towers = false;
    bot.pathfinder.setMovements(movements);
    bot.pvp.movements = movements;
}

/** Has one bot chase and fight another until `stop` or a death. */
export async function brawl(attacker: Player, victim: Player): Promise<void> {
    fighter(attacker);
    attacker.bot.pvp.attack(await entityOf(attacker.bot, victim));
}

/** Calls off a bot that is chasing somebody. */
export async function stop(player: Player): Promise<void> {
    if (player.bot.hasPlugin(pvp)) await player.bot.pvp.stop();
}

/** Walks to within `range` blocks of a point, around whatever is in the way. */
export async function walkTo(player: Player, x: number, y: number, z: number, range = 1): Promise<void> {
    fighter(player);
    await player.bot.pathfinder.goto(new goals.GoalNear(x, y, z, range));
}

export { attacksOf } from './attacks.js';
export type { StoredAttack } from './attacks.js';

/**
 * Resolves when a bot dies, however it dies. Ask before what kills them: the death can come on the
 * same tick. A bot respawns at once on this server, so its health says nothing a moment later.
 */
export function deathOf(player: Player, timeoutMs = 15000): Promise<void> {
    return new Promise((resolve, reject) => {
        const timer = setTimeout(() => { player.bot.removeListener('death', done); reject(new Error(`${player.username} did not die within ${timeoutMs}ms`)); }, timeoutMs);
        const done = () => { clearTimeout(timer); resolve(); };
        player.bot.once('death', done);
    });
}

/** Starts a duel between two players, each watched, and waits until both are told it has started. */
export async function startDuel(a: Player & { chat(message: string): void }, b: Player & { chat(message: string): void }, sa: Seen, sb: Seen): Promise<void> {
    a.chat(`/duel ${b.username}`);
    await chatLine(sb, /challenged you to a duel/);
    b.chat(`/duel accept ${a.username}`);
    await chatLine(sa, /Your duel with .* has started/);
    await chatLine(sb, /Your duel with .* has started/);
}
