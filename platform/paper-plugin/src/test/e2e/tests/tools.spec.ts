import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { completions } from '../lib/commands.js';
import { attacksOf, entityOf, give, idOf, lookAt, rested, shoot, startDuel, use } from '../lib/combat.js';
import { feelsKnockback, roomyPoint, settled, standAt } from '../lib/combat-hazards.js';
import { strikeInReach } from '../lib/combat-brawls.js';
import { follow, loaded } from '../lib/files.js';
import { press } from '../lib/dialogs.js';
import { carrying, inJail, serverAt } from '../lib/jail.js';
import {
  casesAbout, casesAboutUntil, chatLine, dbUntil, dbValue, gather, grant, hit, leaksSeen, settle, until, wait, watch,
} from '../lib/world.js';
import {
  armWith, cuff, effectLevel, effectUntil, HANDCUFFS, KILL_LIMIT, restoreConfig, setConfig, sneakOnce, toolIn, uncuff,
  useInAir, componentsOf,
} from '../lib/tools.js';

type Console = { execute(command: string): Promise<string> };

/**
 * The police tools in use - handcuffs, the baton, the taser, pepper spray - and the total kill
 * limit. What each tool is meant to do is in the comments of its file under
 * game-config/tool-configs/; the kill limit's in kill-limit-config.yml. The per-victim limit is in
 * lawful.spec.ts and pvp-brawls.spec.ts.
 */

type Bot = PlayerWrapper;

const distance = (a: { x: number; z: number }, b: { x: number; z: number }) => Math.hypot(a.x - b.x, a.z - b.z);

