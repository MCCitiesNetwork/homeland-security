import { writeFileSync, readFileSync } from 'node:fs';
import type { PlayerWrapper } from '@plugwright/runner';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { brawl, entityOf, give, idOf, rested, stop, swing } from './combat.js';
import { referenceOf } from './cases.js';
import { attacksOfCase } from './attacks.js';
import type { StoredAttack } from './attacks.js';
import { casesInFile } from './files.js';

export { startDuel } from './combat.js';
export { referenceOf } from './cases.js';
import { chatLine, db, dbUntil, dbValue, Seen, spotWithRoom, until, wait } from './world.js';

/**
 * Fights between more than two players: who is in them, who is told what, who is blamed.
 */

type Console = { execute(command: string): Promise<string> };
type Player = PlayerWrapper;

/**
 * A spot well away from the floor's edges. A brawl moves its players about, and one knocked off the
 * floor falls out of the world and dies of something no test meant.
 */
export function innerSpot(): string {
    return spotWithRoom(8);
}

/** A point on the floor at least 28 blocks from a spot: further than a fight notice reaches (25). */
export function farFrom(spot: string): string {
    const [x, y, z] = spot.split(' ').map(Number);
    const dx = x <= -5 ? 20 : -20;
    const dz = z <= -5 ? 20 : -20;
    return `${x + dx} ${y} ${z + dz}`;
}

/** Somewhere off the main floor where nothing a test does is near enough to be told about. */
export const FAR_AWAY = '45 100 45';

/** A spot a few blocks along from another. */
export function besides(spot: string, dx: number, dz = 0): string {
    const [x, y, z] = spot.split(' ').map(Number);
    return `${x + dx} ${y} ${z + dz}`;
}

/**
 * One real swing, from close enough to land. A blow knocks its victim back, so after a few the two
 * are out of reach; the attacker is brought back beside them first, as a player would step in.
 */
export async function strikeInReach(server: Console, attacker: Player, victim: Player): Promise<void> {
    const them = await entityOf(attacker.bot, victim);
    if (attacker.bot.entity.position.distanceTo(them.position) > 2.2) {
        await server.execute(`tp ${attacker.username} ${victim.username}`);
        await wait(250);
    }
    await swing(attacker, victim);
}

/** Swings at a victim, resting between blows, until they die or `blows` is reached. Returns whether they died. */
export async function beatToDeath(server: Console, attacker: Player, victim: Player, blows = 8): Promise<boolean> {
    let died = false;
    const onDeath = () => { died = true; };
    victim.bot.once('death', onDeath);
    try {
        for (let blow = 0; blow < blows && !died; blow++) {
            await rested();
            if (died) break;
            await strikeInReach(server, attacker, victim);
        }
        if (!died) await wait(300);
        return died;
    } finally {
        victim.bot.removeListener('death', onDeath);
    }
}

/**
 * Has each bot chase and fight the one it is paired with until somebody dies, then calls them all
 * off at once. Two can die on the same moment, so it returns everyone who died.
 */
export async function freeBrawl(players: Player[], targets: [Player, Player][], timeoutMs = 25000): Promise<Player[]> {
    const dead: Player[] = [];
    const halt = () => {
        for (const p of players) {
            p.bot.pvp?.forceStop();
            p.bot.pathfinder?.setGoal(null);
            p.bot.clearControlStates();
        }
    };
    const listeners = players.map(p => {
        const onDeath = () => { dead.push(p); halt(); };
        p.bot.on('death', onDeath);
        return () => p.bot.removeListener('death', onDeath);
    });
    try {
        for (const [attacker, victim] of targets) await brawl(attacker, victim);
        await until('a death in the brawl', () => dead.length > 0, undefined, timeoutMs);
        halt();
        await wait(1000);
        return [...dead];
    } finally {
        listeners.forEach(remove => remove());
        for (const p of players) await stop(p);
    }
}

/** The cases about a victim's death, oldest first. */
export function casesOf(victim: string): { id: string; createdAt: number; selfDefence: boolean }[] {
    return db(`SELECT i.investigationUniqueIdentifier, i.createdAtEpochMs, m.isSelfDefence FROM Investigation i
               LEFT JOIN MurderInvestigation m ON m.investigationUniqueIdentifier = i.investigationUniqueIdentifier
               WHERE i.titlePlainText LIKE '${victim} %' ORDER BY i.createdAtEpochMs`)
        .map(row => ({ id: row[0], createdAt: Number(row[1]), selfDefence: row[2] === '1' }));
}

