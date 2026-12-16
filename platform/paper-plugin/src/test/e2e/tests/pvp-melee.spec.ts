import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { attacksOf, brawl, entityOf, face, give, idOf, rested, shoot, stop, swing } from '../lib/combat.js';
import { casesInFile } from '../lib/files.js';
import { latestCase, solveAndCharge } from '../lib/combat-brawls.js';
import { casesAbout, casesAboutUntil, chatLine, gather, leaksSeen, settle, spotWithRoom, until, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';
import type { StoredAttack } from '../lib/attacks.js';
import {
  criticalSwing, inAFight, lowerMaxHealth, lowerShield, placeAt, raiseShield, restoreMaxHealth,
} from '../lib/combat-melee.js';
import { cluesOf, selfDefenceOf } from '../lib/case-rows.js';

type Player = PlayerWrapper;

/**
 * Killings with a weapon in hand and a real swing: what the server works out for a blow, and what
 * the plugin stores of it.
 */

test('a killing by sword stores each swing with the sword, and marks the last', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await give(server, killer, 'minecraft:iron_sword');

  for (let blow = 0; blow < 4 && victim.bot.health > 0; blow++) {
    await rested();
    await swing(killer, victim);
  }
  await chatLine(v, /You were killed/);
  await casesAboutUntil(victim.username, 1);

  const blows = attacksOf(victim.username);
  expect(blows.length).toBe(4);
  // The last is what was left to take: twenty health, and eighteen already gone.
  expect(blows.map(blow => blow.damage)).toEqual([6, 6, 6, 2]);
  expect(blows.map(blow => blow.wasLethal)).toEqual([false, false, false, true]);
  expect(blows.every(blow => blow.hasWeapon && blow.attacker === idOf(killer) && blow.answering === idOf(killer))).toBe(true);
});

test('two bots left to fight it out end with one dead and one case', async ({ server, createPlayer }) => {
  const one = await createPlayer();
  const two = await createPlayer();
  await gather(server, [one.username, two.username]);
  await give(server, one, 'minecraft:diamond_sword');
  await give(server, two, 'minecraft:wooden_sword');

  const seen = [watch(one.bot), watch(two.bot)];
  await brawl(one, two);
  await brawl(two, one);
  const died = await Promise.race(seen.map((s, index) => chatLine(s, /You were killed/, 25000).then(() => index)));
  await stop(one);
  await stop(two);
  const [dead, alive] = died === 0 ? [one, two] : [two, one];
  await casesAboutUntil(dead.username, 1);

  const blows = attacksOf(dead.username);
  expect(blows.filter(blow => blow.wasLethal).length).toBe(1);
  expect(blows[blows.length - 1].attacker).toBe(idOf(alive));
  expect(blows[blows.length - 1].wasLethal).toBe(true);
  // Both swung, and every swing is in the case with its sword.
  expect(new Set(blows.map(blow => blow.attacker))).toEqual(new Set([idOf(one), idOf(two)]));
  expect(blows.every(blow => blow.hasWeapon && blow.wasHit)).toBe(true);
});

// ---------------------------------------------------------------- how much a swing dealt

/** Swings once, rested, and returns what the victim lost by it, as their own client was told. */
async function lostTo(attacker: Player, victim: Player, strike: (a: Player, v: Player) => Promise<void> = swing): Promise<number> {
  await rested();
  const before = victim.bot.health;
  await strike(attacker, victim);
  await wait(300);
  return before - victim.bot.health;
}

/** Starts noting whether a bot has died. A bot comes back at once, so its health cannot say. */
function deathOf(player: Player): { died: boolean } {
  const state = { died: false };
  player.bot.once('death', () => { state.died = true; });
  return state;
}