/** Puts a wanted point on a player, as staff do by hand, and waits for it to be stored. */
async function wanted(server: Console, suspect: Bot): Promise<void> {
  await server.execute(`hs admin wanted ${suspect.username} add 1 10 0 Wanted ${suspect.username}`);
  await dbUntil('the wanted point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Wanted ${suspect.username}'`, rows => rows[0][0] === '1');
}

/** An officer with handcuffs and a suspect beside him, on a spot of their own. */
async function officerAndSuspect(server: Console, officer: Bot, suspect: Bot): Promise<{ x: number; y: number; z: number }> {
  const at = roomyPoint();
  await standAt(server, officer, at.x, 100, at.z);
  await standAt(server, suspect, at.x + 1, 100, at.z);
  await settled(officer);
  await settled(suspect);
  await armWith(server, officer, 'handcuffs');
  return at;
}

// ---------------------------------------------------------------- /hs tool

test('a player without the tool node is not offered /hs tool, and is given nothing for it', async ({ player }) => {
  const s = watch(player.bot);
  expect(await completions(player.bot, '/hs to')).toEqual([]);
  player.chat('/hs tool police handcuffs');
  await chatLine(s, /Incorrect argument for command|Unknown or incomplete command/);
  await wait(500);
  expect(carrying(player.bot)).toEqual([]);
});

test('a player with the tool node but not tool.give is offered every tool, and told he may not give himself one', async ({ player, server }) => {
  await grant(server, player.username, 'tool');
  const s = watch(player.bot);
  expect(await completions(player.bot, '/hs tool ')).toEqual(['police']);
  expect(await completions(player.bot, '/hs tool police ')).toEqual(['baton', 'handcuffs', 'magnifying_glass', 'pepper_spray', 'scanner', 'taser']);
  expect(await completions(player.bot, '/hs tool police ha')).toEqual(['handcuffs']);
  player.chat('/hs tool police handcuffs');
  expect(await chatLine(s, /permission/)).toBe("POLICE » You don't have permission to give yourself tools.");
  await wait(500);
  expect(carrying(player.bot)).toEqual([]);
});

test('a player with tool.give is given the item tool he names, stamped with its key', async ({ player, server }) => {
  await grant(server, player.username, 'tool', 'tool.give');
  for (const key of ['handcuffs', 'baton', 'taser', 'pepper_spray', 'magnifying_glass']) {
    player.chat(`/hs tool police ${key}`);
    await until(`the ${key}`, () => toolIn(player.bot, key));
    expect(JSON.stringify(componentsOf(toolIn(player.bot, key)))).toContain(`"police:${key}"`);
  }
  expect(player.bot.inventory.items().length).toBe(5);
});

test('a tool that does not exist, a key that cannot be one, and the scanner, which is no item, are each refused by name', async ({ player, server }) => {
  await grant(server, player.username, 'tool', 'tool.give');
  const s = watch(player.bot);
  player.chat('/hs tool police nope');
  expect(await chatLine(s, /No tool is named/)).toBe('POLICE » No tool is named police:nope.');
  player.chat('/hs tool police Bad');
  expect(await chatLine(s, /No tool is named police:Bad/)).toBe('POLICE » No tool is named police:Bad.');
  player.chat('/hs tool police scanner');
  expect(await chatLine(s, /isn't an item tool/)).toBe("POLICE » police:scanner isn't an item tool, so it can't be given.");
  await wait(500);
  expect(carrying(player.bot)).toEqual([]);
  expect(leaksSeen(s)).toEqual([]);
});

test('the console is told only a player can be given a tool', async ({ server }) => {
  // The console's answer carries its colours as section signs.
  expect((await server.execute('hs tool police handcuffs')).replace(/§./g, '').trim()).toBe('POLICE » Only players can be given a tool.');
});

// ---------------------------------------------------------------- handcuffs

test('an officer cuffs a wanted player with a right-click, is told for how long, and the player sees who holds him', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await wanted(server, suspect);
  const so = watch(player.bot), ss = watch(suspect.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  expect(so.chat.filter(line => /Cuffed/.test(line))).toEqual([`POLICE » Cuffed ${suspect.username} for 300 seconds.`]);
  const bar = await until('the cuffed action bar', () => ss.actionBars.find(line => /Cuffed by/.test(line)), ss);
  expect(bar).toMatch(new RegExp(`^⛓ Cuffed by ${player.username} │ release in 4m 5\\ds ⛓$`));
  expect([...leaksSeen(so), ...leaksSeen(ss)]).toEqual([]);
});

test('a cuffed player is slowed', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  await effectUntil(suspect, 'slowness');
  expect(effectLevel(suspect.bot, 'slowness')).toBe(1);
});

test('a cuffed player\'s swing hurts nobody, and he is told once that he cannot fight', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  await give(server, suspect, 'minecraft:iron_sword');
  for (let blow = 0; blow < 2; blow++) { await rested(); await strikeInReach(server, suspect, player); }
  await wait(500);
  expect(player.bot.health).toBe(20);
  // Two blows inside two seconds are one refusal.
  expect(ss.chat.filter(line => /cannot fight/.test(line))).toEqual(['POLICE » You cannot fight while cuffed.']);
});

test('a cuffed player\'s arrow hurts nobody', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer(), target = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await standAt(server, target, at.x + 7, 100, at.z);
  await settled(target);
  await cuff(player, suspect, so);
  await give(server, suspect, 'minecraft:bow');
  await give(server, suspect, 'minecraft:arrow', 'hotbar.8', 8);
  for (let shot = 0; shot < 3 && !ss.chat.some(line => /cannot fight/.test(line)); shot++) await shoot(suspect, target);
  await chatLine(ss, /You cannot fight while cuffed/);
  expect(target.bot.health).toBe(20);
});

test('a cuffed player cannot be teleported away by a command or by an ender pearl', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  await server.execute(`tp ${suspect.username} ${at.x} 100 ${at.z + 6}`);
  await chatLine(ss, /You can't teleport while you're handcuffed/);
  await wait(400);
  expect(distance(await serverAt(server, suspect.username), at)).toBeLessThan(3);

  await give(server, suspect, 'minecraft:ender_pearl', 'weapon.mainhand', 2);
  const before = ss.chat.filter(line => /can't teleport/.test(line)).length;
  await lookAt(suspect, at.x + 0.5, 100, at.z + 6.5);
  await use(suspect);
  await until('the pearl refused', () => ss.chat.filter(line => /can't teleport/.test(line)).length > before, ss, 4000);
  await wait(400);
  expect(distance(await serverAt(server, suspect.username), at)).toBeLessThan(3);
});

test('a cuffed player can still run commands, and open his own status', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  suspect.chat('/hs me');
  await until('his status', () => ss.dialogs.find(dialog => /MY STATUS/.test(dialog.title)), ss);
});

test('an officer who walks away pulls his prisoner after him, and one who goes too far has him brought along', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  feelsKnockback(suspect);
  // Seven blocks from him: past the slack (2) and the taut distance (6), short of the snap (10).
  // Toward the middle of the floor, which has edges.
  const pulledTo = { x: at.x + (at.x > -8 ? -6 : 6) + 0.5, z: at.z + 0.5 };
  await server.execute(`tp ${player.username} ${pulledTo.x} 100 ${pulledTo.z}`);
  let near = Infinity;
  for (let tries = 0; tries < 20 && near > 4; tries++) {
    await wait(200);
    near = distance(await serverAt(server, suspect.username), pulledTo);
  }
  expect(near).toBeLessThan(4);

  // Twelve blocks is past the snap: he is put just behind the officer.
  const snapTo = { x: pulledTo.x, z: pulledTo.z + (at.z > -8 ? -12 : 12) };
  await server.execute(`tp ${player.username} ${snapTo.x} 100 ${snapTo.z}`);
  let snapped = Infinity;
  for (let tries = 0; tries < 20 && snapped > 2.5; tries++) {
    await wait(200);
    snapped = distance(await serverAt(server, suspect.username), snapTo);
  }
  expect(snapped).toBeLessThan(2.5);
});

test('the officer clicking his prisoner again takes the cuffs off, and he may be teleported again', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  await uncuff(player, suspect, so);
  expect(so.chat.filter(line => /Uncuffed/.test(line))).toEqual([`POLICE » Uncuffed ${suspect.username}.`]);
  // The bar is cleared at once rather than left to fade.
  await until('the bar cleared', () => ss.actionBars[ss.actionBars.length - 1] === '', ss);
  await server.execute(`tp ${suspect.username} ${at.x} 100 ${at.z + 5}`);
  await wait(600);
  expect(distance(await serverAt(server, suspect.username), { x: at.x, z: at.z + 5 })).toBeLessThan(1.5);
  expect(ss.chat.filter(line => /can't teleport/.test(line))).toEqual([]);
  expect([...leaksSeen(so), ...leaksSeen(ss)]).toEqual([]);
});

test('cuffs that run out free the prisoner, and tell him so', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const original = await setConfig(server, HANDCUFFS, { 'effect-duration-millis': 4000 });
  try {
    const so = watch(player.bot), ss = watch(suspect.bot);
    await officerAndSuspect(server, player, suspect);
    await cuff(player, suspect, so);
    expect(await chatLine(so, /Cuffed/)).toBe(`POLICE » Cuffed ${suspect.username} for 4 seconds.`);
    expect(await chatLine(ss, /no longer handcuffed/, 7000)).toBe("POLICE » You're no longer handcuffed.");
    await give(server, suspect, 'minecraft:iron_sword');
    await rested();
    await strikeInReach(server, suspect, player);
    await until('the officer hurt', () => player.bot.health < 20, ss, 3000);
    expect(so.chat.filter(line => /Uncuffed/.test(line))).toEqual([]);
  } finally {
    await restoreConfig(server, HANDCUFFS, original);
  }
});

test('a player who is not wanted, and another officer, can be cuffed too', async ({ player, server, createPlayer }) => {
  const plain = await createPlayer(), officer = await createPlayer();
  await grant(server, officer.username, 'officer');
  const so = watch(player.bot);
  const at = await officerAndSuspect(server, player, plain);
  await standAt(server, officer, at.x - 1, 100, at.z);
  await settled(officer);
  await cuff(player, plain, so);
  await wait(400);
  await cuff(player, officer, so);
  expect(so.chat.filter(line => /^POLICE » Cuffed/.test(line))).toEqual([
    `POLICE » Cuffed ${plain.username} for 300 seconds.`, `POLICE » Cuffed ${officer.username} for 300 seconds.`,
  ]);
});

test('a second officer clicking somebody else\'s prisoner takes the cuffs off him', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer(), partner = await createPlayer();
  const so = watch(player.bot), sp = watch(partner.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await standAt(server, partner, at.x + 1, 100, at.z + 1);
  await settled(partner);
  await armWith(server, partner, 'handcuffs');
  await cuff(player, suspect, so);
  await uncuff(partner, suspect, sp);
  await server.execute(`tp ${suspect.username} ${at.x} 100 ${at.z - 5}`);
  await wait(600);
  expect(distance(await serverAt(server, suspect.username), { x: at.x, z: at.z - 5 })).toBeLessThan(1.5);
});

test('a cuffed player hit by somebody else takes the blow, and his own swing back hurts nobody', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer(), bully = await createPlayer();
  const so = watch(player.bot), ss = watch(suspect.bot), sb = watch(bully.bot);
  const at = await officerAndSuspect(server, player, suspect);
  await standAt(server, bully, at.x + 2, 100, at.z);
  await settled(bully);
  await cuff(player, suspect, so);
  await give(server, bully, 'minecraft:iron_sword');
  await give(server, suspect, 'minecraft:iron_sword');
  await rested();
  await strikeInReach(server, bully, suspect);
  await until('the prisoner hurt', () => suspect.bot.health < 20, ss, 3000);
  await rested();
  await strikeInReach(server, suspect, bully);
  await chatLine(ss, /You cannot fight while cuffed/);
  await wait(400);
  expect(bully.bot.health).toBe(20);
  expect(sb.chat.filter(line => /cannot fight/.test(line))).toEqual([]);
});

describe.serial('escaping the cuffs', () => {
  test('a failed attempt says the chance and leaves the cuffs on', async ({ server, createPlayer }) => {
    const officer = await createPlayer({ as: 'officer' }), suspect = await createPlayer({ as: 'suspect' });
    const original = await setConfig(server, HANDCUFFS, { 'escape-probability-percent': 0 });
    try {
      const so = watch(officer.bot), ss = watch(suspect.bot);
      const at = await officerAndSuspect(server, officer, suspect);
      await cuff(officer, suspect, so);
      await sneakOnce(suspect);
      expect(await chatLine(ss, /struggle/)).toBe('POLICE » You struggle against the cuffs, but they hold. (0% chance)');
      await server.execute(`tp ${suspect.username} ${at.x} 100 ${at.z + 6}`);
      await chatLine(ss, /You can't teleport while you're handcuffed/);
    } finally {
      await restoreConfig(server, HANDCUFFS, original);
    }
  });

  test('an attempt inside the cooldown of the last one is no attempt, and says how long is left', async ({ server, createPlayer }) => {
    const suspect = await createPlayer({ as: 'suspect' });
    // The last attempt, in the part before, was a few seconds ago.
    const original = await setConfig(server, HANDCUFFS, { 'escape-probability-percent': 0, 'attempt-escape-cooldown-seconds': 40 });
    try {
      const ss = watch(suspect.bot);
      await sneakOnce(suspect);
      expect(await chatLine(ss, /try the cuffs again/)).toMatch(/^POLICE » You can try the cuffs again in [23]\ds\.$/);
      expect(ss.chat.filter(line => /struggle/.test(line))).toEqual([]);
    } finally {
      await restoreConfig(server, HANDCUFFS, original);
    }
  });

  test('a successful attempt frees him, tells him and the officer, and costs him nothing', async ({ server, createPlayer }) => {
    const officer = await createPlayer({ as: 'officer' }), suspect = await createPlayer({ as: 'suspect' });
    const original = await setConfig(server, HANDCUFFS, { 'escape-probability-percent': 100 });
    try {
      const so = watch(officer.bot), ss = watch(suspect.bot);
      const points = dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${idOf(suspect)}'`);
      await sneakOnce(suspect);
      expect(await chatLine(ss, /slipped out/)).toBe(`POLICE » You slipped out of ${officer.username}'s cuffs.`);
      expect(await chatLine(so, /broke out/)).toBe(`POLICE » ${suspect.username} broke out of your handcuffs.`);
      const at = await serverAt(server, officer.username);
      await server.execute(`tp ${suspect.username} ${at.x} 100 ${at.z + 6}`);
      await wait(600);
      expect(distance(await serverAt(server, suspect.username), { x: at.x, z: at.z + 6 })).toBeLessThan(1.5);
      await settle();
      expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${idOf(suspect)}'`)).toBe(points);
      expect([...leaksSeen(so), ...leaksSeen(ss)]).toEqual([]);
    } finally {
      await restoreConfig(server, HANDCUFFS, original);
    }
  });
});

