import type { Bot } from 'mineflayer';
import type { PlayerWrapper } from '@plugwright/runner';
import { press } from './dialogs.js';
import { follow, open } from './files.js';
import { dbUntil, until, uuidOf, wait } from './world.js';

type Player = PlayerWrapper;

/** Where a bot is standing. */
export const at = (bot: Bot): { x: number; y: number; z: number } => ({ x: bot.entity.position.x, y: bot.entity.position.y, z: bot.entity.position.z });

/** Whether a bot is inside the test jail's region: e2ejail's bounds in build.gradle.kts, kept in step by hand. */
export const inJail = (bot: Bot): boolean => { const p = at(bot); return p.x >= 20 && p.x <= 31 && p.z >= 20 && p.z <= 31 && p.y >= 90; };

/** What a bot is carrying, as "diamond x3". */
export const carrying = (bot: Bot): string[] => bot.inventory.items().map(item => `${item.name} x${item.count}`);

/**
 * Staff jail an online player through the form, as an officer does: choose the jail, give a
 * reason and a time, send. Resolves once the jailing is stored. The reason has no default: a spec
 * finds its jailing by it, and a reason two specs share finds the other's.
 */
export async function jail(staff: Player, prisoner: Player, time: string, reason: string): Promise<void> {
    const form = await follow(staff, await open(staff, `/hs admin jail ${prisoner.username}`), 'e2ejail');
    await press(staff.bot, form.buttons.find(button => button.label === 'Send to jail')!, { jailing_reason: reason, jail_time: time });
    await until(`${prisoner.username} in the jail`, () => inJail(prisoner.bot), undefined, 8000);
    await dbUntil('the stored jailing', `SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND reason = '${reason}' AND serving = 1 AND criminalUniqueIdentifier = '${uuidOf(prisoner.bot)}'`, rows => rows[0][0] === '1');
    await wait(300);
}

/** Walks a bot in a straight line for a while. A bot's physics are its own, as a player's are. */
export async function walk(bot: Bot, dx: number, dz: number, ms: number): Promise<void> {
    await bot.lookAt(bot.entity.position.offset(dx, 1.6, dz), true);
    bot.setControlState('forward', true);
    await wait(ms);
    bot.setControlState('forward', false);
    await wait(300);
}

/** Where the server has a player, which is what the plugin reads. A bot's own idea of it can run ahead. */
export async function serverAt(server: { execute(command: string): Promise<unknown> }, name: string): Promise<{ x: number; y: number; z: number }> {
    const pos = /\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]/.exec(String(await server.execute(`data get entity ${name} Pos`)));
    if (!pos) throw new Error(`the server did not say where ${name} is`);
    return { x: Number(pos[1]), y: Number(pos[2]), z: Number(pos[3]) };
}

/**
 * Has a bot look at the block one east of the one under its feet, until the server has it looking
 * there. A command that acts on what the player looks at reads the server's idea of it, and late in
 * a full run a look can reach the server after the command does.
 */
export async function lookAtBlockToEast(server: { execute(command: string): Promise<unknown> }, bot: Bot, name: string): Promise<void> {
    for (let attempt = 0; attempt < 20; attempt++) {
        await bot.lookAt(bot.entity.position.offset(1, -1, 0), true);
        await wait(150);
        const facing = /\[(-?[\d.]+)f, (-?[\d.]+)f\]/.exec(String(await server.execute(`data get entity ${name} Rotation`)));
        // East is a yaw of -90 (or 270), and the block is steeply below.
        if (facing && Math.abs(((Number(facing[1]) % 360) + 360) % 360 - 270) < 15 && Number(facing[2]) > 40) return;
    }
    throw new Error(`the server never had ${name} looking at the block to their east`);
}

/**
 * Walks a bot east or west until the server has it past a line. Late in a full run a walk can fall
 * short on the server while the bot believes it arrived, and the plugin then sees nobody leave.
 */
export async function walkPast(server: { execute(command: string): Promise<unknown> }, bot: Bot, name: string, x: number, eastward: boolean): Promise<void> {
    for (let tries = 0; tries < 6; tries++) {
        const at = await serverAt(server, name);
        if (eastward ? at.x > x : at.x < x) return;
        await walk(bot, eastward ? 20 : -20, 0, 500);
    }
    throw new Error(`${name} never got ${eastward ? 'east' : 'west'} of x=${x} on the server`);
}