/** Kills a victim with rested swings and returns the stored rows of the case. */
async function swingUntilDead(attacker: Player, victim: Player, seen: Seen, most = 8): Promise<StoredAttack[]> {
  const death = deathOf(victim);
  for (let blow = 0; blow < most && !death.died; blow++) {
    await rested();
    await swing(attacker, victim);
  }
  await chatLine(seen, /You were killed/);
  await casesAboutUntil(victim.username, 1);
  return attacksOf(victim.username);
}

test('a swing before the cooldown has run out stores the less it really dealt', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await give(server, killer, 'minecraft:iron_sword');

  await rested();
  await swing(killer, victim);
  // Past the half second a hit victim shrugs off blows, and well short of the sword's cooldown.
  await wait(450);
  const before = victim.bot.health;
  await swing(killer, victim);
  await wait(300);
  const lost = before - victim.bot.health;
  const rows = await swingUntilDead(killer, victim, v);

  expect(lost).toBeGreaterThan(0);
  expect(lost).toBeLessThan(6);
  expect(rows[0].damage).toBe(6);
  expect(rows[1].damage).toBeCloseTo(lost, 3);
});

test('a hit on a victim in full armour stores what got through the armour', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  for (const [slot, item] of [['armor.head', 'diamond_helmet'], ['armor.chest', 'diamond_chestplate'], ['armor.legs', 'diamond_leggings'], ['armor.feet', 'diamond_boots']]) {
    await give(server, victim, `minecraft:${item}`, slot);
  }
  await lowerMaxHealth(server, victim, 6);
  await give(server, killer, 'minecraft:netherite_sword');

  const lost = await lostTo(killer, victim);
  const rows = await swingUntilDead(killer, victim, v);
  await restoreMaxHealth(server, victim);

  // Netherite deals eight; diamond armour lets about a quarter of it through.
  expect(lost).toBeGreaterThan(1);
  expect(lost).toBeLessThan(4);
  expect(rows[0].damage).toBeCloseTo(lost, 3);
  expect(rows.every(row => row.damage < 4)).toBe(true);
});

test('a hit on a victim with Resistance stores what got through it', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await server.execute(`effect give ${victim.username} minecraft:resistance 60 0 true`);
  await give(server, killer, 'minecraft:iron_sword');

  const rows = await swingUntilDead(killer, victim, v);
  // A fifth off each six.
  for (const row of rows.slice(0, 4)) expect(row.damage).toBeCloseTo(4.8, 3);
  expect(rows.length).toBe(5);
});

test('Strength adds to a swing and Weakness takes from it, and the stored damage says so', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await give(server, killer, 'minecraft:iron_sword');

  await server.execute(`effect give ${killer.username} minecraft:weakness 60 0 true`);
  await wait(200);
  await rested();
  await swing(killer, victim);
  await server.execute(`effect clear ${killer.username}`);
  await server.execute(`effect give ${killer.username} minecraft:strength 60 0 true`);
  await wait(200);
  const rows = await swingUntilDead(killer, victim, v);

  // Iron sword six; Weakness I takes four, Strength I adds three.
  expect(rows.map(row => row.damage)).toEqual([2, 9, 9]);
  expect(rows[2].wasLethal).toBe(true);
});

test('a critical hit stores the half as much again it dealt', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, killer, 'minecraft:iron_sword');

  // A jump does not always come down as a critical hit, so it is tried until one does, up to five
  // times. The victim is healed between tries, so no try kills and each takes all it deals.
  const lost: number[] = [];
  while (lost.length < 5 && !lost.includes(9)) {
    if (lost.length > 0) {
      await server.execute(`effect give ${victim.username} minecraft:instant_health 1 4 true`);
      await until(`${victim.username} healed`, () => victim.bot.health >= 20, v, 3000);
    }
    lost.push(await lostTo(killer, victim, criticalSwing));
  }
  const rows = await swingUntilDead(killer, victim, v);

  expect(lost).toContain(9);
  expect(rows.slice(0, lost.length).map(row => row.damage)).toEqual(lost);
  expect(rows.every(row => row.weapon === 'minecraft:iron_sword')).toBe(true);
});