test('a wanted prisoner who logs out in cuffs leaves the officer a jail form to sentence him in his absence', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await wanted(server, suspect);
  await grant(server, player.username, 'police.jail');
  const so = watch(player.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  suspect.bot.quit();
  expect(await chatLine(so, /in custody/)).toBe(`POLICE » ${suspect.username} disconnected while in custody. You may sentence them in absentia.`);
  const form = await until('the jail form', () => so.dialogs.find(dialog => /^JAIL /.test(dialog.title)), so);
  expect(form.title).toBe(`JAIL ${suspect.username} » Choose a jail`);
  expect(leaksSeen(so)).toEqual([]);
});

test('a prisoner who is not wanted and logs out in cuffs is only uncuffed, and leaves the officer nothing to sentence', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await grant(server, player.username, 'police.jail');
  const so = watch(player.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  const seenBefore = so.all.length;
  suspect.bot.quit();
  await settle();
  expect(so.all.slice(seenBefore).filter(line => !/^actionbar|left the game/.test(line))).toEqual([`chat: POLICE » Uncuffed ${suspect.username}.`]);
});

test('the prisoner of an officer who logs out is free', async ({ player, server, createPlayer }) => {
  const officer = await createPlayer();
  const so = watch(officer.bot), ss = watch(player.bot);
  const at = await officerAndSuspect(server, officer, player);
  await cuff(officer, player, so);
  officer.bot.quit();
  await until('the bar cleared', () => ss.actionBars[ss.actionBars.length - 1] === '', ss);
  await server.execute(`tp ${player.username} ${at.x} 100 ${at.z + 5}`);
  await wait(600);
  expect(distance(await serverAt(server, player.username), { x: at.x, z: at.z + 5 })).toBeLessThan(1.5);
});

