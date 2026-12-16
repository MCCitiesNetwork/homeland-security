import type { Bot } from 'mineflayer';
import type { PlayerWrapper } from '@plugwright/runner';
import { deathOf, entityOf } from './combat.js';

export { deathOf, startDuel } from './combat.js';
import { until, wait } from './world.js';

/**
 * Shooting and throwing as a player does: a bow drawn and let go, a crossbow loaded and fired, a
 * trident, a snowball, a potion. Each is aimed by working its flight out first, so a shot lands
 * where a test means it to, or passes beside somebody by as much as the test asks.
 */

type Console = { execute(command: string): Promise<unknown> };
type Player = PlayerWrapper;

/** How a thing flies once it leaves the hand, in blocks and ticks, as the server moves it. */
export interface Flight {
    /** Blocks a tick as it leaves. */
    speed: number;
    /** Taken off its upward speed each tick. */
    gravity: number;
    /** What its speed is multiplied by each tick. */
    drag: number;
    /** Degrees it is thrown above where the thrower looks. A splash potion is thrown 20 degrees high. */
    lift?: number;
}

/**
 * How fast a bow's arrow leaves after a draw of so many ticks: the server's own curve, three blocks
 * a tick at a full draw of twenty ticks or more.
 */
export function bowSpeed(drawTicks: number): number {
    const f = drawTicks / 20;
    return 3 * Math.min(1, (f * f + 2 * f) / 3);
}

export const ARROW = (speed = 3): Flight => ({ speed, gravity: 0.05, drag: 0.99 });
export const CROSSBOW_ARROW: Flight = { speed: 3.15, gravity: 0.05, drag: 0.99 };
export const CROSSBOW_FIREWORK: Flight = { speed: 1.6, gravity: 0, drag: 1 };
export const TRIDENT: Flight = { speed: 2.5, gravity: 0.05, drag: 0.99 };
export const SNOWBALL: Flight = { speed: 1.5, gravity: 0.03, drag: 0.99 };
export const SPLASH_POTION: Flight = { speed: 0.5, gravity: 0.05, drag: 0.99, lift: 20 };

type Point = { x: number; y: number; z: number };

/** Where a bot's eyes are, which is where a thing it shoots leaves from (a tenth of a block lower). */
function launchPoint(bot: Bot): Point {
    const p = bot.entity.position;
    return { x: p.x, y: p.y + 1.62 - 0.1, z: p.z };
}

/**
 * The height a thing launched at this pitch (radians, up is positive) reaches after flying
 * `distance` blocks flat, or null when it falls short.
 */
function heightAt(flight: Flight, pitch: number, distance: number): number | null {
    let vx = Math.cos(pitch) * flight.speed;
    let vy = Math.sin(pitch) * flight.speed;
    let x = 0, y = 0;
    for (let tick = 0; tick < 200; tick++) {
        const nx = x + vx, ny = y + vy;
        if (nx >= distance) return y + (ny - y) * (distance - x) / (nx - x);
        x = nx; y = ny;
        vx *= flight.drag; vy *= flight.drag;
        vy -= flight.gravity;
        if (y < -50) return null;
    }
    return null;
}

/** The flattest pitch, in radians, that carries a thing `distance` blocks flat to `rise` blocks above where it left. */
function pitchFor(flight: Flight, distance: number, rise: number): number {
    let low = -Math.PI / 2 + 0.01, high = Math.PI / 4;
    for (let i = 0; i < 60; i++) {
        const mid = (low + high) / 2;
        const h = heightAt(flight, mid, distance);
        if (h === null || h < rise) low = mid; else high = mid;
    }
    return (low + high) / 2;
}

/**
 * Turns a bot to send a thing on this flight through a point, and waits for the server to have
 * the new facing. Returns the pitch the thing leaves at, in radians.
 */
export async function aimThrough(shooter: Player, point: Point, flight: Flight): Promise<void> {
    const from = launchPoint(shooter.bot);
    const dx = point.x - from.x, dz = point.z - from.z;
    const flat = Math.hypot(dx, dz);
    const yaw = Math.atan2(-dx, -dz);
    const launch = pitchFor(flight, flat, point.y - from.y);
    const lift = (flight.lift ?? 0) * Math.PI / 180;
    await shooter.bot.look(yaw, Math.max(-Math.PI / 2, Math.min(Math.PI / 2, launch - lift)), true);
    // A tick or two for the facing to reach the server before anything is let go.
    await wait(150);
}

/** The middle of another player's body, moved by `offset` blocks. */
export async function bodyOf(shooter: Player, target: Player, offset: Point = { x: 0, y: 0, z: 0 }): Promise<Point> {
    const seen = await entityOf(shooter.bot, target);
    return { x: seen.position.x + offset.x, y: seen.position.y + 1.0 + offset.y, z: seen.position.z + offset.z };
}

/** Puts a bow (or any item) in a bot's main hand and gives it arrows to shoot. */
export async function armToShoot(server: Console, player: Player, item: string, ammo = 'minecraft:arrow', count = 16): Promise<void> {
    await server.execute(`clear ${player.username}`);
    await server.execute(`item replace entity ${player.username} weapon.mainhand with ${item} 1`);
    if (ammo) await server.execute(`give ${player.username} ${ammo} ${count}`);
    const name = item.replace(/^minecraft:/, '').split('[')[0];
    await until(`${player.username} holding ${name}`, () => player.bot.heldItem?.name === name);
    await wait(150);
}

/**
 * Draws the held bow at a point and lets go. A draw of 20 ticks or more is a full one. The aim is
 * worked out for the arrow the draw makes.
 */
