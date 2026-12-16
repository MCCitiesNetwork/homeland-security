import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { completions } from '../lib/commands.js';
import { follow, labels, open } from '../lib/files.js';
import { jail } from '../lib/jail.js';
import {
    OFFICER, bars, compassOf, compassSince, compassUntil, expected, place, pointOfYaw, restoreTrackingConfig,
    setTrackingConfig, toNether, trackFromFile, wantedPoints,
} from '../lib/tracking.js';
import { chatLine, dbUntil, dbValue, grant, leaksInDialog, leaksSeen, revoke, settle, until, wait, watch } from '../lib/world.js';

type Console = { execute(command: string): Promise<string> };

/**
 * Tracking a player. An officer starts a track from a player's file or their wanted points, and
 * their action bar then shows a compass: who they follow, which way the target was when last seen,
 * which way the officer faces, and how far. The target's position is read again only every
 * target-refresh-ticks. A target who sneaks, is invisible or is in another world breaks the
 * compass. A track ends by /hs track cancel, by Stop Tracking, or by a reload that switches
 * tracking off. A target who logs out holds it: it draws nothing until they are back.
 *
 * Nothing about tracking uses Directions: the compass is the action bar alone.
 *
 * Wanted points do not wear off with time. Nothing in the plugin lowers a wanted level on a clock;
 * a point leaves the record when the player is jailed, or when staff clear or void it.
 */

type Player = PlayerWrapper;

/** Makes a bot an officer who may open other players' files, and takes it away after the test. */
async function officer(server: Console, player: Player, cleanup: (fn: () => Promise<void>) => void): Promise<void> {
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => {
    player.chat('/hs track cancel');
    await revoke(server, player.username, ...OFFICER);
  });
}

test('an officer is offered Track on an online player\'s file, and somebody without the officer node is not', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, 'record.criminal.other');
  cleanup(() => revoke(server, player.username, 'record.criminal.other', 'officer'));
  const without = await open(player, `/hs player ${target.username}`);
  expect(without.title).toBe(`PLAYER ${target.username} » File`);
  expect(labels(without)).not.toContain('Track');

  await grant(server, player.username, 'officer');
  const file = await open(player, `/hs player ${target.username}`);
  expect(labels(file)).toContain('Track');
  expect(leaksInDialog(file)).toEqual([]);
});

test('nobody is offered Track on their own file or their own wanted points', async ({ player, server, cleanup }) => {
  await officer(server, player, cleanup);
  await server.execute(`hs admin wanted ${player.username} add 1 5 0 Own record ${player.username}`);
  cleanup(async () => { await server.execute(`hs admin wanted ${player.username} clear`); });
  const file = await open(player, `/hs player ${player.username}`);
  expect(labels(file).filter(label => /Track/.test(label))).toEqual([]);
  const points = await follow(player, file, 'Wanted Points');
  expect(labels(points).filter(label => /Track/.test(label))).toEqual([]);
});

test('the wanted points screen offers Track to an officer, and Stop tracking once they follow that player', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await server.execute(`hs admin wanted ${target.username} add 1 5 0 Pickpocketing ${target.username}`);
  cleanup(async () => { await server.execute(`hs admin wanted ${target.username} clear`); });

  const points = await wantedPoints(player, target.username);
  expect(labels(points)).toContain(`Track ${target.username}`);
  const confirm = await follow(player, points, `Track ${target.username}`);
  expect(confirm.title).toBe(`PLAYER ${target.username} » Track`);
  expect(confirm.body.join('\n')).toContain(`last known position of ${target.username}`);
  expect(labels(confirm)).toEqual(['Start Tracking']);
  expect(confirm.exit?.label).toBe('Cancel');
  const landed = await follow(player, confirm, 'Start Tracking');
  expect(landed.body[0]).toBe(`✔ Tracking ${target.username}.`);

  const again = await wantedPoints(player, target.username);
  expect(labels(again)).toContain(`Stop tracking ${target.username}`);
  expect(labels(again)).not.toContain(`Track ${target.username}`);
  expect([...leaksInDialog(points), ...leaksInDialog(confirm), ...leaksInDialog(landed), ...leaksInDialog(again)]).toEqual([]);
});