test('a swing at a player in creative stores nothing and starts no fight', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  const a = watch(attacker.bot), v = watch(victim.bot);
  await gather(server, [attacker.username, victim.username]);
  await server.execute(`gamemode creative ${victim.username}`);
  await give(server, attacker, 'minecraft:iron_sword');
  await wait(300);

  await rested();
  await swing(attacker, victim);
  await rested();
  await swing(attacker, victim);
  await wait(800);

  expect(victim.bot.health).toBe(20);
  expect([...a.chat, ...v.chat].filter(line => /started a fight|is attacking you/.test(line))).toEqual([]);
  expect(await inAFight(attacker)).toBe(false);
  expect(await inAFight(victim)).toBe(false);
  await server.execute(`gamemode survival ${victim.username}`);
});

test('a swing at a player in spectator stores nothing and starts no fight', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  const a = watch(attacker.bot), v = watch(victim.bot);
  await gather(server, [attacker.username, victim.username]);
  await give(server, attacker, 'minecraft:iron_sword');
  const target = await face(attacker, victim);
  await server.execute(`gamemode spectator ${victim.username}`);
  await wait(500);

  await rested();
  attacker.bot.attack(target);
  await wait(800);

  expect([...a.chat, ...v.chat].filter(line => /started a fight|is attacking you/.test(line))).toEqual([]);
  expect(await inAFight(attacker)).toBe(false);
  await server.execute(`gamemode survival ${victim.username}`);
});

test('a swing where the server allows no pvp stores nothing and starts no fight', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  const a = watch(attacker.bot), v = watch(victim.bot);
  await gather(server, [attacker.username, victim.username]);
  await give(server, attacker, 'minecraft:iron_sword');
  // The setup step is held, not printed: a swing that finds no pvp rule off would pass for the wrong reason.
  // The rule is read back, since a refused command echoes its own text, "pvp" and "false" with it.
  await server.execute('gamerule pvp false');
  try {
    expect(String(await server.execute('gamerule pvp'))).toMatch(/currently set to:? false/i);
    await rested();
    await swing(attacker, victim);
    await wait(800);
  } finally {
    await server.execute('gamerule pvp true');
  }

  expect(victim.bot.health).toBe(20);
  expect([...a.chat, ...v.chat].filter(line => /started a fight|is attacking you/.test(line))).toEqual([]);
  expect(await inAFight(attacker)).toBe(false);
});

// ---------------------------------------------------------------- what the swing does around it

test('a sweep that catches a bystander is the swinger\'s hit on them, and tells them so', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  const bystander = await createPlayer();
  const a = watch(attacker.bot), b = watch(bystander.bot);
  const spot = await gather(server, [attacker.username, victim.username, bystander.username]);
  await placeAt(server, victim, spot, -2, 0);
  await placeAt(server, bystander, spot, -2, -1);
  await give(server, attacker, 'minecraft:iron_sword');
  await wait(500);

  const before = bystander.bot.health;
  await rested();
  await swing(attacker, victim);
  await wait(400);

  expect(before - bystander.bot.health).toBe(1);
  expect(await chatLine(b, /is attacking you/)).toContain(attacker.username);
  expect(a.chat.filter(line => /You started a fight with/.test(line)).join('\n')).toContain(bystander.username);
  expect(await inAFight(bystander)).toBe(true);
  expect(leaksSeen(b)).toEqual([]);
});