/** Waits for the case about a victim, the latest one, with its self-defence flag stored. */
export async function latestCase(victim: string, count = 1): Promise<{ id: string; createdAt: number; selfDefence: boolean }> {
    await until(`${count} case(s) about ${victim} with their murder row`,
        () => casesOf(victim).length === count && dbValue(`SELECT COUNT(*) FROM MurderInvestigation m JOIN Investigation i ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${victim} %'`) === String(count),
        undefined, 8000);
    return casesOf(victim)[count - 1];
}

/** Waits until a case's hits are stored: they are written off the main thread once it opens. */
export function hitsUntil(caseId: string, atLeast = 1): Promise<StoredAttack[]> {
    return until(`the hits of case ${caseId}`, () => {
        const hits = attacksOfCase(caseId);
        return hits.length >= atLeast ? hits : undefined;
    }, undefined, 8000);
}

/** The players a staff member's view of their files names as suspects in this victim's murder. */
export async function suspectsShown(staff: Player, victim: string, among: Player[]): Promise<Set<string>> {
    const named = new Set<string>();
    for (const p of among) {
        const cases = await casesInFile(staff, p.username);
        if (cases.some(line => line.startsWith(`${victim} Murder`) && line.endsWith('Suspect'))) named.add(p.username);
    }
    return named;
}

/** Reports a death from the victim's own chat, so the case can be worked. */
export async function report(victim: Player, seen: Seen): Promise<void> {
    await wait(700);
    victim.chat('/911');
    await chatLine(seen, /You reported .+'s corpse\. Detectives have been notified/);
}

/** Solves a case from the console and returns who got a wanted point for it, by account id. */
export async function solveAndCharge(server: Console, caseId: string): Promise<string[]> {
    await server.execute(`hs admin investigation status ${referenceOf(caseId)} SOLVED`);
    await dbUntil('the case solved', `SELECT status FROM Investigation WHERE investigationUniqueIdentifier = '${caseId}'`, rows => rows[0]?.[0] === 'SOLVED', 8000);
    await wait(2500);
    return db(`SELECT criminalUniqueIdentifier FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${caseId}' AND newWantedLevel > previousWantedLevel`).map(row => row[0]);
}

/** The lines of chat a player got that are about fights, duels or consent. */
export const fightLines = (seen: Seen) => seen.chat.filter(line => /fight|attack|step in|defend|duel|consent|wanted|killed/i.test(line));

/** How many lines matching this a player got. */
export const countOf = (seen: Seen, pattern: RegExp) => seen.chat.filter(line => pattern.test(line)).length;

/** Arms players with a sword each. */
export async function armWithSwords(server: Console, players: Player[], sword = 'minecraft:iron_sword'): Promise<void> {
    for (const p of players) await give(server, p, sword);
}

/** How many kills of one victim the kill limit holds against a killer. */
export const killsOf = (killer: Player, victim: Player) =>
    Number(dbValue(`SELECT COALESCE(SUM(killCount), 0) FROM PlayerKillPair WHERE killerUniqueIdentifier = '${idOf(killer)}' AND victimUniqueIdentifier = '${idOf(victim)}'`));

const DUEL_CONFIG = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..', 'generated', 'local', 'run',
    'plugins', 'HomelandSecurity', 'game-config', 'duel-config.yml');

/**
 * Sets how long a duel lasts on the test server, and reloads. Returns the file as it was, to put
 * back. Only the running server's copy is changed; the shipped file is not.
 */
export async function setDuelSeconds(server: Console, seconds: number, warningSeconds: number): Promise<string> {
    const original = readFileSync(DUEL_CONFIG, 'utf8');
    writeFileSync(DUEL_CONFIG, original
        .replace(/^duration-seconds:.*$/m, `duration-seconds: ${seconds}`)
        .replace(/^ending-warning-seconds:.*$/m, `ending-warning-seconds: ${warningSeconds}`));
    await server.execute('hs reload');
    await wait(1500);
    return original;
}

/** Puts the duel config back as it was, and reloads. */
export async function restoreDuelConfig(server: Console, original: string): Promise<void> {
    writeFileSync(DUEL_CONFIG, original);
    await server.execute('hs reload');
    await wait(1500);
}
