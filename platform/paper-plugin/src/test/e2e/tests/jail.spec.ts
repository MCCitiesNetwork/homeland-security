import { test, expect, describe } from '@plugwright/runner';
import { follow, labels, open } from '../lib/files.js';
import { at, carrying, inJail, jail, walk, walkPast } from '../lib/jail.js';
import type { Bot } from 'mineflayer';
import { eventually } from '../lib/brushing.js';
import { give } from '../lib/combat.js';
import { componentsOf } from '../lib/tools.js';
import { chatLine, db, dbUntil, dbValue, leaksInDialog, leaksSeen, respawn, settle, until, uuidOf, wait, watch } from '../lib/world.js';

/** A length as the plugin writes it, such as "9m 41s", in seconds. */
const secondsIn = (minutes: string, seconds: string): number => Number(minutes) * 60 + Number(seconds);

/**
 * Seconds left on a ten-minute sentence that began at {@code jailedAt}, as the wall clock has it. The
 * sentence only runs while the prisoner is online and is counted down by the server, so what it
 * shows is at most this many seconds behind, give or take the second it rounds to.
 */
const leftOfTenMinutes = (jailedAt: number): number => 600 - (Date.now() - jailedAt) / 1000;

/** How far a shown time may be from the wall clock's: the second it is rounded to and a save. */
const TOLERANCE_S = 3;

/**
 * Jail, from the form an officer fills in to the release: where the prisoner is put, what happens
 * to what they carried, how the sentence is shown and changed, and what stops them leaving.
 */

test('the jail form refuses a time it cannot read, and jails nobody', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const choose = await open(player, `/hs admin jail ${crook.username}`);
  expect(choose.title).toBe(`JAIL ${crook.username} » Choose a jail`);
  let form = await follow(player, choose, 'e2ejail');
  expect(form.title).toBe(`JAIL ${crook.username} » e2ejail`);
  expect(form.inputs).toEqual(['jailing_reason', 'jail_time']);
  expect(form.body.join('\n')).toContain(`Suspect: ${crook.username}`);

  for (const time of ['', 'abc', '-5m', '0', '10']) {
    form = await follow(player, form, 'Send to jail', { jailing_reason: `Testing ${crook.username}`, jail_time: time });
    expect(form.body[0]).toBe('✘ Jail time: write 30m for minutes, 2h for hours or 1d for days.');
    expect(leaksInDialog(form)).toEqual([]);
  }
  expect(inJail(crook.bot)).toBe(false);
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE criminalUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('0');
});

/** The two lengths of a line that changes a sentence: "... from 9m 41s to 14m 41s", in seconds. */
function fromTo(line: string): { from: number; to: number } {
  const found = /(\d+)m (\d+)s to (\d+)m (\d+)s/.exec(line);
  if (!found) throw new Error(`no "from ... to ..." in "${line}"`);
  return { from: secondsIn(found[1], found[2]), to: secondsIn(found[3], found[4]) };
}