test('a bystander caught by a sweep who then kills the swinger acted in self-defence', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  const bystander = await createPlayer();
  const a = watch(attacker.bot);
  const spot = await gather(server, [attacker.username, victim.username, bystander.username]);
  await placeAt(server, victim, spot, -2, 0);
  await placeAt(server, bystander, spot, -2, -1);
  await give(server, attacker, 'minecraft:iron_sword');
  await give(server, bystander, 'minecraft:netherite_sword');
  await lowerMaxHealth(server, attacker, 8);
  await wait(500);

  await rested();
  await swing(attacker, victim);
  await rested();
  await swing(bystander, attacker);
  await chatLine(a, /You were killed/);
  await casesAboutUntil(attacker.username, 1);
  await restoreMaxHealth(server, attacker);

  const rows = attacksOf(attacker.username);
  const sweep = rows.find(row => row.victim === idOf(bystander));
  expect(sweep).toBeDefined();
  expect(sweep!.damage).toBe(1);
  expect(sweep!.answering).toBe(idOf(attacker));
  expect(sweep!.weapon).toBe('minecraft:iron_sword');
  expect(await selfDefenceOf(attacker.username)).toBe(true);
});

test('a swing with a Knockback sword on flat ground is stored once, as the hit it was', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  // Struck from the north, so the knock sends them south, away from the floor's nearest edge.
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, killer, spot, 0, -1.5);
  await lowerMaxHealth(server, victim, 10);
  await give(server, killer, 'minecraft:iron_sword[minecraft:enchantments={"minecraft:knockback":2}]');

  await rested();
  await swing(killer, victim);
  await wait(1500);
  await placeAt(server, victim, spot, 0, 0);
  await wait(300);
  await swingUntilDead(killer, victim, v);
  await restoreMaxHealth(server, victim);

  // A bot does not take the knock: the server sends it and the bot's own movement ignores it.
  // So this holds the swing, not the flight.
  const rows = attacksOf(victim.username);
  expect(rows.map(row => row.damageType)).toEqual(['WEAPON', 'WEAPON']);
  // Ten health: the second swing took the four that were left.
  expect(rows.map(row => row.damage)).toEqual([6, 4]);
});

// ---------------------------------------------------------------- Fire Aspect

test('a Fire Aspect burn is charged to the swinger tick by tick, and kills as theirs after they have gone', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await lowerMaxHealth(server, victim, 10);
  await give(server, killer, 'minecraft:iron_sword[minecraft:enchantments={"minecraft:fire_aspect":2}]');

  await rested();
  await swing(killer, victim);
  // Gone before the first tick of the burn.
  await server.execute(`tp ${killer.username} 45 100 45`);
  await chatLine(v, /You were killed/, 10000);
  await casesAboutUntil(victim.username, 1);
  await restoreMaxHealth(server, victim);

  const rows = attacksOf(victim.username);
  expect(rows[0].damageType).toBe('WEAPON');
  expect(rows[0].damage).toBe(6);
  const burns = rows.slice(1);
  expect(burns.length).toBeGreaterThanOrEqual(4);
  expect(burns.every(row => row.damageType === 'HAZARD' && row.damager === 'FIRE' && row.answering === idOf(killer))).toBe(true);
  expect(rows.map(row => row.wasLethal)).toEqual([...rows.slice(1).map(() => false), true]);
});

