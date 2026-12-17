import { test, expect } from '@plugwright/runner';
import { follow, labels, open } from '../lib/files.js';
import { at, carrying, inJail, jail, walk, walkPast } from '../lib/jail.js';
import { relog } from '../lib/session.js';
import { restoreConfig, setConfig } from '../lib/tools.js';
import { OFFICER, bars, compassUntil, place, trackFromFile } from '../lib/tracking.js';
import { corpseSeenBy, goToScene, reportedMurder } from '../lib/cases.js';
import { chatLine, db, dbUntil, dbValue, grant, leaksSeen, revoke, settle, until, uuidOf, wait, watch } from '../lib/world.js';

/**
 * What a player is left with after they log out and back in: a prisoner's cell and sentence, a
 * prisoner freed while away, a fugitive's flag, wanted points and settings, a body at a scene, an
 * officer's track.
 */

const remaining = (reason: string) => Number(dbValue(`SELECT remainingMs FROM JailHistory WHERE reason = '${reason}'`));

test('a prisoner who logs out and in is still in the jail, told the sentence has resumed, and has lost none of it while away', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await server.execute(`give ${crook.username} minecraft:diamond 3`);
  await until('the diamonds', () => carrying(crook.bot).length === 1);
  const reason = `Relog ${crook.username}`;
  await jail(player, crook, '10m', reason);

  const away = Date.now();
  const seen = await relog(server, crook, 6000);
  const stayed = remaining(reason);

  const line = await chatLine(seen, /Your sentence in e2ejail has resumed\./);
  const told = /(\d+)m (\d+)s left to serve/.exec(line);
  expect(told).not.toBeNull();
  const toldMs = (Number(told![1]) * 60 + Number(told![2])) * 1000;
  // The six seconds away were not served: what is left is what was left, less the moment they
  // have been back for.
  expect(toldMs).toBeLessThanOrEqual(stayed + 1000);
  expect(toldMs).toBeGreaterThan(stayed - 8000);
  expect(Date.now() - away).toBeGreaterThan(6000);
  expect(stayed).toBeLessThan(600000);
  expect(inJail(crook.bot)).toBe(true);
  expect(carrying(crook.bot)).toEqual([]);
  expect(dbValue(`SELECT status FROM JailInventory WHERE playerUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('HELD');
  await dbUntil('the sentence serving again', `SELECT serving FROM JailHistory WHERE reason = '${reason}'`, rows => rows[0][0] === '1');
  expect(db(`SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toEqual([['1']]);
  expect(leaksSeen(seen)).toEqual([]);

  // Still the same sentence: release hands the diamonds back whole.
  player.chat(`/hs admin release ${crook.username} Done`);
  await until('the diamonds back', () => carrying(crook.bot).join() === 'diamond x3', seen, 8000);
});

test('a prisoner who is let out by staff while away is put outside the jail and given their things on their return', async ({ player, server, createPlayer, cleanup }) => {
  // The shipped release point is a world this server does not have, so nobody is moved without one.
  const original = await setConfig(server, 'jailing-config.yml', { 'release-teleport-world': 'world', 'release-teleport-x': 40, 'release-teleport-y': 100, 'release-teleport-z': 40 });
  cleanup(() => restoreConfig(server, 'jailing-config.yml', original));
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await server.execute(`give ${crook.username} minecraft:emerald 5`);
  await until('the emeralds', () => carrying(crook.bot).length === 1);
  const reason = `Freed ${crook.username}`;
  await jail(player, crook, '10m', reason);
  const name = crook.username;

  crook.bot.quit();
  await dbUntil('the sentence paused', `SELECT serving FROM JailHistory WHERE reason = '${reason}'`, rows => rows[0][0] === '0');
  const staff = watch(player.bot);
  player.chat(`/hs admin release ${name} Cleared while away`);
  await chatLine(staff, /Released .* and waived/);
  const seen = await relog(server, crook, 500);

  await until('outside the jail', () => !inJail(crook.bot), seen, 8000);
  expect(Math.abs(at(crook.bot).x - 40.5)).toBeLessThan(2);
  await until('the emeralds back', () => carrying(crook.bot).join() === 'emerald x5', seen, 8000);
  expect(seen.chat.filter(line => /Escape blocked|has resumed/.test(line))).toEqual([]);
  expect(dbValue(`SELECT serving FROM JailHistory WHERE reason = '${reason}'`)).toBe('0');
  expect(leaksSeen(seen)).toEqual([]);
});

test('a killer whose case is voided while away is put outside the jail and given their things on their return', async ({ player, server, createPlayer, cleanup }) => {
  const original = await setConfig(server, 'jailing-config.yml', { 'release-teleport-world': 'world', 'release-teleport-x': 40, 'release-teleport-y': 100, 'release-teleport-z': 40 });
  cleanup(() => restoreConfig(server, 'jailing-config.yml', original));
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await goToScene(server, player.username, murder);
  await corpseSeenBy(player.bot, murder.spot);
  await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
  await dbUntil('the awarded point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');
  await server.execute(`clear ${killer.username}`);
  await server.execute(`give ${killer.username} minecraft:emerald 2`);
  await until('the emeralds', () => carrying(killer.bot).length === 1);
  const reason = `Voided away ${killer.username}`;
  await jail(player, killer, '30m', reason);
  const name = killer.username;

  killer.bot.quit();
  await dbUntil('the sentence paused', `SELECT serving FROM JailHistory WHERE reason = '${reason}'`, rows => rows[0][0] === '0');
  const form = await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Void case');
  const after = await follow(player, form, 'Void case', { void_reason: `Wrong person ${name}` });
  expect(after.body[0]).toBe(`✔ Voided case #${murder.reference}. It took 1 wanted point off 1 player and released 1 of them.`);
  await dbUntil('the jailing erased', `SELECT COUNT(*) FROM JailHistory WHERE reason = '${reason}'`, rows => rows[0][0] === '0');
  const seen = await relog(server, killer, 500);

  await until('outside the jail', () => !inJail(killer.bot), seen, 8000);
  expect(Math.abs(at(killer.bot).x - 40.5)).toBeLessThan(2);
  await until('the emeralds back', () => carrying(killer.bot).join() === 'emerald x2', seen, 8000);
  // Told through a PlayerNotifications inbox or EssentialsX mail, and this server has neither, so
  // it says nothing in chat (jail.released-erased in messages.yml).
  await wait(1000);
  expect(seen.chat.filter(line => /free to go/.test(line))).toEqual([]);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a fugitive who logs out and in is still a fugitive, is not put back in the jail, and is not served time', async ({ player, server, createPlayer, cleanup }) => {
  const original = await setConfig(server, 'jailing-config.yml', { 'fugitive-grace-seconds': 4 });
  cleanup(() => restoreConfig(server, 'jailing-config.yml', original));
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  const reason = `Fugitive ${crook.username}`;
  await jail(player, crook, '10m', reason);
  const id = uuidOf(crook.bot);

  await walk(crook.bot, 20, 0, 1600);
  await walkPast(server, crook.bot, crook.username, 31.2, true);
  await dbUntil('the fugitive flag', `SELECT isFugitive FROM FugitiveStatus WHERE playerUniqueIdentifier = '${id}'`, rows => rows[0]?.[0] === '1', 15000);
  const heldAt = remaining(reason);

  const seen = await relog(server, crook, 1500);
  await settle();

  expect(dbValue(`SELECT isFugitive FROM FugitiveStatus WHERE playerUniqueIdentifier = '${id}'`)).toBe('1');
  expect(inJail(crook.bot)).toBe(false);
  expect(at(crook.bot).y).toBeGreaterThan(99.5);
  expect(seen.chat.filter(line => /has resumed/.test(line))).toEqual([]);
  expect(dbValue(`SELECT serving FROM JailHistory WHERE reason = '${reason}'`)).toBe('0');
  expect(remaining(reason)).toBe(heldAt);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a player with wanted points and consent set sees the same status and the same record after logging out and in', async ({ player, server }) => {
  const reason = `Relog points ${player.username}`;
  await server.execute(`hs admin wanted ${player.username} add 2 20 300 ${reason}`);
  const seen = watch(player.bot);
  player.chat('/hs consent on');
  await chatLine(seen, /Consent on\./);
  await dbUntil('the stored consent', `SELECT consentToKills FROM PlayerSettings WHERE playerUniqueIdentifier = '${uuidOf(player.bot)}'`, rows => rows[0]?.[0] === '1');
  await dbUntil('the charge', `SELECT newWantedLevel FROM WantedLevelHistory WHERE reason = '${reason}'`, rows => rows.length === 1);
  const levelsBefore = db(`SELECT previousWantedLevel, newWantedLevel FROM WantedLevelHistory WHERE reason = '${reason}'`);
  const statusBefore = await open(player, '/hs me');
  expect(statusBefore.body.join('\n')).toContain('Wanted level: 2');
  expect(labels(statusBefore)).toContain('Consent to being killed: On');
  const pointsBefore = labels(await follow(player, statusBefore, 'Wanted Points'));
  seen.stop();

  await relog(server, player);
  const statusAfter = await open(player, '/hs me');

  expect(statusAfter.body).toEqual(statusBefore.body);
  expect(labels(statusAfter)).toEqual(labels(statusBefore));
  expect(labels(await follow(player, statusAfter, 'Wanted Points'))).toEqual(pointsBefore);
  expect(db(`SELECT previousWantedLevel, newWantedLevel FROM WantedLevelHistory WHERE reason = '${reason}'`)).toEqual(levelsBefore);
  await server.execute(`hs admin wanted ${player.username} clear`);
});

test('an officer following a suspect who logs out and in is told they left and that they are back, and the compass picks the trail up again', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => { player.chat('/hs track cancel'); await revoke(server, player.username, ...OFFICER); });
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const seen = watch(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  const name = target.username;
  await relog(server, target, 1000);
  await chatLine(seen, new RegExp(`${name} logged off\\. Your compass waits`));
  await chatLine(seen, new RegExp(`${name} is back online\\. Your compass has their trail again\\.`));
  await compassUntil(officerBars, 'the compass again', () => true);
  player.chat('/hs track cancel');
  await chatLine(seen, /Track cancelled\./);
  expect(seen.chat.filter(line => line.includes('logged off')).length).toBe(1);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a body at a scene is still there, once, for a detective who logs out and in, and the case is not opened again', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim, [5, 100]);
  await player.makeOp();
  await wait(400);
  await goToScene(server, player.username, murder);
  await corpseSeenBy(player.bot, murder.spot);

  const seen = await relog(server, player);
  await goToScene(server, player.username, murder);
  await corpseSeenBy(player.bot, murder.spot);
  await wait(1000);

  const [x, , z] = murder.spot.split(' ').map(Number);
  const bodies = Object.values(player.bot.entities)
    .filter(entity => entity.name === 'mannequin' && Math.hypot(entity.position.x - (x + 0.5), entity.position.z - (z + 0.5)) < 1.2);
  expect(bodies.length).toBe(1);
  expect(dbValue(`SELECT COUNT(*) FROM Investigation WHERE titlePlainText LIKE '${victim.username} %'`)).toBe('1');
  expect(leaksSeen(seen)).toEqual([]);
});
