import { test, expect } from '@plugwright/runner';
import { attacksOf, deathOf, face, give, idOf, rested, swing } from '../lib/combat.js';
import { casesAbout, casesAboutUntil, chatLine, dbValue, gather, settle, wait, watch } from '../lib/world.js';
import {
  lowerMaxHealth, lowerShield, placeAt, raiseShield, restoreMaxHealth,
} from '../lib/combat-melee.js';
import { cluesOf, selfDefenceOf } from '../lib/case-rows.js';

/**
 * Four things a real swing showed the plugin had wrong, each fixed since: a blow that took nothing
 * was written nowhere, the killer's weapon could be left out of the evidence, and Thorns was
 * written as a swing of the wearer's sword.
 */

test('a swing a shield blocked still counts as having struck first', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const defender = await createPlayer();
  const a = watch(attacker.bot);
  const spot = await gather(server, [attacker.username, defender.username]);
  await placeAt(server, defender, spot, -1.5, 0);
  await give(server, defender, 'minecraft:shield', 'weapon.offhand');
  await give(server, defender, 'minecraft:netherite_sword');
  await give(server, attacker, 'minecraft:iron_sword');
  await lowerMaxHealth(server, attacker, 8);

  await face(defender, attacker);
  await raiseShield(defender);
  await rested();
  const before = defender.bot.health;
  await swing(attacker, defender);
  await wait(300);
  expect(defender.bot.health).toBe(before);
  lowerShield(defender);
  await rested();
  await swing(defender, attacker);
  await chatLine(a, /You were killed/);
  await casesAboutUntil(attacker.username, 1);
  await restoreMaxHealth(server, attacker);

  expect(await selfDefenceOf(attacker.username)).toBe(true);
});

test('a swing that deals nothing through Resistance still counts as having struck first', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const defender = await createPlayer();
  const a = watch(attacker.bot);
  const spot = await gather(server, [attacker.username, defender.username]);
  await placeAt(server, defender, spot, -1.5, 0);
  await server.execute(`effect give ${defender.username} minecraft:resistance 30 4 true`);
  await give(server, defender, 'minecraft:netherite_sword');
  await give(server, attacker, 'minecraft:iron_sword');
  await lowerMaxHealth(server, attacker, 8);

  await rested();
  await swing(attacker, defender);
  await wait(300);
  expect(defender.bot.health).toBe(20);
  await rested();
  await swing(defender, attacker);
  await chatLine(a, /You were killed/);
  await casesAboutUntil(attacker.username, 1);
  await restoreMaxHealth(server, attacker);
  await server.execute(`effect clear ${defender.username}`);

  expect(await selfDefenceOf(attacker.username)).toBe(true);
});

test('the killer\'s weapon leaves evidence even when somebody else landed more blows first', async ({ server, createPlayer }) => {
  const first = await createPlayer();
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [first.username, killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await placeAt(server, killer, spot, -1.5, -1.5);
  await give(server, first, 'minecraft:wooden_sword');
  await give(server, killer, 'minecraft:iron_axe');

  // Four of four each, then the axe finishes it.
  for (let blow = 0; blow < 4; blow++) {
    await rested();
    await swing(first, victim);
  }
  await rested();
  await swing(killer, victim);
  await chatLine(v, /You were killed/);
  await casesAboutUntil(victim.username, 1);

  const rows = attacksOf(victim.username);
  expect(rows[rows.length - 1].answering).toBe(idOf(killer));
  expect(rows[rows.length - 1].wasLethal).toBe(true);
  expect(cluesOf(victim.username).map(clue => clue.owner)).toContain(idOf(killer));
});

test('Thorns hurting the swinger is not stored as a swing of the wearer\'s sword', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const wearer = await createPlayer();
  const a = watch(attacker.bot);
  const spot = await gather(server, [attacker.username, wearer.username]);
  await placeAt(server, wearer, spot, -1.5, 0);
  await give(server, wearer, 'minecraft:iron_chestplate[minecraft:enchantments={"minecraft:thorns":3}]', 'armor.chest');
  // A second piece, so a blow that lands is all but sure to be answered.
  await give(server, wearer, 'minecraft:iron_leggings[minecraft:enchantments={"minecraft:thorns":3}]', 'armor.legs');
  await give(server, attacker, 'minecraft:wooden_sword');
  await give(server, wearer, 'minecraft:netherite_sword');

  let thorns = 0;
  for (let blow = 0; blow < 8 && thorns === 0; blow++) {
    const before = attacker.bot.health;
    await rested();
    await swing(attacker, wearer);
    await wait(300);
    thorns = before - attacker.bot.health;
  }
  expect(thorns).toBeGreaterThan(0);
  await rested();
  await swing(wearer, attacker);
  await rested();
  await swing(wearer, attacker);
  await rested();
  await swing(wearer, attacker);
  await chatLine(a, /You were killed/);
  await casesAboutUntil(attacker.username, 1);

  // The hurt Thorns did, before the wearer ever swung: it was no blow of the sword in their hand.
  // Each piece answers on its own, so one blow can be answered twice, as two rows. Written as a
  // swing of the sword, the first row on the swinger would carry the sword and none would come first.
  const onAttacker = attacksOf(attacker.username).filter(row => row.victim === idOf(attacker));
  const firstSwordBlow = onAttacker.findIndex(row => row.weapon !== null);
  const thornsRows = onAttacker.slice(0, firstSwordBlow < 0 ? onAttacker.length : firstSwordBlow);
  expect(thornsRows.length).toBeGreaterThan(0);
  expect(thornsRows.reduce((sum, row) => sum + row.damage, 0)).toBeCloseTo(thorns, 3);
});

test('Thorns killing the swinger charges the wearer with nothing and opens no case', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const wearer = await createPlayer();
  const a = watch(attacker.bot);
  const spot = await gather(server, [attacker.username, wearer.username]);
  await placeAt(server, wearer, spot, -1.5, 0);
  const thorns = '[minecraft:enchantments={"minecraft:thorns":3}]';
  // Four pieces, so nearly every blow is answered. The wearer holds nothing and never swings.
  await give(server, wearer, `minecraft:diamond_helmet${thorns}`, 'armor.head');
  await give(server, wearer, `minecraft:diamond_chestplate${thorns}`, 'armor.chest');
  await give(server, wearer, `minecraft:diamond_leggings${thorns}`, 'armor.legs');
  await give(server, wearer, `minecraft:diamond_boots${thorns}`, 'armor.feet');
  await lowerMaxHealth(server, attacker, 3);

  // Bare fists deal 1 and the swinger has 3: it is Thorns that finishes them, which the death message says.
  let dead = false;
  const died = deathOf(attacker).then(() => { dead = true; });
  for (let blow = 0; blow < 10 && !dead; blow++) {
    await rested();
    if (!dead) await swing(attacker, wearer);
  }
  await died;
  await chatLine(a, /was killed while trying to hurt/);
  await restoreMaxHealth(server, attacker);

  // Nothing could be written in the time a case takes to arrive, so wait it out.
  await settle();
  expect(casesAbout(attacker.username)).toBe(0);
  expect(casesAbout(wearer.username)).toBe(0);
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${idOf(wearer)}'`)).toBe('0');
});
