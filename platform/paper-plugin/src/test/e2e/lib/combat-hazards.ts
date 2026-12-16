import type { Bot } from 'mineflayer';
import type { Block } from 'prismarine-block';
import type { Entity } from 'prismarine-entity';
import type { PlayerWrapper } from '@plugwright/runner';
import { attacksOf, storedAttacks } from './attacks.js';
import type { StoredAttack } from './attacks.js';

export { deathOf } from './combat.js';
import { entityOf } from './combat.js';
import { db, FLOOR, freshSpot, hasRoom, until, wait } from './world.js';

type Console = { execute(command: string): Promise<unknown> };
type Player = PlayerWrapper;

/** What the server sends when something is set moving, as Mineflayer hands it over. */
type VelocityPacket = { entityId: number; velocity: { x: number; y: number; z: number } };

/** The bots whose knockback is already put back, so a second call adds no second handler. */
const knockedBack = new WeakSet<Bot>();

/**
 * Hazards and indirect killings, made with the real thing: a ledge somebody is knocked off, lava,
 * TNT, a wolf. Everything built here is built at a test's own spot and taken down by `clear`, so
 * the next test finds a flat floor.
 */

/**
 * Lets a bot be knocked back. Since 1.21.9 the server sends a velocity as blocks a tick, packed,
 * and Mineflayer 4.39 still divides it by 8000 as it did the old fixed-point form, so a bot hit by
 * a sword moved a few thousandths of a block and stood on the ledge it should have flown off. This
 * runs after Mineflayer's own handler and puts the velocity the server sent back.
 */
export function feelsKnockback(...players: Player[]): void {
    for (const player of players) {
        const bot = player.bot;
        if (knockedBack.has(bot)) continue;
        knockedBack.add(bot);
        bot._client.on('entity_velocity', (packet: VelocityPacket) => {
            if (bot.entity && packet.entityId === bot.entity.id) {
                bot.entity.velocity.set(packet.velocity.x, packet.velocity.y, packet.velocity.z);
            }
        });
    }
}

/** A point on the floor, as numbers. */
export interface Spot { x: number; y: number; z: number }

/** A spot on the floor no test has used, as numbers. Standing height is y = 100. */
export function freshPoint(): Spot {
    const [x, y, z] = freshSpot().split(' ').map(Number);
    return { x, y, z };
}

/**
 * A fresh spot with four blocks of floor on every side of it, for a test that stands people
 * around it. The spots at the floor's own edges are passed over.
 */
export function roomyPoint(): Spot {
    for (;;) {
        const at = freshPoint();
        if (hasRoom(at.x, at.z, 4)) return at;
    }
}

/**
 * A fresh spot for a ledge somebody leaves eastward: twelve blocks of floor to its east to land on.
 * A ledge by the floor's east edge dropped them past the floor, where the fall kills nobody.
 */
export function ledgePoint(): Spot {
    for (;;) {
        const at = roomyPoint();
        if (at.x <= FLOOR.east - 12) return at;
    }
}

/** Teleports a player to stand in the middle of a block, facing along +x or -x. */
export async function standAt(server: Console, player: Player, x: number, y: number, z: number, yaw = 0): Promise<void> {
    await server.execute(`gamemode survival ${player.username}`);
    await server.execute(`tp ${player.username} ${x + 0.5} ${y} ${z + 0.5} ${yaw} 0`);
}

/**
 * Waits for a bot to be standing on something, as the bot sees it. A bot has no physics where it
 * has no chunk: teleported somewhere its client has not been sent yet, it hangs in the air and never
 * falls. So this waits for the block under its feet to arrive as well.
 */
export async function settled(player: Player): Promise<void> {
    const bot = player.bot;
    await until(`${player.username} standing on a block it can see`, () => {
        const under = bot.entity?.position && bot.blockAt(bot.entity.position.offset(0, -0.5, 0));
        return bot.entity?.onGround && under && under.name !== 'air';
    }, undefined, 6000);
    await wait(400);
}

/** Fills a box with a block. */
export const fill = (server: Console, x1: number, y1: number, z1: number, x2: number, y2: number, z2: number, block: string) =>
    server.execute(`fill ${x1} ${y1} ${z1} ${x2} ${y2} ${z2} ${block}`);

/**
 * Takes down whatever a test built around a spot: air above the floor, stone back in the floor
 * itself, and no fire or item left lying about.
 */
export async function clear(server: Console, at: Spot, radius = 4, top = 130): Promise<void> {
    await fill(server, at.x - radius, 100, at.z - radius, at.x + radius, top, at.z + radius, 'minecraft:air');
    await fill(server, at.x - radius, 99, at.z - radius, at.x + radius, 99, at.z + radius, 'minecraft:stone');
    await server.execute(`kill @e[type=minecraft:item,x=${at.x},y=100,z=${at.z},distance=..12]`);
}

/**
 * A ledge `height` blocks above the floor, two blocks long along x: the attacker's block at `at.x`,
 * the victim's at `at.x + 1`, with nothing past it. Returns the height a bot stands at on it.
 */
export async function ledge(server: Console, at: Spot, height: number): Promise<number> {
    const top = 99 + height;
    await fill(server, at.x - 1, top, at.z, at.x + 1, top, at.z, 'minecraft:stone');
    return top + 1;
}


/** The hits of a victim's case that a hazard dealt, with the hazard each one was. */
export function hazardHitsOf(victimName: string): StoredAttack[] {
    return attacksOf(victimName).filter(attack => attack.damageType === 'HAZARD');
}

