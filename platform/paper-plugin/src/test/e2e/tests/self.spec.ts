import { test, expect } from '@plugwright/runner';
import { createHash } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { reportedMurder } from '../lib/cases.js';
import { follow, labels, open } from '../lib/files.js';
import { at, inJail, jail } from '../lib/jail.js';
import { restoreConfig, setConfig } from '../lib/tools.js';
import { OFFICER, bars, compassUntil, place, trackFromFile } from '../lib/tracking.js';
import type { Seen } from '../lib/world.js';
import { casesAbout, chatLine, dbUntil, dbValue, gather, grant, hit, leaksInDialog, leaksSeen, revoke, settle, until, uuidOf, wait, watch } from '../lib/world.js';

/**
 * What a player sets for themselves, and what staff do to the server: settings, reload, a config
 * file somebody broke, the replay of a fight, and the tools.
 */

// Compiled specs run from dist/tests; the server's folder is beside the sources.
const RUN = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..', 'generated', 'local', 'run');
const CONFIGS = resolve(RUN, 'plugins', 'HomelandSecurity');
const sha = (file: string) => createHash('sha256').update(readFileSync(file)).digest('hex');

test('the settings screen saves what was ticked, says what changed, and shows it next time', async ({ player }) => {
  const settings = await open(player, '/hs settings');
  expect(settings.title).toBe(`SETTINGS » ${player.username}`);
  // Performance mode starts on: rendering less is the right guess for a new player.
  expect(settings.fields.map(f => [f.key, f.type, f.initial])).toEqual([['consent', 'minecraft:boolean', false], ['performance_mode', 'minecraft:boolean', true]]);

  const unchanged = await follow(player, settings, 'Save');
  expect(unchanged.body[0]).toBe('✔ Nothing changed.');

  const saved = await follow(player, unchanged, 'Save', { consent: true, performance_mode: false });
  expect(saved.body[0]).toMatch(/^✔ /);
  expect(saved.fields.map(f => f.initial)).toEqual([true, false]);
  await dbUntil('the stored settings', `SELECT performanceMode, consentToKills FROM PlayerSettings WHERE playerUniqueIdentifier = '${uuidOf(player.bot)}'`,
      rows => rows.length === 1 && rows[0][0] === '0' && rows[0][1] === '1');

  const again = await open(player, '/hs settings');
  expect(again.fields.map(f => f.initial)).toEqual([true, false]);
  expect([...leaksInDialog(saved), ...leaksInDialog(again)]).toEqual([]);
});

test('consent ticked on the settings screen is the same consent the command sets', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const seen = watch(player.bot);
  await follow(player, await open(player, '/hs settings'), 'Save', { consent: true, performance_mode: false });
  player.chat('/hs consent');
  await chatLine(seen, /Consent is on\./);

  await gather(server, [killer.username, player.username]);
  await hit(server, killer.username, player.username, 100);
  await settle();
  expect(casesAbout(player.username)).toBe(0);
});

test('My Status shows consent and switches it with one press', async ({ player }) => {
  const status = await open(player, '/hs me');
  expect(status.title).toBe(`MY STATUS » ${player.username}`);
  expect(status.body).toContain('Wanted level: 0');
  expect(labels(status)).toContain('Consent to being killed: Off');

  const on = await follow(player, status, 'Consent to being killed: Off');
  expect(labels(on)).toContain('Consent to being killed: On');
  const off = await follow(player, on, 'Consent to being killed: On');
  expect(labels(off)).toContain('Consent to being killed: Off');
  expect(leaksInDialog(on)).toEqual([]);
});

test('performance mode and the step action bar are switched by command and say so', async ({ player }) => {
  // The step action bar belongs to detectives; staff have it.
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  player.chat('/hs performance on');
  await chatLine(seen, /Performance mode on\./);
  player.chat('/hs performance off');
  await chatLine(seen, /Performance mode off\./);
  player.chat('/hs steps off');
  await chatLine(seen, /Step action bar off\./);
  player.chat('/hs steps on');
  await chatLine(seen, /Step action bar on\./);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a reload says it started and finished, and rewrites no file an operator owns', async ({ player }) => {
  await player.makeOp();
  await wait(400);
  const files = ['config.yml', 'messages.yml', 'game-config/jailing-config.yml', 'game-config/duel-config.yml', 'game-config/menu-config/dialog-style.yml'].map(name => resolve(CONFIGS, name));
  const before = files.map(sha);
  const seen = watch(player.bot);

  player.chat('/hs reload');
  await chatLine(seen, /Reloading configuration/);
  expect(await chatLine(seen, /Configuration reloaded\./, 15000)).toMatch(/\d+ clues? registered/);
  await wait(500);

  expect(files.map(sha)).toEqual(before);
  expect(leaksSeen(seen)).toEqual([]);
});