test('walking a wanted prisoner into the processing room reads him his charges and opens the jail form, which jails him out of the cuffs', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await wanted(server, suspect);
  await grant(server, player.username, 'police.jail');
  const so = watch(player.bot), ss = watch(suspect.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  // Further than the leash reaches, so the prisoner is brought in behind him.
  await server.execute(`tp ${player.username} 45 100 45`);
  const rights = await chatLine(ss, /You are being charged with/, 8000);
  expect(rights).toContain(`Wanted ${suspect.username}`);
  expect(rights).toContain(`Officer ${player.username}`);
  const choose = await loaded(player.bot, await until('the jail form', () => so.dialogs.find(dialog => /^JAIL /.test(dialog.title)), so));
  expect(choose.title).toBe(`JAIL ${suspect.username} » Choose a jail`);
  const form = await follow(player, choose, 'e2ejail');
  await press(player.bot, form.buttons.find(button => button.label === 'Send to jail')!, { jailing_reason: `Escorted ${suspect.username}`, jail_time: '10m' });
  await until('the prisoner in the jail', () => inJail(suspect.bot), ss, 8000);
  await dbUntil('the jailing', `SELECT COUNT(*) FROM JailHistory WHERE reason = 'Escorted ${suspect.username}' AND serving = 1`, rows => rows[0][0] === '1');
  // The leash is off: the officer walking away leaves him where he is.
  await server.execute(`tp ${player.username} 0 100 0`);
  await wait(1500);
  expect(inJail(suspect.bot)).toBe(true);
  expect([...leaksSeen(so), ...leaksSeen(ss)]).toEqual([]);
  await server.execute(`hs admin release ${suspect.username} Done`);
});

