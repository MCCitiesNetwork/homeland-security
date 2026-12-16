import type { PlayerWrapper } from '@plugwright/runner';
import { face } from './combat.js';
import { hasRoom, until, wait } from './world.js';

type Console = { execute(command: string): Promise<unknown> };
type Player = PlayerWrapper;

/**
 * Melee as the server works it out: a swing on the cooldown or before it, a critical hit, a
 * sweep, a shield, a totem. Beside combat.ts, which has the swing itself.
 */

/**
 * Stands a player at an offset from a spot, in blocks, facing nowhere in particular. A spot is
 * "x y z" as `gather` returns it.
 */
export async function placeAt(server: Console, player: Player, spot: string, dx: number, dz: number, dy = 0): Promise<void> {
    const [x, y, z] = spot.split(' ').map(Number);
    // Off the floor a bot falls out of the test, and what was meant to hit it hits nothing. Which
    // spot a test gets depends on how many tests ran before it, so this fails wherever it would.
    if (!hasRoom(x + dx, z + dz, 0)) {
        throw new Error(`${x + dx} ${z + dz} is off the test floor: take the spot with spotWithRoom(${Math.ceil(Math.hypot(dx, dz)) + 1})`);
    }
    await server.execute(`tp ${player.username} ${x + dx} ${y + dy} ${z + dz}`);
}

/**
 * A critical hit: the attacker jumps and swings on the way down, which is what makes the server
 * deal half as much again. The swing lands only within three blocks.
 */
export async function criticalSwing(attacker: Player, victim: Player): Promise<void> {
    const bot = attacker.bot;
    const target = await face(attacker, victim);
    bot.setControlState('jump', true);
    await until(`${attacker.username} off the ground`, () => !bot.entity.onGround, undefined, 2000);
    bot.setControlState('jump', false);
    // Past the top of the jump: falling, which is what a critical hit needs.
    await until(`${attacker.username} falling`, () => bot.entity.velocity.y < -0.1, undefined, 2000);
    await bot.lookAt(target.position.offset(0, 1.2, 0), true);
    bot.attack(target);
    await until(`${attacker.username} landed`, () => bot.entity.onGround, undefined, 2000);
    await wait(100);
}

/** Raises a shield held in the off hand. It blocks once it has been up a quarter of a second. */
export async function raiseShield(player: Player): Promise<void> {
    player.bot.activateItem(true);
    await wait(600);
}

export function lowerShield(player: Player): void {
    player.bot.deactivateItem();
}

/** Where the server has a player, which is where the plugin reads them from. */
export async function serverPosition(server: Console, player: Player): Promise<{ x: number; y: number; z: number }> {
    const out = String(await server.execute(`data get entity ${player.username} Pos`));
    const [x, y, z] = [...out.matchAll(/(-?[\d.]+)d/g)].map(match => Number(match[1]));
    return { x, y, z };
}

/** Sets a player's most health, so a few real swings are a killing. Undone by `restoreMaxHealth`. */
export async function lowerMaxHealth(server: Console, player: Player, health: number): Promise<void> {
    await server.execute(`attribute ${player.username} minecraft:max_health base set ${health}`);
    await until(`${player.username} down to ${health} health`, () => player.bot.health <= health);
}

export async function restoreMaxHealth(server: Console, player: Player): Promise<void> {
    await server.execute(`attribute ${player.username} minecraft:max_health base set 20`);
}

/**
 * Whether the plugin holds a player in a fight, asked the way a player would: consent cannot be
 * changed in one. Leaves their consent as it was.
 */
export async function inAFight(player: Player): Promise<boolean> {
    const lines: string[] = [];
    const listener = (message: { toString(): string }): void => { lines.push(message.toString()); };
    player.bot.on('message', listener);
    player.chat('/hs consent on');
    const answer = await until(`${player.username}'s answer to consent`,
        () => lines.find(line => /You're in a fight|You have consented/.test(line)));
    player.bot.removeListener('message', listener);
    if (/You have consented/.test(answer)) {
        player.chat('/hs consent off');
        await wait(300);
        return false;
    }
    return true;
}