test('a burn a defender lit is judged in the life he lit it in: he dies, it kills his attacker, and he is cleared', async ({ server, createPlayer }) => {
  const dana = await createPlayer();
  const bob = await createPlayer();
  const d = watch(dana.bot), b = watch(bob.bot);
  const spot = await gather(server, [dana.username, bob.username]);
  await placeAt(server, bob, spot, -1.5, 0);
  // Her first blow is her fist. A sword an earlier test's dead left on the floor near the spot, picked
  // up as she arrived, killed Bob with it before he had lit anything.
  const [sx, , sz] = spot.split(' ').map(Number);
  await server.execute(`kill @e[type=minecraft:item,x=${sx},y=100,z=${sz},distance=..12]`);
  await server.execute(`clear ${dana.username}`);
  // Low enough that one punch leaves Bob at one heart and the next kills him, and that whatever Bob's
  // blade leaves Dana is less than the eight seconds his fire burns her for.
  await lowerMaxHealth(server, bob, 2);
  await lowerMaxHealth(server, dana, 8);
  await give(server, bob, 'minecraft:wooden_sword[minecraft:enchantments={"minecraft:fire_aspect":2}]');

  // Dana opens with her fist; Bob hits back and sets her alight; Dana kills Bob.
  await rested();
  await swing(dana, bob);
  expect(await chatLine(b, /is attacking you/)).toContain('bare hands');
  await until(`${bob.username} hurt`, () => bob.bot.health < 2, b, 3000);
  await rested();
  await swing(bob, dana);
  await until(`${dana.username} burning and hurt`, () => dana.bot.health < 8, d, 3000);
  await wait(500);
  await swing(dana, bob);
  await chatLine(b, /You were killed/, 6000);
  // His fire finishes her after he has died.
  await chatLine(d, /You were killed/, 12000);
  await casesAboutUntil(dana.username, 1);
  await restoreMaxHealth(server, dana);
  await restoreMaxHealth(server, bob);

  const all = attacksOf(dana.username);
  expect(all.every(row => row.attackerLife !== null && row.victimSideLife !== null)).toBe(true);
  // The life Dana's blow ended is Bob's side's life on it.
  const hisDeath = all.find(row => row.victim === idOf(bob) && row.wasLethal);
  expect(hisDeath).toBeDefined();
  const hisLife = hisDeath!.victimSideLife;
  const rows = all.filter(row => row.victim === idOf(dana));
  const his = rows.filter(row => row.answering === idOf(bob));
  // His blade and every tick of the fire it lit, those after his death too, are of the life she ended.
  expect(his.every(row => row.attackerLife === hisLife)).toBe(true);
  const afterHisDeath = his.filter(row => row.at > hisDeath!.at);
  expect(afterHisDeath.length).toBeGreaterThan(0);
  expect(afterHisDeath.every(row => row.damageType === 'HAZARD' && row.damager === 'FIRE')).toBe(true);
  expect(rows.filter(row => row.wasLethal).map(row => row.attackerLife)).toEqual([hisLife]);
  // Dana dies once: every hit on her lands on one life of hers.
  expect(new Set(rows.map(row => row.victimSideLife)).size).toBe(1);
  expect(await selfDefenceOf(dana.username)).toBe(true);
  const murder = await latestCase(dana.username);
  expect(await solveAndCharge(server, murder.id)).toEqual([]);
});