test('a track puts a compass on the officer\'s action bar that names the target, which way they are and how far', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  // Facing north, with the target 18 blocks to the east.
  await place(server, player, target, 180);
  const seen = watch(player.bot), theirs = watch(target.bot);
  const officerBars = bars(player.bot), targetBars = bars(target.bot);

  const landed = await trackFromFile(player, target.username);
  expect(landed.title).toBe(`PLAYER ${target.username} » File`);
  expect(landed.body[0]).toBe(`✔ Tracking ${target.username}.`);
  expect(labels(landed)).toContain('Stop Tracking');

  const want = await expected(server, player.username, target.username);
  const compass = await compassUntil(officerBars, 'a compass bar', () => true);
  expect(compass).toEqual({ target: target.username, heading: 'E', facing: pointOfYaw(180), distance: want.distance, vertical: '' });
  expect(want.heading).toBe('E');
  expect(compassOf(officerBars.at(-1))?.target).toBe(target.username);

  // The target is told nothing: no line in chat and no bar of their own.
  await wait(1000);
  expect(theirs.chat.filter(line => /track|compass|trail/i.test(line) || line.includes(player.username))).toEqual([]);
  expect(targetBars.filter(bar => /Tracking/.test(bar.text))).toEqual([]);
  // Nothing was handed to the officer: the compass is only the bar.
  expect(player.bot.inventory.items().map(item => item.name)).not.toContain('compass');
  expect([...leaksSeen(seen), ...leaksSeen(theirs)]).toEqual([]);
});

test('the compass follows a target who walks away, to where the server has them', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  const before = await compassUntil(officerBars, 'the first compass bar', () => true);

  // Walk the target back toward the officer for a second and a half.
  await target.bot.lookAt(player.bot.entity.position.offset(0, 1.6, 0), true);
  target.bot.setControlState('forward', true);
  await wait(1500);
  target.bot.setControlState('forward', false);
  await wait(300);
  const want = await expected(server, player.username, target.username);
  expect(want.distance).toBeLessThan(before.distance - 2);
  // The position is read every 40 ticks as shipped, so the bar catches up within two seconds.
  const after = await compassUntil(officerBars, `the compass at ${want.distance}m`, compass => Math.abs(compass.distance - want.distance) <= 1, 4000);
  expect(after.heading).toBe(want.heading);
});

test('the compass points at where the target was last seen, not where they are, until the next look', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  // Read the target's position only every eight seconds, so the stale lens is wide enough to see.
  const original = await setTrackingConfig(server, { 'target-refresh-ticks': '160' });
  cleanup(() => restoreTrackingConfig(server, original));
  const spots = await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  const first = await compassUntil(officerBars, 'the first compass bar', () => true);
  expect(first.heading).toBe('E');

  // Move the target to the officer's north, nine blocks away.
  await server.execute(`tp ${target.username} ${spots.officerAt.x + 0.5} 100 ${spots.officerAt.z - 8.5}`);
  const movedAt = Date.now();
  const moved = await expected(server, player.username, target.username);
  expect(moved.heading).toBe('N');
  await wait(3000);
  const stale = officerBars.filter(bar => bar.at >= movedAt && compassOf(bar)).map(bar => compassOf(bar)!);
  expect(stale.length).toBeGreaterThan(5);
  expect(stale.every(compass => compass.heading === 'E' && compass.distance === first.distance)).toBe(true);

  const caught = await compassUntil(officerBars, 'the compass after the next look', compass => compass.heading === 'N', 9000);
  expect(caught.distance).toBe(moved.distance);
});

test('an arrow shows while the target stands higher than the officer', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  const spots = await place(server, player, target, 0);
  const { x, z } = spots.targetAt;
  await server.execute(`fill ${x} 100 ${z} ${x} 104 ${z} minecraft:stone`);
  cleanup(async () => { await server.execute(`fill ${x} 100 ${z} ${x} 104 ${z} minecraft:air`); });
  await server.execute(`tp ${target.username} ${x + 0.5} 105 ${z + 0.5}`);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  const compass = await compassUntil(officerBars, 'a compass with an arrow up', c => /[▲△]/.test(c.vertical));
  expect(compass.target).toBe(target.username);
  expect(/[▼▽]/.test(compass.vertical)).toBe(false);
});

test('a target who sneaks breaks the compass, and standing up mends it', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a whole compass', (_, bar) => !bar.obfuscated);

  target.bot.setControlState('sneak', true);
  // The heading, the distance and the arrow are drawn obfuscated; the name and the officer's own facing are not.
  const broken = await compassUntil(officerBars, 'a broken compass', (_, bar) => bar.obfuscated);
  expect(broken.target).toBe(target.username);
  const last = [...officerBars].reverse().find(bar => bar.obfuscated)!;
  expect(last.hidden).not.toContain(target.username);
  // And what is hidden is not sent: the scrambling is the client's, so the real heading and
  // distance would be there for a modified client to read. Question marks go out in their place.
  expect(last.hidden).toMatch(/^\?+$/);

  target.bot.setControlState('sneak', false);
  await compassUntil(officerBars, 'the compass mended', (_, bar) => !bar.obfuscated);
});