/** The item clues a victim's case was given: what each is, and whose. */
export function evidenceOf(victimName: string): { key: string; namespace: string; name: string; owner: string }[] {
    return db(`SELECT c.keyName, c.namespace, c.name, c.ownerUuid FROM ItemClue c JOIN Investigation i ON i.investigationUniqueIdentifier = c.investigationUuid
               WHERE i.titlePlainText LIKE '${victimName} %'`).map(row => ({ key: row[0], namespace: row[1], name: row[2], owner: row[3] }));
}

/** A UUID as the int array NBT stores it in, for a pet's owner. */
export function uuidArray(uuid: string): string {
    const hex = uuid.replace(/-/g, '');
    const ints = [0, 8, 16, 24].map(i => {
        const value = parseInt(hex.slice(i, i + 8), 16);
        return value > 0x7fffffff ? value - 0x100000000 : value;
    });
    return `[I;${ints.join(',')}]`;
}

/** Summons a wolf tamed by a player, with a tag to find it by. */
export async function tamedWolf(server: Console, owner: Player, x: number, y: number, z: number, tag: string, extra = ''): Promise<void> {
    await server.execute(`summon minecraft:wolf ${x + 0.5} ${y} ${z + 0.5} {Owner:${uuidArray(owner.bot.player.uuid)},Tags:["${tag}"],PersistenceRequired:1b${extra}}`);
}

/** A stick with Knockback II: a hit for one point that sends somebody about eight blocks. */
export const KNOCKBACK_STICK = 'minecraft:stick[minecraft:enchantments={"minecraft:knockback":2}]';

/** Walks toward a point on the bot's own level for a while, then stops. */
export async function walkToward(player: Player, x: number, z: number, ms: number, sprint = false): Promise<void> {
    const bot = player.bot;
    await bot.lookAt(bot.entity.position.offset(x - bot.entity.position.x, 1.6, z - bot.entity.position.z), true);
    bot.setControlState('sprint', sprint);
    bot.setControlState('forward', true);
    await wait(ms);
    bot.clearControlStates();
}

/** Sets a player's health ceiling, so a hazard that deals a point at a time can kill inside a test. */
export const maxHealth = (server: Console, player: Player, points: number) =>
    server.execute(`attribute ${player.username} minecraft:max_health base set ${points}`);

/** Makes a player take no damage, for one who has to stand inside their own blast. */
export const unhurt = (server: Console, player: Player) =>
    server.execute(`effect give ${player.username} minecraft:resistance 30 4 true`);

/** The entity a bot sees nearest to a point, by its type. */
export function entityNamed(bot: Bot, name: string): Promise<Entity> {
    return until(`${bot.username} seeing a ${name}`, () => Object.values(bot.entities).find(entity => entity.name === name), undefined, 4000);
}

/** The block at a point, as the bot sees it, for `activateBlock`. */
export function blockAt(player: Player, x: number, y: number, z: number): Block {
    const position = player.bot.entity.position;
    const block = player.bot.blockAt(position.offset(x - position.x, y - position.y, z - position.z).floored());
    if (!block) throw new Error(`${player.username} has no block loaded at ${x} ${y} ${z}`);
    return block;
}

/** How many kills the kill limit holds against a killer for one victim. */
export function killsCounted(killer: Player, victim: Player): number {
    const rows = db(`SELECT killCount FROM PlayerKillPair WHERE killerUniqueIdentifier = '${killer.bot.player.uuid}' AND victimUniqueIdentifier = '${victim.bot.player.uuid}'`);
    return rows.length === 0 ? 0 : Number(rows[0][0]);
}

/**
 * The hits of the cases opened since a moment whose victim was on this player's side: their pet's
 * case, since a case about a pet is not titled after its owner.
 */
export function petCaseAttacks(owner: Player, sinceMs: number): StoredAttack[] {
    return storedAttacks(`i.createdAtEpochMs >= ${sinceMs} AND a.investigationUuid IN
                 (SELECT investigationUuid FROM Attack WHERE answeringVictimUuid = '${owner.bot.player.uuid}' AND victimUuid <> '${owner.bot.player.uuid}')`);
}

/** One player challenges another to a duel and the other accepts, as `/duel` does it. */
export async function duel(challenger: Player & { chat(message: string): void }, rival: Player & { chat(message: string): void }): Promise<void> {
    const { chatLine, watch } = await import('./world.js');
    const a = watch(challenger.bot), b = watch(rival.bot);
    challenger.chat(`/duel ${rival.username}`);
    await chatLine(b, /challenged you to a duel/);
    rival.chat(`/duel accept ${challenger.username}`);
    await chatLine(a, /Your duel with .* has started/);
    await chatLine(b, /Your duel with .* has started/);
    a.stop(); b.stop();
}

/**
 * One swing at another player, sent once the server knows which way the attacker faces. A swing
 * knocks its victim the way the attacker faces on the server, and Mineflayer sends a turn with the
 * next movement packet, a tick later, while `swing` in combat.ts sends the blow at once: the blow
 * then knocked the victim whichever way the attacker faced before it turned.
 */
export async function strikeFacing(attacker: Player, victim: Player): Promise<void> {
    const target = await entityOf(attacker.bot, victim);
    await attacker.bot.lookAt(target.position.offset(0, 1.2, 0), true);
    await wait(120);
    attacker.bot.attack(target);
    await wait(120);
}