test('a prisoner who is not wanted, walked into the processing room, is neither processed nor offered to surrender', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await grant(server, player.username, 'police.jail');
  const so = watch(player.bot), ss = watch(suspect.bot);
  await officerAndSuspect(server, player, suspect);
  await cuff(player, suspect, so);
  await server.execute(`tp ${player.username} 46 100 44`);
  await settle();
  expect(ss.chat.filter(line => /charged with/.test(line))).toEqual([]);
  expect([...so.dialogs, ...ss.dialogs].map(dialog => dialog.title)).toEqual([]);
});

// ---------------------------------------------------------------- the baton

test('an officer\'s baton slows the player it hits, more with each hit, up to three', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const at = roomyPoint();
  await standAt(server, player, at.x, 100, at.z);
  await standAt(server, suspect, at.x + 1, 100, at.z);
  await settled(suspect);
  await armWith(server, player, 'baton');
  const levels: number[] = [];
  for (let blow = 0; blow < 4; blow++) {
    const health = suspect.bot.health;
    await rested();
    await strikeInReach(server, player, suspect);
    await until('the blow landing', () => suspect.bot.health < health, undefined, 3000);
    await wait(300);
    levels.push(effectLevel(suspect.bot, 'slowness'));
  }
  expect(levels).toEqual([1, 2, 3, 3]);
});

test('a baton in the hand of somebody who is not an officer hurts, and slows nobody', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const at = roomyPoint();
  await standAt(server, player, at.x, 100, at.z);
  await standAt(server, victim, at.x + 1, 100, at.z);
  await settled(victim);
  await armWith(server, player, 'baton', false);
  await rested();
  await strikeInReach(server, player, victim);
  await until('the blow landing', () => victim.bot.health < 20, undefined, 3000);
  await wait(500);
  expect(effectLevel(victim.bot, 'slowness')).toBe(0);
});