test('a config file that is not valid YAML fails the reload, keeps the settings in force, and is left as it is', async ({ player, createPlayer }) => {
  const rival = await createPlayer();
  await player.makeOp();
  await wait(400);
  const file = resolve(CONFIGS, 'game-config', 'duel-config.yml');
  const original = readFileSync(file, 'utf8');
  // A file that is fine, changed in the same reload: a failed reload takes none of it.
  const style = resolve(CONFIGS, 'game-config', 'menu-config', 'dialog-style.yml');
  const styleOriginal = readFileSync(style, 'utf8');
  const seen = watch(player.bot), r = watch(rival.bot);
  try {
    writeFileSync(style, styleOriginal.replace("close-label: 'Close'", "close-label: 'Shut'"));
    writeFileSync(file, original + '\nthis: [is not\n  valid: yaml\n');
    const broken = sha(file);

    player.chat('/hs reload');
    await chatLine(seen, /Reload failed because a config file couldn't be read\. Nothing changed/, 15000);
    expect(await chatLine(seen, /game-config\/duel-config\.yml: The file is not valid YAML/)).toContain('duel-config.yml');
    // Nothing was fixed for the operator, and nothing was reset to a default.
    expect(sha(file)).toBe(broken);

    // The duel settings from before the failed reload are still the ones in force.
    player.chat(`/duel ${rival.username}`);
    await chatLine(r, /challenged you to a duel/);
    expect((await open(player, '/hs me')).exit?.label).toBe('Close');
    // Mended, the same reload takes everything at once.
    writeFileSync(file, original);
    await reloaded(player, seen);
    expect((await open(player, '/hs me')).exit?.label).toBe('Shut');
  } finally {
    writeFileSync(file, original);
    writeFileSync(style, styleOriginal);
  }
  await reloaded(player, seen);
  expect((await open(player, '/hs me')).exit?.label).toBe('Close');
});

test('the config inspector shows a file\'s keys and values, and refuses a name it does not know', async ({ player }) => {
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  player.chat('/hs admin config Jailing');
  await chatLine(seen, /Config Jailing/);
  await chatLine(seen, /Syntax: OK/);
  await chatLine(seen, /fugitive-grace-seconds \[int\] 60/);
  player.chat('/hs admin config NoSuchConfig');
  await chatLine(seen, /Unknown config NoSuchConfig\. Tab completion lists them\./);
});

test('staff watch the replay of a fight, control it, and are put back where they stood', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim, [3, 4, 100]);
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${player.username} 10 100 10`);
  await wait(800);
  const stood = at(player.bot);
  const seen = watch(player.bot);

  player.chat(`/hs replay ${murder.reference}`);
  expect(await chatLine(seen, /Replay of case .* started/, 15000)).toContain(murder.reference);
  for (const [command, answer] of [['/hs replay pause', /Replay paused\./], ['/hs replay resume', /Replay resumed\./], ['/hs replay reverse', /Replay direction flipped\./], ['/hs replay speed 2', /Replay speed set to 2/]] as const) {
    player.chat(command);
    await chatLine(seen, answer);
  }
  player.chat('/hs replay stop');
  await chatLine(seen, /You left the replay\. You're back where you were\./);
  await until('back where they stood', () => Math.abs(at(player.bot).x - stood.x) < 1.5 && Math.abs(at(player.bot).z - stood.z) < 1.5, seen, 6000);

  player.chat('/hs replay stop');
  await chatLine(seen, /You aren't in a replay/);
  expect(dbValue(`SELECT COUNT(*) FROM ReplaySession WHERE viewerUniqueIdentifier = '${uuidOf(player.bot)}'`)).toBe('0');
  expect(leaksSeen(seen)).toEqual([]);
});

test('a player who had no part in a case cannot watch its replay', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  const seen = watch(player.bot);
  player.chat(`/hs replay ${murder.reference}`);
  await wait(2500);
  expect(seen.chat.filter(line => /Replay of case .* started/.test(line))).toEqual([]);
});

test('emergency reports are listed and read by reference, and an unknown reference is refused', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await hit(server, killer.username, victim.username, 100);
  await chatLine(v, /You were killed/);
  await wait(700);
  victim.chat('/911');
  const report = (await chatLine(v, /You reported .+'s corpse\. Detectives have been notified/)).match(/Your reference is #([0-9A-F]{4}-[0-9A-F]{4})/)![1];
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);

  player.chat('/hs emergency list');
  await chatLine(seen, /Emergency reports \(\d+\)/);
  await until('the report in the list', () => seen.chat.some(line => line.includes(report) && line.includes(victim.username)), seen);
  player.chat(`/hs emergency view ${report}`);
  expect(await chatLine(seen, /^POLICE » Report /)).toContain(report);
  await chatLine(seen, new RegExp(`Reported by: ${victim.username}`));
  player.chat('/hs emergency view F000-0000');
  await chatLine(seen, /No report matches F000-0000/);
  expect(leaksSeen(seen)).toEqual([]);
});

/**
 * A reload while things are running. Everything in force is read again at once, so what a player
 * has open, what is counting down and what is being followed must carry on, and the next thing
 * they do must use the new values.
 */

const STYLE = 'menu-config/dialog-style.yml';

const reloaded = async (staff: { chat(message: string): void }, seen: Seen) => {
  const before = seen.chat.filter(line => /Configuration reloaded\./.test(line)).length;
  staff.chat('/hs reload');
  await until('the reload to finish', () => seen.chat.filter(line => /Configuration reloaded\./.test(line)).length > before, seen, 15000);
};

test('a screen left open across a reload still works, and shows the new settings when it is drawn again', async ({ player, server, cleanup }) => {
  const original = await setConfig(server, STYLE, {});
  cleanup(() => restoreConfig(server, STYLE, original));
  const open1 = await open(player, '/hs settings');
  expect(open1.exit?.label).toBe('Close');

  await setConfig(server, STYLE, { 'close-label': "'Shut'" });
  const saved = await follow(player, open1, 'Save', { consent: true, performance_mode: false });

  expect(saved.body[0]).toMatch(/^✔ /);
  expect(saved.exit?.label).toBe('Shut');
  expect((await open(player, '/hs me')).exit?.label).toBe('Shut');
  await dbUntil('the stored settings', `SELECT consentToKills FROM PlayerSettings WHERE playerUniqueIdentifier = '${uuidOf(player.bot)}'`, rows => rows.length === 1 && rows[0][0] === '1');
});

test('a limit changed in a file and reloaded is the limit the next screen and a screen already open both enforce', async ({ player, server, createPlayer, cleanup }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await grant(server, player.username, 'wanted.create');
  cleanup(() => revoke(server, player.username, 'wanted.create'));
  const typed = { wanted_reason: `Limit ${crook.username}`, wanted_victim: victim.username, wanted_jail_time: '2h', wanted_fine: '0' };
  const alreadyOpen = await open(player, `/hs wanted create ${crook.username}`);

  const original = await setConfig(server, 'jailing-config.yml', { 'max-jail-time-hours': 1 });
  cleanup(() => restoreConfig(server, 'jailing-config.yml', original));

  const refusedHere = await follow(player, alreadyOpen, 'File Charges', typed);
  expect(refusedHere.body[0]).toBe('✘ Jail time: write 30m for minutes, 2h for hours or 1d for days, or 0 for none. Longest allowed: 1h.');
  const refusedNew = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', typed);
  expect(refusedNew.body[0]).toBe(refusedHere.body[0]);
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Limit ${crook.username}'`)).toBe('0');
});