test('an invisible target breaks the compass', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a whole compass', (_, bar) => !bar.obfuscated);

  await server.execute(`effect give ${target.username} minecraft:invisibility 30 0 true`);
  cleanup(async () => { await server.execute(`effect clear ${target.username}`); });
  await compassUntil(officerBars, 'a broken compass', (_, bar) => bar.obfuscated);
  await server.execute(`effect clear ${target.username}`);
  await compassUntil(officerBars, 'the compass mended', (_, bar) => !bar.obfuscated);
});

test('a target in another world keeps the track but breaks the compass, and coming back mends it', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  const spots = await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a whole compass', (_, bar) => !bar.obfuscated);

  await toNether(server, target.username);
  await compassUntil(officerBars, 'a broken compass', (_, bar) => bar.obfuscated, 6000);
  const file = await open(player, `/hs player ${target.username}`);
  expect(labels(file)).toContain('Stop Tracking');

  await server.execute(`execute in minecraft:overworld run tp ${target.username} ${spots.target}`);
  const mended = await compassUntil(officerBars, 'the compass mended', (_, bar) => !bar.obfuscated, 6000);
  expect(mended.heading).toBe('E');
});

test('an officer in another world keeps the track, with the compass broken', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  const spots = await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a whole compass', (_, bar) => !bar.obfuscated);

  await toNether(server, player.username);
  cleanup(async () => { await server.execute(`execute in minecraft:overworld run tp ${player.username} ${spots.officer}`); });
  await compassUntil(officerBars, 'a broken compass', (_, bar) => bar.obfuscated, 6000);
  await server.execute(`execute in minecraft:overworld run tp ${player.username} ${spots.officer}`);
  await compassUntil(officerBars, 'the compass mended', (_, bar) => !bar.obfuscated, 6000);
});