test('the baton\'s slowness wears off after fifteen seconds', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const at = roomyPoint();
  await standAt(server, player, at.x, 100, at.z);
  await standAt(server, suspect, at.x + 1, 100, at.z);
  await settled(suspect);
  await armWith(server, player, 'baton');
  await rested();
  await strikeInReach(server, player, suspect);
  await effectUntil(suspect, 'slowness');
  await wait(13500);
  expect(effectLevel(suspect.bot, 'slowness')).toBe(1);
  await until('the slowness gone', () => effectLevel(suspect.bot, 'slowness') === 0, undefined, 4000);
});

test('a baton blow is no lawful arrest: an officer who kills a wanted player with one is named in a case', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  await wanted(server, suspect);
  await gather(server, [player.username, suspect.username]);
  await armWith(server, player, 'baton');
  await hit(server, player.username, suspect.username, 4);
  await hit(server, player.username, suspect.username, 100);
  await casesAboutUntil(suspect.username, 1);
  const rows = await until('the stored hits', () => {
    const found = attacksOf(suspect.username);
    return found.length === 2 ? found : undefined;
  }, undefined, 6000);
  expect(rows.map(row => [row.answering, row.lawful, row.wasLethal])).toEqual([[idOf(player), false, false], [idOf(player), false, true]]);
});

// ---------------------------------------------------------------- the taser and pepper spray

/** An officer and a target five blocks in front of him, the officer looking at the target's chest. */
async function inFront(server: Console, officer: Bot, target: Bot): Promise<void> {
  const at = roomyPoint();
  await standAt(server, officer, at.x - 3, 100, at.z);
  await standAt(server, target, at.x + 2, 100, at.z);
  await settled(officer);
  await settled(target);
  const them = await entityOf(officer.bot, target);
  await officer.bot.lookAt(them.position.offset(0, 1.2, 0), true);
}

test('a taser shot roots the player it hits with Slowness V and Weakness V, and the taser waits out its cooldown', async ({ player, server, createPlayer }) => {
  const target = await createPlayer();
  const so = watch(player.bot);
  await armWith(server, player, 'taser');
  await inFront(server, player, target);
  await useInAir(player);
  await effectUntil(target, 'slowness', 5);
  expect(effectLevel(target.bot, 'weakness')).toBe(5);
  await wait(600);
  await useInAir(player);
  expect(await chatLine(so, /cooldown/)).toMatch(/^POLICE » .+ is on cooldown for [5-8]s\.$/);
  expect(target.bot.health).toBe(20);
  expect(leaksSeen(so)).toEqual([]);
});

test('somebody who is not an officer is told the taser needs officer permissions, and tases nobody', async ({ player, server, createPlayer }) => {
  const target = await createPlayer();
  const s = watch(player.bot);
  await armWith(server, player, 'taser', false);
  await inFront(server, player, target);
  await useInAir(player);
  expect(await chatLine(s, /taser/)).toBe('POLICE » You need officer permissions to use the taser.');
  await wait(500);
  expect(effectLevel(target.bot, 'slowness')).toBe(0);
});

test('pepper spray blinds and slows the player in front of the user, and waits out its cooldown', async ({ player, server, createPlayer }) => {
  const target = await createPlayer();
  const so = watch(player.bot);
  await armWith(server, player, 'pepper_spray');
  await inFront(server, player, target);
  await useInAir(player);
  await effectUntil(target, 'blindness', 3);
  expect(effectLevel(target.bot, 'slowness')).toBe(3);
  await wait(600);
  await useInAir(player);
  expect(await chatLine(so, /cooldown/)).toMatch(/^POLICE » .+ is on cooldown for [3-5]s\.$/);
});

// ---------------------------------------------------------------- the total kill limit

/** Kills each victim once, as the killer, at a spot of their own. */
async function killEach(server: Console, killer: Bot, victims: Bot[]): Promise<void> {
  for (const victim of victims) {
    await gather(server, [killer.username, victim.username]);
    await wait(400);
    await hit(server, killer.username, victim.username, 100);
    await casesAboutUntil(victim.username, 1);
  }
}

/** The total the kill limit holds against a killer, as stored. */
const totalOf = (killer: Bot) => Number(dbValue(`SELECT COALESCE(SUM(killCount), 0) FROM PlayerKillTotal WHERE killerUniqueIdentifier = '${idOf(killer)}'`));