describe.serial('a prisoner', () => {
  let name = '';
  let id = '';
  let jailedAt = 0;

  test('is put in the jail, has what they carried logged, and has their wanted points settled', async ({ player, server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    name = crook.username;
    id = uuidOf(crook.bot);
    await player.makeOp();
    await wait(400);
    const c = watch(crook.bot), s = watch(player.bot);
    await server.execute(`tp ${crook.username} 0 100 0`);
    await server.execute(`give ${crook.username} minecraft:diamond 3`);
    await server.execute(`hs admin wanted ${crook.username} add 2 20 300 Robbery by ${crook.username}`);
    await until('the diamonds', () => carrying(crook.bot).length === 1);

    await jail(player, crook, '10m', `Caught ${crook.username}`);
    jailedAt = Date.now();

    expect(inJail(crook.bot)).toBe(true);
    expect(carrying(crook.bot)).toEqual([]);
    expect(await chatLine(c, /Your belongings .* were logged into the property room until your release/)).toMatch(/1 stack/);
    const row = db(`SELECT eventType, jailRegionIdentifier, sentenceLengthMs, serving FROM JailHistory WHERE reason = 'Caught ${crook.username}'`);
    expect(row).toEqual([['JAIL', 'e2ejail', '600000', '1']]);
    expect(dbValue(`SELECT status FROM JailInventory WHERE playerUniqueIdentifier = '${id}'`)).toBe('HELD');
    // Being jailed answers for the charges: the level goes back to nothing.
    await dbUntil('the settled level', `SELECT previousWantedLevel, newWantedLevel FROM WantedLevelHistory WHERE reason = 'Caught ${crook.username}'`, rows => rows.length === 1);
    expect(db(`SELECT previousWantedLevel, newWantedLevel FROM WantedLevelHistory WHERE reason = 'Caught ${crook.username}'`)).toEqual([['2', '0']]);
    expect([...leaksSeen(c), ...leaksSeen(s)]).toEqual([]);
  });

  test('reads their sentence, and staff read it too', async ({ player, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    for (const [reader, command] of [[crook, '/hs sentence'], [player, `/hs sentence ${name}`]] as const) {
      const sentence = await open(reader, command);
      expect(sentence.title).toBe(`PLAYER ${name} » Sentence`);
      expect(sentence.body[0]).toBe('Status: Serving, held at e2ejail');
      const shown = /^Time Remaining: (\d+)m (\d+)s of 10m 0s$/.exec(sentence.body[1]);
      expect(shown).not.toBeNull();
      const left = secondsIn(shown![1], shown![2]);
      expect(left).toBeLessThan(600);
      expect(Math.abs(left - leftOfTenMinutes(jailedAt))).toBeLessThanOrEqual(TOLERANCE_S);
      expect(sentence.body[2]).toBe(`Committed to e2ejail. Reason: Caught ${name}`);
      expect(leaksInDialog(sentence)).toEqual([]);
    }
  });

  test('cannot be bailed where bail is switched off, and cannot surrender from a cell', async ({ createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const c = watch(crook.bot);
    crook.chat('/hs bail');
    await chatLine(c, /Bail is not available on this server/);
    crook.chat('/hs surrender');
    await chatLine(c, /You have to be inside a police processing room to turn yourself in/);
  });

  test('is put straight back when teleported out', async ({ server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const c = watch(crook.bot);
    await server.execute(`tp ${crook.username} 0 100 0`);
    expect(await chatLine(c, /Escape blocked/)).toMatch(/left to serve/);
    await until('back in the jail', () => inJail(crook.bot));
  });

  test('is warned on the action bar when they walk out, and the warning stops when they walk back', async ({ server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const c = watch(crook.bot);
    await walk(crook.bot, 20, 0, 1600);
    await walkPast(server, crook.bot, crook.username, 31.2, true);
    expect(inJail(crook.bot)).toBe(false);
    await until('the countdown', () => c.actionBars.some(line => /Return to your cell\. You are marked a fugitive in \d+ of 60 seconds\./.test(line)), c);

    await walk(crook.bot, -20, 0, 1600);
    await walkPast(server, crook.bot, crook.username, 30.5, false);
    expect(inJail(crook.bot)).toBe(true);
    // The countdown is sent once a second: let the one already on its way arrive.
    await wait(1300);
    const seenSoFar = c.actionBars.length;
    await wait(2500);
    expect(c.actionBars.slice(seenSoFar).filter(line => /Return to your cell/.test(line))).toEqual([]);
    expect(dbValue(`SELECT COUNT(*) FROM FugitiveStatus WHERE isFugitive = 1 AND playerUniqueIdentifier = '${id}'`)).toBe('0');
  });

  test('has time added, taken off and set by staff, and a mistyped time refused', async ({ player }) => {
    const s = watch(player.bot);
    player.chat(`/hs admin sentence ${name} add 5m Bad behaviour`);
    const added = fromTo(await chatLine(s, /Added 5m 0s to the sentence of/));
    expect(Math.abs(added.from - leftOfTenMinutes(jailedAt))).toBeLessThanOrEqual(TOLERANCE_S);
    expect(added.to - added.from).toBe(300);
    player.chat(`/hs admin sentence ${name} reduce 2m`);
    const reduced = fromTo(await chatLine(s, /Took 2m 0s off the sentence of/));
    expect(Math.abs(reduced.from - added.to)).toBeLessThanOrEqual(TOLERANCE_S);
    expect(reduced.from - reduced.to).toBe(120);
    // Both ends of that line are one reading, so it is 120 by construction: the time it reports is
    // held to the time stored as well, which is read back and not worked out.
    const stored = await dbUntil('the reduced sentence stored',
        `SELECT remainingMs FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${id}'`,
        rows => rows.length === 1 && Math.abs(Number(rows[0][0]) / 1000 - reduced.to) <= 1);
    expect(Math.abs(Number(stored[0][0]) / 1000 - reduced.to)).toBeLessThanOrEqual(1);
    player.chat(`/hs admin sentence ${name} set 1h`);
    expect(await chatLine(s, /Set the sentence of/)).toMatch(/to 1h 0m 0s/);
    player.chat(`/hs admin sentence ${name} set abc`);
    await chatLine(s, /abc isn't a length of time\. Try 30m, 2h or 1d\./);
    expect(leaksSeen(s)).toEqual([]);
  });

  test('cannot be jailed a second time while they are serving', async ({ player }) => {
    const s = watch(player.bot);
    player.chat(`/hs admin jail ${name}`);
    // Refused before the jail list opens, so the officer is told before filling anything in.
    expect(await chatLine(s, /To change their current sentence/)).toContain(`use /hs admin sentence ${name} set`);
    await settle();
    expect(s.dialogs.map(dialog => dialog.title)).toEqual([]);
    expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${id}'`)).toBe('1');
  });

  test('is released early by staff, told why, and given back what they carried', async ({ player, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const c = watch(crook.bot), s = watch(player.bot);

    player.chat(`/hs admin release ${name} Served enough`);

    expect(await chatLine(s, /Released .* and waived/)).toContain(name);
    await chatLine(c, /Released from e2ejail: Served enough/);
    expect(await chatLine(c, /Signed out of the property room/)).toMatch(/1 stack/);
    await until('the diamonds back', () => carrying(crook.bot).join() === 'diamond x3', c);
    await dbUntil('the release', `SELECT eventType FROM JailHistory WHERE reason = 'Served enough' AND criminalUniqueIdentifier = '${id}'`, rows => rows.length === 1 && rows[0][0] === 'RELEASE');
    expect(dbValue(`SELECT serving FROM JailHistory WHERE reason = 'Caught ${name}'`)).toBe('0');
    expect([...leaksSeen(c), ...leaksSeen(s)]).toEqual([]);
  });

  test('has both events in their jail history, newest first', async ({ player }) => {
    const history = await follow(player, await open(player, `/hs player ${name}`), 'Jail History');
    expect(labels(history).map(label => label.split(' ')[0])).toEqual(['RELEASE', 'JAIL']);
    const release = await follow(player, history, labels(history)[0]);
    const text = release.body.join('\n');
    expect(text).toContain('Event: RELEASE');
    expect(text).toContain('Region: e2ejail');
    expect(text).toContain('Reason: Served enough');
    expect(leaksInDialog(release)).toEqual([]);
  });

  test('is free to leave after release', async ({ server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const c = watch(crook.bot);
    await server.execute(`tp ${crook.username} 0 100 0`);
    await wait(1500);
    expect(inJail(crook.bot)).toBe(false);
    expect(c.chat.filter(line => /Escape blocked/.test(line))).toEqual([]);
  });
});

test('a sentence is served only while the prisoner is online', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await jail(player, crook, '10m', `Offline ${crook.username}`);
  const remaining = () => Number(dbValue(`SELECT remainingMs FROM JailHistory WHERE reason = 'Offline ${crook.username}'`));

  crook.bot.quit();
  await dbUntil('the sentence paused', `SELECT serving FROM JailHistory WHERE reason = 'Offline ${crook.username}'`, rows => rows[0][0] === '0');
  const paused = remaining();
  await wait(6000);

  expect(remaining()).toBe(paused);
  const sentence = await open(player, `/hs sentence ${crook.username}`);
  expect(sentence.body[0]).toMatch(/^Status: (Paused|Not serving|Offline)/);
});

test('a sentence that runs out releases the prisoner by itself', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const c = watch(crook.bot);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await server.execute(`give ${crook.username} minecraft:emerald 2`);
  await until('the emeralds', () => carrying(crook.bot).length === 1);
  await jail(player, crook, '10m', `Short ${crook.username}`);

  player.chat(`/hs admin sentence ${crook.username} set 3s`);
  await chatLine(c, /Released from e2ejail/, 15000);
  await until('the emeralds back', () => carrying(crook.bot).join() === 'emerald x2', c);
  expect(dbValue(`SELECT serving FROM JailHistory WHERE reason = 'Short ${crook.username}'`)).toBe('0');
});

test('a prisoner who dies comes back in the jail', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await jail(player, crook, '10m', `Dies ${crook.username}`);

  await server.execute(`kill ${crook.username}`);
  await wait(2000);

  expect(inJail(crook.bot)).toBe(true);
  expect(dbValue(`SELECT serving FROM JailHistory WHERE reason = 'Dies ${crook.username}'`)).toBe('1');
});

test('staff are told who is not serving, and an offline player cannot be jailed', async ({ player, createPlayer }) => {
  const free = await createPlayer();
  await player.makeOp();
  await wait(400);
  const s = watch(player.bot);
  player.chat(`/hs admin sentence ${free.username} add 5m`);
  expect(await chatLine(s, /isn't serving a sentence\. Use \/hs admin jail to jail them/)).toContain(free.username);
  player.chat(`/hs admin release ${free.username}`);
  expect(await chatLine(s, /isn't serving a sentence\.$/)).toContain(free.username);
  player.chat('/hs admin jail somebody_not_here');
  await chatLine(s, /Nobody named somebody_not_here has played here/);
  expect(leaksSeen(s)).toEqual([]);
});

test('a wanted player turns themselves in at a processing room and is jailed for what they owe', async ({ player, server }) => {
  const c = watch(player.bot);
  await server.execute(`hs admin wanted ${player.username} add 2 20 0 Surrender ${player.username}`);
  await dbUntil('the charge', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Surrender ${player.username}'`, rows => rows[0][0] === '1');
  await server.execute(`tp ${player.username} 45 100 45`);
  await wait(800);

  const confirm = await open(player, '/hs surrender');
  expect(confirm.body.join('\n')).toMatch(/20m/);
  expect(leaksInDialog(confirm)).toEqual([]);
  const { press } = await import('../lib/dialogs.js');
  await press(player.bot, confirm.buttons[0]);

  await until('in the jail', () => inJail(player.bot), c, 8000);
  const row = await dbUntil('the jailing', `SELECT sentenceLengthMs, serving FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${uuidOf(player.bot)}'`, rows => rows.length === 1);
  expect(row).toEqual([['1200000', '1']]);
  expect(at(player.bot).y).toBeGreaterThan(90);
});

test('somebody with nothing against them has nothing to surrender for', async ({ player, server }) => {
  const c = watch(player.bot);
  await server.execute(`tp ${player.username} 45 100 45`);
  await wait(800);
  player.chat('/hs surrender');
  await chatLine(c, /You aren't wanted for anything, so there's nothing to answer for\./);
  await settle();
  expect(inJail(player.bot)).toBe(false);
  expect(c.dialogs.map(dialog => dialog.title)).toEqual([]);
  expect(leaksSeen(c)).toEqual([]);
});

/** Every slot a bot has filled, as "slot: item xcount" with the item's data, so a stack that came back changed shows. */
const kitOf = (bot: Bot): string[] => bot.inventory.slots
  .flatMap((item, slot) => item ? [`${slot}: ${item.name} x${item.count} ${JSON.stringify(componentsOf(item) ?? null)}`] : []);

test('a prisoner is given back every slot as it was, armour, offhand, enchantments and a shulker box with its contents', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await give(server, crook, 'minecraft:diamond_chestplate[minecraft:enchantments={"minecraft:protection":3}]', 'armor.chest');
  await give(server, crook, 'minecraft:shield', 'weapon.offhand');
  await give(server, crook, 'minecraft:diamond_sword[minecraft:enchantments={"minecraft:sharpness":4}]', 'hotbar.0');
  await give(server, crook, 'minecraft:shulker_box[minecraft:container=[{slot:0,item:{id:"minecraft:diamond",count:5}},{slot:3,item:{id:"minecraft:gold_ingot",count:7}}]]', 'inventory.4');
  await until('everything carried', () => kitOf(crook.bot).length === 4);
  const before = kitOf(crook.bot);
  const c = watch(crook.bot);

  await jail(player, crook, '10m', `Kit ${crook.username}`);

  expect(kitOf(crook.bot)).toEqual([]);
  expect(await chatLine(c, /Your belongings .* were logged into the property room/)).toMatch(/4 stacks/);
  player.chat(`/hs admin release ${crook.username} Kit back`);
  await chatLine(c, /Signed out of the property room: 4 stacks returned/);
  await until('every slot back', () => kitOf(crook.bot).length === 4, c);
  expect(kitOf(crook.bot)).toEqual(before);
  // Each stack came out as it went in: the enchantments and what the box holds are in the data compared.
  expect(before.filter(slot => slot.includes('"type":"enchantments"')).length).toBe(2);
  expect(before.find(slot => slot.includes('shulker_box'))).toMatch(/"itemCount":5.*"itemCount":7/);
  expect(leaksSeen(c)).toEqual([]);
});

test('a prisoner who dies in the cell comes back to it, and loses nothing they carried in', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await server.execute(`give ${crook.username} minecraft:diamond 3`);
  await until('the diamonds', () => carrying(crook.bot).length === 1);
  const c = watch(crook.bot);
  await jail(player, crook, '10m', `Dies with things ${crook.username}`);

  await server.execute(`kill ${crook.username}`);
  await respawn(crook.bot);
  await until('back in the jail', () => inJail(crook.bot), c, 8000);
  expect(carrying(crook.bot)).toEqual([]);
  expect(dbValue(`SELECT status FROM JailInventory WHERE playerUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('HELD');

  player.chat(`/hs admin release ${crook.username} Back`);
  await until('the diamonds back', () => carrying(crook.bot).join() === 'diamond x3', c, 8000);
});

test('a prisoner released with a full inventory has their things back in their own slots, and what that displaces is dropped at their feet, not lost', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`tp ${crook.username} 0 100 0`);
  await server.execute(`give ${crook.username} minecraft:diamond 3`);
  await until('the diamonds', () => carrying(crook.bot).length === 1);
  const c = watch(crook.bot);
  await jail(player, crook, '10m', `Full ${crook.username}`);
  // Every slot taken, the one the diamonds came out of included.
  const fill = [...Array(9).keys()].map(n => `hotbar.${n}`).concat([...Array(27).keys()].map(n => `inventory.${n}`));
  for (const slot of fill) await server.execute(`item replace entity ${crook.username} ${slot} with minecraft:cobblestone 64`);
  await until('a full inventory', () => crook.bot.inventory.items().length === 36, c);

  player.chat(`/hs admin release ${crook.username} Full`);

  await chatLine(c, /Signed out of the property room: 1 stack returned/);
  await until('the diamonds in their own slot', () => carrying(crook.bot).includes('diamond x3'), c);
  expect(carrying(crook.bot).filter(item => item === 'cobblestone x64').length).toBe(35);
  const dropped = `execute as ${crook.username} at @s if entity @e[type=item,distance=..4,nbt={Item:{id:"minecraft:cobblestone",count:64}}]`;
  try {
    await eventually('the displaced stack at their feet', async () => /passed/i.test(await server.execute(dropped)), 4000);
  } finally {
    // The jail is every later test's cell: a stack left on its floor is picked up by whoever is put there next.
    await server.execute(`execute as ${crook.username} at @s run kill @e[type=item,distance=..6]`);
  }
});