test('/hs track cancel ends the track, clears the bar and says so, and a second cancel says there is none', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const seen = watch(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  player.chat('/hs track cancel');
  await chatLine(seen, /Track cancelled\. The compass has been put away\./);
  const cancelledAt = Date.now();
  await until('an empty bar', () => officerBars.some(bar => bar.at >= cancelledAt - 500 && bar.text === ''));
  await wait(1500);
  expect(compassSince(officerBars, cancelledAt + 200)).toBeUndefined();

  player.chat('/hs track cancel');
  await chatLine(seen, /You aren't tracking anyone\./);
  const file = await open(player, `/hs player ${target.username}`);
  expect(labels(file)).toContain('Track');
  expect(leaksSeen(seen)).toEqual([]);
});

test('/hs track off, the old spelling, ends the track as cancel does', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const seen = watch(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  player.chat('/hs track off');
  await chatLine(seen, /Track cancelled\./);
  const offAt = Date.now();
  await wait(1500);
  expect(compassSince(officerBars, offAt + 300)).toBeUndefined();
  player.chat('/hs track off');
  await chatLine(seen, /You aren't tracking anyone\./);
});

test('Stop Tracking on the file ends the track, and the button goes back to Track', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const file = await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  const confirm = await follow(player, file, 'Stop Tracking');
  expect(confirm.title).toBe(`PLAYER ${target.username} » Stop Tracking`);
  expect(confirm.body.join('\n')).toContain(`Your compass stops pointing at ${target.username}.`);
  const landed = await follow(player, confirm, 'Stop Tracking');
  const stoppedAt = Date.now();
  expect(landed.body[0]).toBe(`✔ Stopped tracking ${target.username}.`);
  expect(labels(landed)).toContain('Track');
  expect(labels(landed)).not.toContain('Stop Tracking');
  await wait(1500);
  expect(compassSince(officerBars, stoppedAt + 300)).toBeUndefined();
  expect([...leaksInDialog(confirm), ...leaksInDialog(landed)]).toEqual([]);
});

test('a target who logs out holds the track: the bar clears, the officer is told once, and cancel still ends it', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const seen = watch(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  const name = target.username;
  target.bot.quit();
  await chatLine(seen, new RegExp(`${name} logged off\\. Your compass waits, and picks up their trail when they're back\\.`));
  const goneAt = Date.now();
  await wait(1500);
  expect(compassSince(officerBars, goneAt + 300)).toBeUndefined();
  player.chat('/hs track cancel');
  await chatLine(seen, /Track cancelled\./);
  expect(seen.chat.filter(line => line.includes('logged off')).length).toBe(1);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a reload that switches tracking off ends a track held for a target who logged out, and says so', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const seen = watch(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  const name = target.username;
  target.bot.quit();
  await chatLine(seen, new RegExp(`${name} logged off\\. Your compass waits`));
  const original = await setTrackingConfig(server, { 'actionbar-minimessage': "''" });
  cleanup(() => restoreTrackingConfig(server, original));
  await chatLine(seen, new RegExp(`Tracking was switched off\\. You are no longer tracking ${name}\\.`));
  player.chat('/hs track cancel');
  await chatLine(seen, /You aren't tracking anyone\./);
  expect(seen.chat.filter(line => line.includes('Tracking was switched off')).length).toBe(1);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a target who goes offline while the confirmation is open is not tracked, and the file says why', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  const name = target.username;
  const confirm = await follow(player, await open(player, `/hs player ${name}`), 'Track');
  target.bot.quit();
  await wait(1500);
  const landed = await follow(player, confirm, 'Start Tracking');
  expect(landed.body[0]).toBe(`✘ ${name} is offline and cannot be tracked.`);
  expect(labels(landed)).not.toContain('Track');
  expect(labels(landed)).not.toContain('Stop Tracking');
  const seen = watch(player.bot);
  player.chat('/hs track cancel');
  await chatLine(seen, /You aren't tracking anyone\./);
});

test('a player with no wanted points can be tracked', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  const file = await open(player, `/hs player ${target.username}`);
  expect(file.body.join('\n')).toContain('Wanted level: 0');
  const landed = await follow(player, await follow(player, file, 'Track'), 'Start Tracking');
  expect(landed.body[0]).toBe(`✔ Tracking ${target.username}.`);
  expect((await compassUntil(officerBars, 'a compass bar', () => true)).target).toBe(target.username);
});

test('a track goes on after the target\'s wanted points are cleared', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  await server.execute(`hs admin wanted ${target.username} add 2 5 0 Theft ${target.username}`);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  await server.execute(`hs admin wanted ${target.username} clear`);
  await dbUntil('the cleared level', `SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${target.bot.player.uuid}'`, rows => rows[0]?.[0] === '0');
  await wait(1000);
  expect((await compassUntil(officerBars, 'the compass still there', () => true)).target).toBe(target.username);
});

test('a track goes on after the target is jailed, and points at the jail', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  const staff = await createPlayer();
  await staff.makeOp();
  await officer(server, player, cleanup);
  await place(server, player, target, 0);
  await server.execute(`hs admin wanted ${target.username} add 1 5 0 Jailed while tracked ${target.username}`);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a compass bar', () => true);

  await jail(staff, target, '10m', `Tracked into jail ${target.username}`);
  cleanup(async () => { await server.execute(`hs admin release ${target.username}`); });
  const want = await expected(server, player.username, target.username);
  const compass = await compassUntil(officerBars, 'the compass pointing at the jail', c => Math.abs(c.distance - want.distance) <= 1, 5000);
  expect(compass.target).toBe(target.username);
  expect(compass.heading).toBe(want.heading);
});

test('two officers can track one player, and one stopping leaves the other\'s track', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  const second = await createPlayer();
  await officer(server, player, cleanup);
  await officer(server, second, cleanup);
  await place(server, player, target, 0);
  await server.execute(`tp ${second.username} ${player.username}`);
  const firstBars = bars(player.bot), secondBars = bars(second.bot);
  await trackFromFile(player, target.username);
  await trackFromFile(second, target.username);
  await compassUntil(firstBars, 'the first officer\'s compass', c => c.target === target.username);
  await compassUntil(secondBars, 'the second officer\'s compass', c => c.target === target.username);

  const seen = watch(player.bot);
  player.chat('/hs track cancel');
  await chatLine(seen, /Track cancelled/);
  const stoppedAt = Date.now();
  await wait(1500);
  expect(compassSince(firstBars, stoppedAt + 300)).toBeUndefined();
  expect(compassOf(compassSince(secondBars, stoppedAt + 300))?.target).toBe(target.username);
});