test('a killer who reaches the total kill limit is told he cannot hurt anyone for an hour', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot);
    await killEach(server, player, [one]);
    await settle();
    expect(k.chat.filter(line => /kill limit/.test(line))).toEqual([]);
    await killEach(server, player, [two]);
    expect(await chatLine(k, /reached your kill limit/)).toMatch(/^POLICE » You've reached your kill limit\. You can't hurt anyone for (59m \d+s|1h 0m 0s)\.$/);
    await dbUntil('the stored total', `SELECT killCount FROM PlayerKillTotal WHERE killerUniqueIdentifier = '${idOf(player)}'`, rows => rows[0]?.[0] === '2');
    expect(leaksSeen(k)).toEqual([]);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('past the total kill limit a killer\'s sword hurts a player he never killed not at all, and he is told how long', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer(), stranger = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot), st = watch(stranger.bot);
    await killEach(server, player, [one, two]);
    await gather(server, [player.username, stranger.username], `${roomyPoint().x} 100 ${roomyPoint().z}`);
    await give(server, player, 'minecraft:iron_sword');
    for (let blow = 0; blow < 2; blow++) { await rested(); await strikeInReach(server, player, stranger); }
    await wait(500);
    expect(stranger.bot.health).toBe(20);
    expect(await chatLine(k, /can't hurt anyone for another/)).toMatch(/^POLICE » You can't hurt anyone for another (59m \d+s|1h 0m 0s)\.$/);
    // Rate limited: two blows, one line.
    expect(k.chat.filter(line => /can't hurt anyone for another/.test(line)).length).toBe(1);
    expect(st.chat.filter(line => /attacking you|attacked you/i.test(line))).toEqual([]);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('past the total kill limit a killer may still fight the player he is duelling', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer(), rival = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot), r = watch(rival.bot);
    await killEach(server, player, [one, two]);
    await gather(server, [player.username, rival.username]);
    await startDuel(player, rival, k, r);
    await give(server, player, 'minecraft:iron_sword');
    await rested();
    await strikeInReach(server, player, rival);
    await until('the rival hurt', () => rival.bot.health < 20, k, 3000);
    expect(k.chat.filter(line => /can't hurt anyone for another/.test(line))).toEqual([]);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('past the total kill limit a killer reeling his fishing rod in on somebody is refused, and told why', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer(), stranger = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot);
    await killEach(server, player, [one, two]);
    const at = roomyPoint();
    await standAt(server, player, at.x - 3, 100, at.z);
    await standAt(server, stranger, at.x + 1, 100, at.z);
    await settled(player);
    await settled(stranger);
    await give(server, player, 'minecraft:fishing_rod');
    await lookAt(player, at.x + 1.5, 101.6, at.z + 0.5);
    player.bot.activateItem();
    await until('the bobber on the stranger', () => Object.values(player.bot.entities).some(entity =>
      entity.name === 'fishing_bobber' && Object.values<unknown>(entity.metadata ?? {}).includes(stranger.bot.entity.id + 1)));
    await wait(300);
    player.bot.activateItem();
    expect(await chatLine(k, /can't hurt anyone for another/)).toMatch(/You can't hurt anyone for another (59m \d+s|1h 0m 0s)\.$/);
    await wait(800);
    expect(distance(await serverAt(server, stranger.username), { x: at.x + 1.5, z: at.z + 0.5 })).toBeLessThan(0.3);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('past the total kill limit a killer\'s wind charge throws nobody', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer(), stranger = await createPlayer(), other = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot);
    await killEach(server, player, [one, two]);
    feelsKnockback(stranger);
    const at = roomyPoint();
    const throwAt = async (thrower: Bot): Promise<number> => {
      await standAt(server, thrower, at.x - 2, 100, at.z);
      await standAt(server, stranger, at.x + 1, 100, at.z);
      await settled(thrower);
      await settled(stranger);
      await give(server, thrower, 'minecraft:wind_charge', 'weapon.mainhand', 4);
      const before = await serverAt(server, stranger.username);
      await lookAt(thrower, at.x + 0.6, 100, at.z + 0.5);
      await use(thrower);
      await wait(1500);
      return distance(await serverAt(server, stranger.username), before);
    };
    // Somebody nobody limits throws him first, which says the blast reaches him at all.
    expect(await throwAt(other)).toBeGreaterThan(1);
    await server.execute(`tp ${other.username} ${at.x - 20} 100 ${at.z}`);
    expect(await throwAt(player)).toBeLessThan(0.3);
    expect(await chatLine(k, /can't hurt anyone for another/)).toMatch(/You can't hurt anyone for another (59m \d+s|1h 0m 0s)\.$/);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('a kill in self-defence does not count toward the total kill limit', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), attacker = await createPlayer(), stranger = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    await killEach(server, player, [one]);
    await dbUntil('one kill counted', `SELECT killCount FROM PlayerKillTotal WHERE killerUniqueIdentifier = '${idOf(player)}'`, rows => rows[0]?.[0] === '1');
    await gather(server, [player.username, attacker.username]);
    await wait(400);
    await hit(server, attacker.username, player.username, 4);
    await hit(server, player.username, attacker.username, 100);
    await casesAboutUntil(attacker.username, 1);
    await settle();
    expect(totalOf(player)).toBe(1);
    await gather(server, [player.username, stranger.username]);
    await hit(server, player.username, stranger.username, 2);
    await until('the stranger hurt', () => stranger.bot.health < 20, undefined, 3000);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

test('a kill in a duel does not count toward the total kill limit', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), rival = await createPlayer(), stranger = await createPlayer();
  const original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2 });
  try {
    const k = watch(player.bot), r = watch(rival.bot);
    await killEach(server, player, [one]);
    await gather(server, [player.username, rival.username]);
    await startDuel(player, rival, k, r);
    await hit(server, player.username, rival.username, 100);
    await chatLine(k, /ended with a death/);
    await settle();
    expect(totalOf(player)).toBe(1);
    expect(casesAbout(rival.username)).toBe(0);
    await gather(server, [player.username, stranger.username]);
    await hit(server, player.username, stranger.username, 2);
    await until('the stranger hurt', () => stranger.bot.health < 20, undefined, 3000);
  } finally {
    await restoreConfig(server, KILL_LIMIT, original);
  }
});

describe.serial('the total kill limit wears off', () => {
  let original = '';
  let reachedAt = 0;

  /** Puts the config back when a part of the story fails, since the parts after it will not run. */
  const orRestore = async (server: Console, body: () => Promise<void>) => {
    try { await body(); } catch (failure) { await restoreConfig(server, KILL_LIMIT, original); throw failure; }
  };

  test('a killer at the limit with a decay of one minute is told he must wait a minute', async ({ player, server, createPlayer }) => {
    const one = await createPlayer({ as: 'one' }), two = await createPlayer({ as: 'two' });
    original = await setConfig(server, KILL_LIMIT, { 'total-kill-limit': 2, 'total-decay-minutes': 1 });
    await orRestore(server, async () => {
      const k = watch(player.bot);
      reachedAt = Date.now();
      await killEach(server, player, [one, two]);
      expect(await chatLine(k, /reached your kill limit/)).toMatch(/You can't hurt anyone for (\d\ds|1m 0s)\.$/);
    });
  });

  test('half a minute later he still cannot hurt anyone', async ({ player, server, createPlayer }) => {
    const stranger = await createPlayer({ as: 'stranger' });
    await orRestore(server, async () => {
      const k = watch(player.bot);
      await wait(Math.max(0, reachedAt + 25000 - Date.now()));
      await gather(server, [player.username, stranger.username]);
      await hit(server, player.username, stranger.username, 2);
      expect(await chatLine(k, /can't hurt anyone for another/)).toMatch(/^POLICE » You can't hurt anyone for another \d+s\.$/);
      expect(stranger.bot.health).toBe(20);
    });
  });

  test('three quarters of a minute later he still cannot', async ({ player, server, createPlayer }) => {
    const stranger = await createPlayer({ as: 'stranger' });
    await orRestore(server, async () => {
      await wait(Math.max(0, reachedAt + 45000 - Date.now()));
      await hit(server, player.username, stranger.username, 2);
      expect(stranger.bot.health).toBe(20);
    });
  });

  test('a minute after his first kill he can hurt people again', async ({ player, server, createPlayer }) => {
    const stranger = await createPlayer({ as: 'stranger' });
    try {
      await wait(Math.max(0, reachedAt + 63000 - Date.now()));
      await hit(server, player.username, stranger.username, 2);
      await until('the stranger hurt', () => stranger.bot.health < 20, undefined, 3000);
    } finally {
      await restoreConfig(server, KILL_LIMIT, original);
    }
  });
});