test('a Fire Aspect burn put out in water is over: a fire they walk into later is nobody\'s', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  const [x, y, z] = spot.split(' ').map(Number);
  await placeAt(server, victim, spot, -1.5, 0);
  await lowerMaxHealth(server, victim, 10);
  await give(server, killer, 'minecraft:iron_sword[minecraft:enchantments={"minecraft:fire_aspect":2}]');

  await rested();
  await swing(killer, victim);
  // Straight into water, which puts the fire out.
  await server.execute(`setblock ${x - 2} ${y} ${z + 2} minecraft:water`);
  await server.execute(`tp ${victim.username} ${x - 2} ${y} ${z + 2}`);
  await wait(1500);
  await server.execute(`setblock ${x - 2} ${y} ${z + 2} minecraft:air`);
  await server.execute(`tp ${killer.username} 45 100 45`);
  // Well past the moment a hazard would count as the hitter's doing, then into a fire.
  await wait(3000);
  await server.execute(`setblock ${x - 2} ${y} ${z - 2} minecraft:fire`);
  await server.execute(`tp ${victim.username} ${x - 2} ${y} ${z - 2}`);
  await chatLine(v, /You were killed/, 15000);
  await casesAboutUntil(victim.username, 1);
  await server.execute(`setblock ${x - 2} ${y} ${z - 2} minecraft:air`);
  await restoreMaxHealth(server, victim);

  const rows = attacksOf(victim.username);
  const charged = rows.filter(row => row.answering === idOf(killer));
  // The swing, and at most the one tick of the burn before the water. Everything after is the
  // fire's, and nobody's: the fire killed him, so there is at least the killing blow.
  expect(charged.length).toBeGreaterThan(0);
  expect(charged.length).toBeLessThanOrEqual(2);
  const afterwards = rows.filter(row => row.answering !== idOf(killer));
  expect(afterwards.length).toBeGreaterThan(0);
  expect(afterwards.every(row => row.answering === null)).toBe(true);
  expect(rows.slice(0, charged.length)).toEqual(charged);
  expect(rows[rows.length - 1].wasLethal).toBe(true);
  // The swing was still a fair share of it.
  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

// ---------------------------------------------------------------- shields and totems

test('an axe that knocks a shield down is stored as a swing that did not land, and then the one that does', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, victim, 'minecraft:shield', 'weapon.offhand');
  await lowerMaxHealth(server, victim, 9);
  await give(server, killer, 'minecraft:iron_axe');
  let cooldown = false;
  victim.bot._client.on('set_cooldown', () => { cooldown = true; });

  // Facing the axe, so the shield is between them.
  await face(victim, killer);
  await raiseShield(victim);
  await rested();
  const before = victim.bot.health;
  await swing(killer, victim);
  await wait(300);
  const lostToTheBlock = before - victim.bot.health;
  await until('the shield knocked down', () => cooldown, undefined, 2000);
  await rested();
  await swing(killer, victim);
  await chatLine(v, /You were killed/);
  lowerShield(victim);
  await casesAboutUntil(victim.username, 1);
  await restoreMaxHealth(server, victim);

  expect(lostToTheBlock).toBe(0);
  const rows = attacksOf(victim.username);
  expect(rows.map(row => [row.damageType, row.damage, row.weapon, row.wasLethal])).toEqual([['WEAPON', 0, 'minecraft:iron_axe', false], ['WEAPON', 9, 'minecraft:iron_axe', true]]);
  expect(rows.map(row => row.wasHit)).toEqual([false, true]);
});

test('a totem that saves the victim leaves the saved hit unmarked, and the blow that kills them is the one marked', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, victim, 'minecraft:totem_of_undying', 'weapon.offhand');
  await lowerMaxHealth(server, victim, 8);
  await give(server, killer, 'minecraft:netherite_sword');

  await rested();
  await swing(killer, victim);
  await until('the totem used', () => !victim.bot.inventory.slots[45], undefined, 3000);
  await wait(500);
  expect(victim.bot.health).toBeGreaterThan(0);
  expect(casesAbout(victim.username)).toBe(0);
  const death = deathOf(victim);
  for (let blow = 0; blow < 6 && !death.died; blow++) {
    await placeAt(server, victim, spot, -1.5, 0);
    await rested();
    await swing(killer, victim);
  }
  await chatLine(v, /You were killed/);
  await casesAboutUntil(victim.username, 1);
  await restoreMaxHealth(server, victim);

  const rows = attacksOf(victim.username);
  expect(rows.length).toBeGreaterThanOrEqual(2);
  expect(rows[0].damage).toBe(8);
  expect(rows.map(row => row.wasLethal)).toEqual([...rows.slice(1).map(() => false), true]);
  expect(v.chat.filter(line => /You were killed/.test(line)).length).toBe(1);
});

// ---------------------------------------------------------------- Thorns

/** Swings at a victim in Thorns armour until it hurts the swinger back, and returns how often it took. */
async function swingUntilThorns(attacker: Player, victim: Player): Promise<number> {
  for (let blow = 1; blow <= 8; blow++) {
    const before = attacker.bot.health;
    await rested();
    await swing(attacker, victim);
    await wait(300);
    if (attacker.bot.health < before) return blow;
  }
  throw new Error('Thorns never hurt the swinger in eight swings');
}