test('a prisoner keeps serving through a reload, is still held in, and the sentence is neither reset nor ended', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const reason = `Reload ${crook.username}`;
  await jail(player, crook, '10m', reason);
  const c = watch(crook.bot), staff = watch(player.bot);
  const remaining = () => Number(dbValue(`SELECT remainingMs FROM JailHistory WHERE reason = '${reason}'`));
  const before = remaining();

  await reloaded(player, staff);
  await server.execute(`tp ${crook.username} 0 100 0`);
  // The jail rules read again are the jail rules: a prisoner is still put back.
  expect(await chatLine(c, /Escape blocked/)).toMatch(/left to serve/);
  await until('back in the jail', () => inJail(crook.bot), c);
  await dbUntil('the sentence still running', `SELECT serving FROM JailHistory WHERE reason = '${reason}'`, rows => rows[0][0] === '1' && remaining() < before);

  expect(remaining()).toBeLessThan(before);
  expect(remaining()).toBeGreaterThan(before - 60000);
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('1');
  expect(c.chat.filter(line => /released|resumed|You have been jailed/i.test(line))).toEqual([]);
  expect(leaksSeen(c)).toEqual([]);
});

test('a duel carries on through a reload, so a death in it is still no crime', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  await player.makeOp();
  await wait(400);
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  player.chat(`/duel ${rival.username}`);
  await chatLine(b, /challenged you to a duel/);
  rival.chat(`/duel accept ${player.username}`);
  await chatLine(a, /has started/);

  await reloaded(player, a);
  await hit(server, player.username, rival.username, 100);

  await chatLine(a, /ended with a death/);
  await settle();
  expect(casesAbout(rival.username)).toBe(0);
});

test('an officer keeps following a player through a reload, the compass never stopping', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => { player.chat('/hs track cancel'); await revoke(server, player.username, ...OFFICER); });
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'the compass', compass => compass.target === target.username);

  await server.execute('hs reload');
  const after = await compassUntil(officerBars, 'the compass after the reload', compass => compass.target === target.username, 8000);
  expect(after.target).toBe(target.username);
});