export async function loose(archer: Player, at: Point, drawTicks = 22): Promise<void> {
    await aimThrough(archer, at, ARROW(bowSpeed(drawTicks)));
    archer.bot.activateItem();
    await wait(drawTicks * 50 + 60);
    archer.bot.deactivateItem();
    await wait(150);
}

/** Draws the held bow at another player's body and lets go. */
export async function shootAt(archer: Player, target: Player, drawTicks = 22, offset?: Point): Promise<void> {
    await loose(archer, await bodyOf(archer, target, offset), drawTicks);
}

/** Loads the held crossbow: holding use for its charge time, then letting go. */
export async function loadCrossbow(shooter: Player): Promise<void> {
    shooter.bot.activateItem();
    await wait(1400);
    shooter.bot.deactivateItem();
    await wait(250);
}

/** Fires a loaded crossbow at a point. */
export async function fireCrossbow(shooter: Player, at: Point, flight: Flight = CROSSBOW_ARROW): Promise<void> {
    await aimThrough(shooter, at, flight);
    shooter.bot.activateItem();
    await wait(100);
    shooter.bot.deactivateItem();
    await wait(150);
}

/** Throws the held trident at a point: held back for a second, then let go. */
export async function throwTrident(thrower: Player, at: Point): Promise<void> {
    await aimThrough(thrower, at, TRIDENT);
    thrower.bot.activateItem();
    await wait(800);
    thrower.bot.deactivateItem();
    await wait(150);
}

/** Throws the held snowball, egg or potion at a point. */
export async function throwAt(thrower: Player, at: Point, flight: Flight): Promise<void> {
    await aimThrough(thrower, at, flight);
    thrower.bot.activateItem();
    await wait(100);
    thrower.bot.deactivateItem();
    await wait(150);
}

/** Throws the held potion straight down at the thrower's own feet. */
export async function throwDown(thrower: Player): Promise<void> {
    await thrower.bot.look(thrower.bot.entity.yaw, -Math.PI / 2, true);
    await wait(150);
    thrower.bot.activateItem();
    await wait(100);
    thrower.bot.deactivateItem();
    await wait(150);
}

/** Waits until a bot's health has dropped below what it was, which is how a test knows a shot landed. */
export async function hurtBelow(player: Player, health: number, what: string, timeoutMs = 3000): Promise<number> {
    await until(`${what}: ${player.username} hurt below ${health}, at ${player.bot.health}`, () => player.bot.health < health, undefined, timeoutMs);
    return player.bot.health;
}

/** Stands a player at a spot on the floor, facing nowhere in particular. */
export async function stand(server: Console, name: string, x: number, z: number, y = 100): Promise<void> {
    await server.execute(`tp ${name} ${x + 0.5} ${y} ${z + 0.5}`);
}

let rowsTaken = 0;

/**
 * A row of the floor of its own for a ranged test, running along x: the shooter stands at
 * `shooterX`, and everything the test places goes on `z` or toward lower z. Rows three blocks
 * apart, two to a row, in the southmost quarter of the floor, which `freshSpot` never reaches. A shot
 * flies toward higher x, away from the bodies earlier tests left on the same row, and a shot made
 * to pass beside somebody passes on the side of the rows not used yet.
 */
export function row(): { z: number; shooterX: number } {
    // Thirty places in all; a run of every ranged spec together goes round again. They are in the
    // southmost quarter of the floor, which freshSpot leaves alone, so no other test's body or
    // fight is ever on a line of fire.
    const index = rowsTaken++ % 30;
    return { z: -132 - 3 * Math.floor(index / 2), shooterX: index % 2 === 0 ? -29 : -9 };
}

/** Whether stored item bytes name this item, such as `crossbow` or `tipped_arrow`. */
export const names = (bytes: string, item: string) => bytes.includes(`minecraft:${item}`);

/** Removes every arrow, trident and potion cloud left lying about, so the next test finds a clean floor. */
export async function sweep(server: Console): Promise<void> {
    for (const type of ['arrow', 'spectral_arrow', 'trident', 'area_effect_cloud', 'snowball', 'egg', 'item', 'firework_rocket']) {
        await server.execute(`kill @e[type=minecraft:${type}]`);
    }
}

/** Puts players in survival at points along a row, in the order given, as [name, x] pairs. */
export async function lineUp(server: Console, z: number, places: [string, number][]): Promise<void> {
    for (const [name, x] of places) {
        await server.execute(`gamemode survival ${name}`);
        await stand(server, name, x, z);
    }
    // Long enough for each bot to see the others where they now stand.
    await wait(900);
}

/**
 * Leaves a player with this much health, hurt by a cactus nobody put them on: the world as a
 * dealer, which the case never names. So one shot can be the one that kills them.
 */
export async function leaveAt(server: Console, player: Player, health: number): Promise<void> {
    await server.execute(`damage ${player.username} ${20 - health} minecraft:cactus`);
    await until(`${player.username} left at ${health}`, () => player.bot.health <= health);
    // Past the half second in which a further hit is shrugged off.
    await wait(700);
}

/** Puts the player every test is given out of every line of fire. */
export const aside = (server: Console, player: Player) => server.execute(`tp ${player.username} 14 100 -31`);

/** Shoots full draws at a target until they die, at most five times. */
export async function shootDead(archer: Player, victim: Player): Promise<void> {
    const dead = deathOf(victim, 15000);
    let gone = false;
    dead.then(() => { gone = true; }, () => undefined);
    for (let shot = 0; shot < 5 && !gone; shot++) {
        await shootAt(archer, victim);
        await wait(500);
    }
    await dead;
}