test('tracking another player replaces the first track', async ({ player, server, createPlayer, cleanup }) => {
  const first = await createPlayer();
  const other = await createPlayer();
  await officer(server, player, cleanup);
  await place(server, player, first, 0);
  await server.execute(`tp ${other.username} ${player.username}`);
  const officerBars = bars(player.bot);
  await trackFromFile(player, first.username);
  await compassUntil(officerBars, 'the first compass', c => c.target === first.username);

  const confirm = await follow(player, await open(player, `/hs player ${other.username}`), 'Track');
  expect(confirm.body.join('\n')).toContain('It replaces any track you have now.');
  await follow(player, confirm, 'Start Tracking');
  const switchedAt = Date.now();
  await compassUntil(officerBars, 'the second compass', c => c.target === other.username);
  await wait(1000);
  expect(officerBars.filter(bar => bar.at >= switchedAt + 500 && compassOf(bar)?.target === first.username)).toEqual([]);
  const firstFile = await open(player, `/hs player ${first.username}`);
  expect(labels(firstFile)).toContain('Track');
  expect(labels(firstFile)).not.toContain('Stop Tracking');
});

test('/hs track completes to cancel and off for an officer, and is not offered to anybody else', async ({ player, server, createPlayer, cleanup }) => {
  const plain = await createPlayer();
  await officer(server, player, cleanup);
  expect(await completions(player.bot, '/hs track ')).toEqual(['cancel', 'off']);
  expect(await completions(player.bot, '/hs ')).toContain('track');
  expect(await completions(plain.bot, '/hs track ')).toEqual([]);
  expect(await completions(plain.bot, '/hs ')).not.toContain('track');

  const seen = watch(plain.bot);
  plain.chat('/hs track cancel');
  await chatLine(seen, /Unknown or incomplete command|Incorrect argument/);
  expect(seen.chat.filter(line => /Track cancelled|aren't tracking/.test(line))).toEqual([]);
});

test('/hs track takes no player name', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await officer(server, player, cleanup);
  const seen = watch(player.bot);
  player.chat(`/hs track ${target.username}`);
  await chatLine(seen, /Unknown or incomplete command|Incorrect argument/);
  await settle();
  expect(seen.chat.filter(line => /Tracking|Track cancelled/.test(line))).toEqual([]);
});

test('a wanted point does not wear off with time', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const seen = watch(crook.bot);
  const reason = `Lingering ${crook.username}`;
  await server.execute(`hs admin wanted ${crook.username} add 2 5 0 ${reason}`);
  const level = () => dbValue(`SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${crook.bot.player.uuid}'`);
  await dbUntil('the stored level', `SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${crook.bot.player.uuid}'`, rows => rows[0]?.[0] === '2');
  const filedAt = Number(dbValue(`SELECT changedAtEpochMs FROM WantedLevelHistory WHERE reason = '${reason}'`));

  // Twenty seconds, and a reload between, change nothing: no clock lowers a wanted level.
  await wait(10000);
  await server.execute('hs reload');
  await wait(9000);
  expect(level()).toBe('2');
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${crook.bot.player.uuid}'`)).toBe('1');
  expect(Number(dbValue(`SELECT changedAtEpochMs FROM WantedLevelHistory WHERE reason = '${reason}'`))).toBe(filedAt);
  const file = await open(player, `/hs player ${crook.username}`);
  expect(file.body.join('\n')).toContain('Wanted level: 2');
  expect(seen.chat.filter(line => /wanted/i.test(line) && !/is now wanted/i.test(line))).toEqual([]);
  await server.execute(`hs admin wanted ${crook.username} clear`);
});

test('being jailed takes the wanted points off, and a point filed after starts again from one', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const uuid = crook.bot.player.uuid;
  await server.execute(`hs admin wanted ${crook.username} add 3 5 0 Before jail ${crook.username}`);
  await jail(player, crook, '10m', `Jailed to settle ${crook.username}`);
  await dbUntil('the settled level', `SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${uuid}'`, rows => rows[0]?.[0] === '0');
  await server.execute(`hs admin release ${crook.username}`);
  await wait(800);

  await server.execute(`hs admin wanted ${crook.username} add 1 5 0 After jail ${crook.username}`);
  await dbUntil('the new level', `SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${uuid}'`, rows => rows[0]?.[0] === '1');
  expect(dbValue(`SELECT CONCAT(previousWantedLevel, '>', newWantedLevel) FROM WantedLevelHistory WHERE reason = 'After jail ${crook.username}'`)).toBe('0>1');
  const file = await open(player, `/hs player ${crook.username}`);
  expect(file.body.join('\n')).toContain('Wanted level: 1 | Outstanding wanted points: 1');
  await server.execute(`hs admin wanted ${crook.username} clear`);
});