test('a swinger hurt by Thorns and then killed by the wearer was killed in self-defence', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const wearer = await createPlayer();
  const a = watch(attacker.bot), w = watch(wearer.bot);
  const spot = await gather(server, [attacker.username, wearer.username]);
  await placeAt(server, wearer, spot, -1.5, 0);
  await give(server, wearer, 'minecraft:iron_chestplate[minecraft:enchantments={"minecraft:thorns":3}]', 'armor.chest');
  // A second piece, so a blow that lands is all but sure to be answered.
  await give(server, wearer, 'minecraft:iron_leggings[minecraft:enchantments={"minecraft:thorns":3}]', 'armor.legs');
  await give(server, attacker, 'minecraft:wooden_sword');
  await give(server, wearer, 'minecraft:netherite_sword');

  await swingUntilThorns(attacker, wearer);
  for (let blow = 0; blow < 4 && attacker.bot.health > 0; blow++) {
    await rested();
    await swing(wearer, attacker);
  }
  await chatLine(a, /You were killed/);
  await casesAboutUntil(attacker.username, 1);

  expect(await selfDefenceOf(attacker.username)).toBe(true);
  // Told once each, as the one who started it and the one attacked.
  expect(a.chat.filter(line => /You started a fight/.test(line)).length).toBe(1);
  expect(w.chat.filter(line => /You started a fight/.test(line))).toEqual([]);
});

// ---------------------------------------------------------------- weapons and evidence

test('a killing with bare fists leaves the unarmed evidence and still opens a case', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const k = watch(killer.bot), v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await lowerMaxHealth(server, victim, 3);
  // Nothing in hand: a bot can join holding what its name held before.
  await server.execute(`clear ${killer.username}`);
  await until(`${killer.username} empty-handed`, () => !killer.bot.heldItem);

  const rows = await swingUntilDead(killer, victim, v);
  await restoreMaxHealth(server, victim);

  expect(rows.map(row => [row.damageType, row.damage, row.weapon])).toEqual([['WEAPON', 1, null], ['WEAPON', 1, null], ['WEAPON', 1, null]]);
  expect(cluesOf(victim.username).map(({ name, owner }) => ({ name, owner }))).toEqual([{ name: 'Chipped tooth', owner: idOf(killer) }]);
  expect(await chatLine(k, /You started a fight with/)).toContain('bare hands');
  expect(await chatLine(v, /is attacking you/)).toContain('bare hands');
  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('two attackers with different weapons each have their own weapon on their hits, and both are named', async ({ player, server, createPlayer }) => {
  const swordsman = await createPlayer();
  const axeman = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [swordsman.username, axeman.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await placeAt(server, axeman, spot, -1.5, -1.5);
  await give(server, swordsman, 'minecraft:iron_sword');
  await give(server, axeman, 'minecraft:iron_axe');

  await rested();
  await swing(swordsman, victim);
  await rested();
  await swing(axeman, victim);
  await rested();
  await swing(swordsman, victim);
  await chatLine(v, /You were killed/);
  await casesAboutUntil(victim.username, 1);

  // The swordsman's sweep catches the axeman beside the victim: a hit of its own, on him.
  const rows = attacksOf(victim.username).filter(row => row.victim === idOf(victim));
  expect(rows.map(row => [row.answering, row.weapon, row.damage])).toEqual([
    [idOf(swordsman), 'minecraft:iron_sword', 6],
    [idOf(axeman), 'minecraft:iron_axe', 9],
    // The five that were left of twenty.
    [idOf(swordsman), 'minecraft:iron_sword', 5],
  ]);
  expect(rows.map(row => row.wasLethal)).toEqual([false, false, true]);
  expect(new Set(cluesOf(victim.username).map(clue => clue.owner))).toEqual(new Set([idOf(swordsman), idOf(axeman)]));
  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, swordsman.username)).toEqual([`${victim.username} Murder | Suspect`]);
  expect(await casesInFile(player, axeman.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('an attacker who changes weapon mid-fight has each hit stored with what was in hand for it', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, killer, 'minecraft:stone_sword');

  await rested();
  await swing(killer, victim);
  await give(server, killer, 'minecraft:iron_axe');
  await rested();
  await swing(killer, victim);
  await give(server, killer, 'minecraft:diamond_sword');
  const rows = await swingUntilDead(killer, victim, v);

  expect(rows.map(row => row.weapon)).toEqual(['minecraft:stone_sword', 'minecraft:iron_axe', 'minecraft:diamond_sword']);
  // The last is the six that were left of twenty.
  expect(rows.map(row => row.damage)).toEqual([5, 9, 6]);
});

test('a trident swung in hand is a melee hit with the trident', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, killer, 'minecraft:trident');

  const rows = await swingUntilDead(killer, victim, v);

  expect(rows.map(row => [row.damageType, row.damage, row.weapon])).toEqual([
    ['WEAPON', 9, 'minecraft:trident'], ['WEAPON', 9, 'minecraft:trident'], ['WEAPON', 2, 'minecraft:trident'],
  ]);
  expect(cluesOf(victim.username).map(clue => clue.name)).toContain('Blood');
});

test('a trident thrown is a shot, not a melee hit', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username], spotWithRoom(6));
  await placeAt(server, victim, spot, -5, 0);
  await lowerMaxHealth(server, victim, 8);
  await give(server, killer, 'minecraft:trident');

  await shoot(killer, victim, 900);
  await chatLine(v, /You were killed/, 6000);
  await casesAboutUntil(victim.username, 1);
  await restoreMaxHealth(server, victim);

  const rows = attacksOf(victim.username);
  expect(rows.map(row => [row.damageType, row.weapon, row.wasLethal])).toEqual([['PROJECTILE', 'minecraft:trident', true]]);
});

test('a mace smash from above is one melee hit with the mace, for all it dealt', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1, 0);
  await give(server, killer, 'minecraft:mace');
  await wait(1800);

  await placeAt(server, killer, spot, 0, 0, 5);
  await wait(100);
  const target = await entityOf(killer.bot, victim);
  await until(`${killer.username} near the victim`, () => killer.bot.entity.position.y < target.position.y + 2.5, undefined, 3000);
  await killer.bot.lookAt(target.position.offset(0, 1, 0), true);
  killer.bot.attack(target);
  await chatLine(v, /You were killed/, 4000);
  await casesAboutUntil(victim.username, 1);

  const rows = attacksOf(victim.username);
  expect(rows.map(row => [row.damageType, row.weapon, row.wasLethal])).toEqual([['WEAPON', 'minecraft:mace', true]]);
  // A mace in hand deals six; the smash is everything past that.
  expect(rows[0].damage).toBeGreaterThan(6);
  // The smash takes the fall: the mace's wielder lands unhurt.
  expect(killer.bot.health).toBe(20);
});

// ---------------------------------------------------------------- what the players are told

test('a sword fight tells the attacker and the victim how it started, with the sword, and leaks nothing', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const k = watch(killer.bot), v = watch(victim.bot);
  const spot = await gather(server, [killer.username, victim.username]);
  await placeAt(server, victim, spot, -1.5, 0);
  await give(server, killer, 'minecraft:iron_sword');
  await give(server, victim, 'minecraft:stone_sword');

  await rested();
  await swing(killer, victim);
  await rested();
  await swing(victim, killer);
  await swingUntilDead(killer, victim, v);
  await settle();

  const toKiller = k.chat.filter(line => /started a fight|is attacking you/.test(line));
  expect(toKiller.length).toBe(1);
  expect(toKiller[0]).toMatch(new RegExp(`You started a fight with ${victim.username} using (their|your) iron sword\\.`, 'i'));
  const toVictim = v.chat.filter(line => /started a fight|is attacking you/.test(line));
  expect(toVictim.length).toBe(1);
  expect(toVictim[0]).toContain(`${killer.username} is attacking you using their iron sword! You may defend yourself.`);
  expect(await chatLine(v, /You were killed/)).toMatch(/Report it with \/911/);
  expect([...leaksSeen(k), ...leaksSeen(v)]).toEqual([]);
});
