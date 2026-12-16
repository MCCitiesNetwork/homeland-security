import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { attacksOf, face, idOf } from '../lib/combat.js';
import {
  aimThrough, armToShoot, ARROW, aside, bodyOf, shootDead, deathOf, fireCrossbow, leaveAt, lineUp, loadCrossbow, loose, names, row,
  shootAt, SNOWBALL, SPLASH_POTION, startDuel, sweep, throwAt, throwTrident, hurtBelow,
} from '../lib/combat-ranged.js';
import { casesInFile, follow, open } from '../lib/files.js';
import { casesAbout, casesAboutUntil, chatLine, hit, leaksSeen, settle, until, wait, watch } from '../lib/world.js';
import { cluesOf, selfDefenceOf } from '../lib/case-rows.js';

type Console = { execute(command: string): Promise<unknown> };

/**
 * Killings and fights at range: a bow, a crossbow, a trident, thrown things and potions. What the
 * server works out for a shot, and what the plugin stores of it: who answers for it, what it was
 * fired with, and whether a shot that hit nobody is written at all.
 */

type Bot = PlayerWrapper;

// ---------------------------------------------------------------- bows

test('an arrow from a full draw is stored as a shot with the bow and the arrow, the shooter answering for it', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const a = watch(archer.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 9]]);
  await armToShoot(server, archer, 'minecraft:bow');

  await shootDead(archer, victim);
  await casesAboutUntil(victim.username, 1);

  const hits = attacksOf(victim.username);
  expect(hits.length).toBeGreaterThanOrEqual(2);
  // Each took at least six but the last, which took what was left.
  expect(hits.every(h => h.damageType === 'PROJECTILE' && h.wasHit)).toBe(true);
  expect(hits.slice(0, -1).every(h => h.damage >= 6)).toBe(true);
  expect(hits.every(h => names(h.weaponText, 'bow') && names(h.projectileText, 'arrow'))).toBe(true);
  expect(hits.every(h => h.attacker === idOf(archer) && h.answering === idOf(archer) && h.lawful === false)).toBe(true);
  // How far it came: from where it was fired to the victim, the nine blocks between them.
  expect(hits.every(h => h.distance !== null && h.distance > 8 && h.distance < 10.5)).toBe(true);
  expect(hits.map(h => h.wasLethal)).toEqual([...hits.slice(1).map(() => false), true]);

  expect(await chatLine(a, /You started a fight with/)).toMatch(new RegExp(`${victim.username} using your bow from 9\\.\\d blocks away`));
  expect(await chatLine(v, /is attacking you/)).toMatch(/using their bow from 9\.\d blocks away! You may defend yourself/);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
  await sweep(server);
});

test('a killing by arrow names the shooter and leaves the bow and the arrow at the scene', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 9]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await leaveAt(server, victim, 4);

  await shootDead(archer, victim);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, archer.username)).toEqual([`${victim.username} Murder | Suspect`]);
  // One clue for the bow and one for the arrow, each laid as the arrow clue the server ships, and
  // each the archer's.
  const clues = await until('the clues laid at the scene', () => { const c = cluesOf(victim.username); return c.length >= 2 ? c : undefined; });
  expect(clues.length).toBe(2);
  expect(clues.every(c => c.owner === idOf(archer) && names(c.item, 'arrow'))).toBe(true);
  await sweep(server);
});

test('a half-drawn bow lands a weaker arrow, still stored as the shooter\'s shot', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 5]]);
  await armToShoot(server, archer, 'minecraft:bow');

  await shootAt(archer, victim, 8);
  await hurtBelow(victim, 20, 'the half-drawn arrow');
  await wait(700);
  await hit(server, archer.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  const [shot] = attacksOf(victim.username);
  expect(shot.damageType).toBe('PROJECTILE');
  expect(shot.wasHit).toBe(true);
  expect(shot.damage).toBeGreaterThan(0);
  expect(shot.damage).toBeLessThanOrEqual(3);
  expect(shot.answering).toBe(idOf(archer));
  expect(names(shot.weaponText, 'bow')).toBe(true);
  await sweep(server);
});

// ---------------------------------------------------------------- misses

test('an arrow that passes close beside a player is a missed shot, and no share of their killing', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const killer = await createPlayer();
  const a = watch(archer.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  // Close, so the arrow passes them in its first tick of flight: see the findings spec for why.
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 2.5], [killer.username, shooterX + 2.5]]);
  await server.execute(`tp ${killer.username} ${shooterX + 3} 100 ${z - 2.5}`);
  await armToShoot(server, archer, 'minecraft:bow');

  await shootAt(archer, victim, 22, { x: 0, y: 0, z: -1.2 });
  expect(await chatLine(a, /You started a fight with/)).toContain(`${victim.username} using your bow from`);
  expect(await chatLine(v, /is attacking you/)).toContain(`${archer.username} is attacking you using their bow`);
  expect(victim.bot.health).toBe(20);

  await hit(server, killer.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);
  const hits = attacksOf(victim.username);
  const miss = hits.find(h => h.attacker === idOf(archer));
  expect(miss).toBeDefined();
  expect(miss!.damageType).toBe('PROJECTILE');
  expect(miss!.wasHit).toBe(false);
  expect(miss!.damage).toBe(0);
  expect(miss!.wasLethal).toBe(false);
  expect(miss!.answering).toBe(idOf(archer));
  expect(hits.filter(h => h.wasLethal).map(h => h.attacker)).toEqual([idOf(killer)]);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, archer.username)).toEqual([]);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
  await sweep(server);
});

test('an arrow that goes nowhere near anybody is written nowhere and tells nobody', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const a = watch(archer.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 9]]);
  await armToShoot(server, archer, 'minecraft:bow');

  // Seven blocks wide of them, into the floor.
  await loose(archer, { x: shooterX + 9.5, y: 99.5, z: z + 0.5 - 7 });
  await settle();
  expect([...a.chat, ...v.chat].filter(line => /fight|attacking/.test(line))).toEqual([]);

  await hit(server, archer.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);
  expect(attacksOf(victim.username).map(h => h.damageType)).toEqual(['WEAPON']);
  await sweep(server);
});

test('two misses past the same player within a second are one missed shot', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  // A snowball flies a block and a half a tick, and a player is only judged a target while that
  // first tick's flight reaches past them: see the findings spec.
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 1.25]]);
  await armToShoot(server, thrower, 'minecraft:snowball', '', 1);
  await server.execute(`give ${thrower.username} minecraft:snowball 8`);
  await wait(300);

  const beside = async () => throwAt(thrower, await bodyOf(thrower, victim, { x: 0, y: 0, z: -1.0 }), SNOWBALL);
  await beside();
  await beside();
  // Well past the second in which another miss at them adds nothing.
  await wait(1600);
  await beside();
  await wait(1200);
  expect(victim.bot.health).toBe(20);

  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);
  const misses = attacksOf(victim.username).filter(h => !h.wasHit);
  expect(misses.length).toBe(2);
  expect(misses.every(h => h.attacker === idOf(thrower) && names(h.projectileText, 'snowball'))).toBe(true);
  await sweep(server);
});

test('somebody shot at and missed who kills the shooter acted in self-defence', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const target = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [target.username, shooterX + 2.5]]);
  await armToShoot(server, archer, 'minecraft:bow');
  const t = watch(target.bot);

  await shootAt(archer, target, 22, { x: 0, y: 0, z: -1.2 });
  await chatLine(t, /is attacking you/);
  expect(target.bot.health).toBe(20);
  await hit(server, target.username, archer.username, 100);
  await casesAboutUntil(archer.username, 1);

  const hits = attacksOf(archer.username);
  expect(hits[0].attacker).toBe(idOf(archer));
  expect(hits[0].wasHit).toBe(false);
  expect(await selfDefenceOf(archer.username)).toBe(true);
  await sweep(server);
});

test('the missed shots screen and command count the shots judged', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const target = await createPlayer();
  await aside(server, player);
  await player.makeOp();
  const staff = watch(player.bot);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [target.username, shooterX + 2.5]]);
  await armToShoot(server, archer, 'minecraft:bow');

  const judged = async () => {
    staff.chat.length = 0;
    player.chat('/hs admin shots');
    return Number(/Shots judged since boot: (\d+)/.exec(await chatLine(staff, /Shots judged since boot/))![1]);
  };
  const before = await judged();
  await shootAt(archer, target, 22, { x: 0, y: 0, z: -1.2 });
  await wait(1500);
  const after = await judged();
  expect(after).toBeGreaterThan(before);
  expect(staff.chat.join('\n')).toMatch(/Dropped - cooldown: \d+, tick cap: \d+, queue full: \d+/);

  const screen = await follow(player, await follow(player, await open(player, '/hs'), 'Admin Tools'), 'Missed Shots');
  expect(screen.title).toMatch(/Missed Shots/);
  const body = screen.body.join('\n');
  expect(body).toContain('Firearms plugin: none');
  expect(Number(/Shots judged since boot: (\d+)/.exec(body)![1])).toBeGreaterThanOrEqual(after);
  expect(screen.buttons.map(b => b.label)).toContain('Refresh');
  expect(leaksSeen(staff)).toEqual([]);
  await sweep(server);
});

// ---------------------------------------------------------------- fire and lasting harm

test('a flaming arrow\'s burn is the shooter\'s until it ends, and a death in it names them', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 5]]);
  await armToShoot(server, archer, 'minecraft:bow[enchantments={"minecraft:flame":1}]');
  await leaveAt(server, victim, 4);

  const dead = deathOf(victim);
  // A weak arrow, two points at most, so the burn and not the arrow does the killing.
  await shootAt(archer, victim, 6);
  await dead;
  await casesAboutUntil(victim.username, 1);

  const hits = attacksOf(victim.username).filter(h => h.damageType !== 'ANONYMOUS');
  expect(hits[0].damageType).toBe('PROJECTILE');
  expect(hits[0].wasLethal).toBe(false);
  const burns = hits.slice(1);
  expect(burns.length).toBeGreaterThanOrEqual(1);
  expect(burns.every(h => h.damageType === 'HAZARD' && h.damager === 'FIRE' && h.answering === idOf(archer))).toBe(true);
  expect(burns[burns.length - 1].wasLethal).toBe(true);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, archer.username)).toEqual([`${victim.username} Murder | Suspect`]);
  await sweep(server);
});

test('a wither arrow\'s withering is the shooter\'s, and a death by it names them', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 5]]);
  // An arrow's effect lasts an eighth of what it carries: this is ten seconds of Wither II.
  await armToShoot(server, archer, 'minecraft:bow', 'minecraft:tipped_arrow[potion_contents={custom_effects:[{id:"minecraft:wither",amplifier:1,duration:1600}]}]', 4);
  await leaveAt(server, victim, 4);

  const dead = deathOf(victim, 12000);
  await shootAt(archer, victim, 6);
  await dead;
  await casesAboutUntil(victim.username, 1);

  const hits = attacksOf(victim.username).filter(h => h.damageType !== 'ANONYMOUS');
  expect(hits[0].damageType).toBe('PROJECTILE');
  expect(names(hits[0].projectileText, 'tipped_arrow')).toBe(true);
  const withering = hits.slice(1);
  expect(withering.length).toBeGreaterThanOrEqual(1);
  expect(withering.every(h => h.damageType === 'HAZARD' && h.damager === 'WITHER' && h.answering === idOf(archer))).toBe(true);
  expect(withering[withering.length - 1].wasLethal).toBe(true);
  await sweep(server);
});

// ---------------------------------------------------------------- other launchers

test('a crossbow bolt is stored with the crossbow, and its killing names the shooter', async ({ player, server, createPlayer }) => {
  const shooter = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[shooter.username, shooterX], [victim.username, shooterX + 9]]);
  await armToShoot(server, shooter, 'minecraft:crossbow');
  await leaveAt(server, victim, 4);

  await loadCrossbow(shooter);
  const dead = deathOf(victim);
  await fireCrossbow(shooter, await bodyOf(shooter, victim));
  await dead;
  await casesAboutUntil(victim.username, 1);

  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.damageType).toBe('PROJECTILE');
  expect(names(shot.weaponText, 'crossbow')).toBe(true);
  expect(names(shot.projectileText, 'arrow')).toBe(true);
  expect(shot.answering).toBe(idOf(shooter));
  await sweep(server);
});

test('a thrown trident is stored as a shot by its thrower', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 7]]);
  await armToShoot(server, thrower, 'minecraft:trident', '');
  await leaveAt(server, victim, 4);

  const dead = deathOf(victim);
  await throwTrident(thrower, await bodyOf(thrower, victim));
  await dead;
  await casesAboutUntil(victim.username, 1);

  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.damageType).toBe('PROJECTILE');
  expect(names(shot.projectileText, 'trident')).toBe(true);
  expect(shot.answering).toBe(idOf(thrower));
  await sweep(server);
});

test('a snowball or an egg that hits deals nothing and is written as a miss that starts a fight', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const a = watch(thrower.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 5]]);
  await armToShoot(server, thrower, 'minecraft:snowball', '', 1);

  await throwAt(thrower, await bodyOf(thrower, victim), SNOWBALL);
  expect(await chatLine(a, /You started a fight with/)).toMatch(new RegExp(`${victim.username} using your snowball from \\d`, 'i'));
  await chatLine(v, /is attacking you/);
  await armToShoot(server, thrower, 'minecraft:egg', '', 1);
  await wait(1200);
  await throwAt(thrower, await bodyOf(thrower, victim), SNOWBALL);
  await wait(800);
  expect(victim.bot.health).toBe(20);

  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);
  const harmless = attacksOf(victim.username).filter(h => !h.wasHit);
  expect(harmless.map(h => names(h.projectileText, 'snowball') ? 'snowball' : names(h.projectileText, 'egg') ? 'egg' : '?')).toEqual(['snowball', 'egg']);
  expect(harmless.every(h => h.damage === 0 && !h.wasLethal && h.answering === idOf(thrower))).toBe(true);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
  await sweep(server);
});

test('a firework shot from a crossbow that bursts on a player is the shooter\'s hit', async ({ player, server, createPlayer }) => {
  const shooter = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[shooter.username, shooterX], [victim.username, shooterX + 7]]);
  await armToShoot(server, shooter, 'minecraft:crossbow', '');
  await server.execute(`item replace entity ${shooter.username} weapon.offhand with minecraft:firework_rocket[fireworks={flight_duration:3,explosions:[{shape:"large_ball",colors:[I;16711680]},{shape:"star",colors:[I;255]}]}] 4`);
  await wait(300);
  await leaveAt(server, victim, 3);

  await loadCrossbow(shooter);
  const dead = deathOf(victim);
  await fireCrossbow(shooter, await bodyOf(shooter, victim), { speed: 1.6, gravity: 0, drag: 1 });
  await dead;
  await casesAboutUntil(victim.username, 1);

  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.answering).toBe(idOf(shooter));
  expect(shot.damageType).toBe('PROJECTILE');
  expect(names(shot.weaponText, 'crossbow')).toBe(true);
  await sweep(server);
});

// ---------------------------------------------------------------- potions

test('a splash potion of harming thrown at somebody is the thrower\'s hit', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const a = watch(thrower.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:harming"}]', '');

  await throwAt(thrower, await bodyOf(thrower, victim), SPLASH_POTION);
  await hurtBelow(victim, 20, 'the potion');
  await chatLine(v, /is attacking you/);
  await wait(700);
  expect(thrower.bot.health).toBe(20);
  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  const [splash] = attacksOf(victim.username);
  expect(splash.damageType).toBe('PROJECTILE');
  expect(splash.wasHit).toBe(true);
  expect(splash.damage).toBeGreaterThan(0);
  expect(splash.answering).toBe(idOf(thrower));
  expect(names(splash.projectileText, 'splash_potion')).toBe(true);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
  await sweep(server);
});

test('a harming potion that also splashes its thrower is their own business, and the one it hurt defends themselves', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const other = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [other.username, shooterX + 2]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:harming"}]', '');

  // At the floor between the two of them.
  await throwAt(thrower, { x: shooterX + 1.5, y: 99.9, z: z + 0.5 }, SPLASH_POTION);
  await hurtBelow(other, 20, 'the potion on the other');
  await hurtBelow(thrower, 20, 'the potion on the thrower');
  await wait(700);
  await hit(server, other.username, thrower.username, 100);
  await casesAboutUntil(thrower.username, 1);

  const hits = attacksOf(thrower.username);
  // The thrower's own splash is in no row; the other's is the opening blow.
  expect(hits.filter(h => h.victim === idOf(thrower) && h.answering === idOf(thrower))).toEqual([]);
  expect(hits[0].victim).toBe(idOf(other));
  expect(hits[0].answering).toBe(idOf(thrower));
  expect(await selfDefenceOf(thrower.username)).toBe(true);
  await sweep(server);
});

test('each hurt of a splash poison is its thrower\'s while it runs, and stored as poison', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:poison"}]', '');

  await throwAt(thrower, await bodyOf(thrower, victim), SPLASH_POTION);
  await hurtBelow(victim, 18, 'two hurts of poison', 5000);
  await chatLine(v, /is attacking you/);
  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  const poison = attacksOf(victim.username).filter(h => h.damageType === 'HAZARD');
  expect(poison.length).toBeGreaterThanOrEqual(2);
  expect(poison.every(h => h.damager === 'POISON' && h.answering === idOf(thrower) && h.damage === 1 && h.wasHit)).toBe(true);
  expect(poison.every(h => names(h.weaponText, 'splash_potion'))).toBe(true);
  expect(leaksSeen(v)).toEqual([]);
  await sweep(server);
});

test('drinking milk ends a poison, and magic after it is nobody\'s', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:poison"}]', '');

  await throwAt(thrower, await bodyOf(thrower, victim), SPLASH_POTION);
  await hurtBelow(victim, 20, 'the poison', 5000);
  // While the poison runs, plain magic damage is read as the poison.
  await wait(700);
  await server.execute(`damage ${victim.username} 2 minecraft:magic`);
  await wait(700);
  await armToShoot(server, victim, 'minecraft:milk_bucket', '');
  await victim.bot.consume();
  await until('the poison cured', () => !Object.values(victim.bot.entity.effects ?? {}).some(e => e.id === 18 || e.id === 19));
  await wait(700);
  await server.execute(`damage ${victim.username} 2 minecraft:magic`);
  await wait(700);
  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  // The thrower's own splash, if it reached them, is theirs alone and in no row about the victim.
  const hits = attacksOf(victim.username).filter(h => h.victim === idOf(victim));
  const [whilePoisoned, afterMilk] = hits.filter(h => h.damage === 2);
  expect(whilePoisoned.damageType).toBe('HAZARD');
  expect(whilePoisoned.damager).toBe('POISON');
  expect(whilePoisoned.answering).toBe(idOf(thrower));
  expect(afterMilk.damageType).toBe('ANONYMOUS');
  expect(afterMilk.answering).toBe(null);
  // Nothing after the milk is the thrower's but the blow that killed.
  const cured = hits.indexOf(afterMilk);
  expect(hits.slice(cured, -1).filter(h => h.answering !== null)).toEqual([]);
  await sweep(server);
});

test('a lingering cloud of harming is its thrower\'s doing', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:lingering_potion[potion_contents={potion:"minecraft:harming"}]', '');

  await throwAt(thrower, { x: shooterX + 5, y: 99.9, z: z + 0.5 }, SPLASH_POTION);
  await hurtBelow(victim, 20, 'the cloud', 5000);
  await server.execute('kill @e[type=minecraft:area_effect_cloud]');
  await wait(700);
  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  const cloud = attacksOf(victim.username).filter(h => h.damager === 'AREA_EFFECT_CLOUD');
  expect(cloud.length).toBeGreaterThanOrEqual(1);
  expect(cloud.every(h => h.damageType === 'ENTITY' && h.wasHit && h.answering === idOf(thrower))).toBe(true);
  await sweep(server);
});

// ---------------------------------------------------------------- who the arrow finds

test('an arrow that hits a bystander in the way is the shooter\'s hit on the bystander', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const aimedAt = await createPlayer();
  const inTheWay = await createPlayer();
  const a = watch(archer.bot), t = watch(aimedAt.bot), w = watch(inTheWay.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [inTheWay.username, shooterX + 5], [aimedAt.username, shooterX + 10]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await leaveAt(server, inTheWay, 4);

  const dead = deathOf(inTheWay);
  await shootAt(archer, aimedAt);
  await dead;
  await casesAboutUntil(inTheWay.username, 1);

  expect(await chatLine(a, /You started a fight with/)).toContain(inTheWay.username);
  expect(await chatLine(w, /is attacking you/)).toContain(archer.username);
  expect(t.chat.filter(line => /is attacking you|started a fight/.test(line))).toEqual([]);
  const shot = attacksOf(inTheWay.username).find(h => h.wasLethal)!;
  expect(shot.victim).toBe(idOf(inTheWay));
  expect(shot.answering).toBe(idOf(archer));
  expect(shot.wasLethal).toBe(true);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, archer.username)).toEqual([`${inTheWay.username} Murder | Suspect`]);
  expect(await casesInFile(player, aimedAt.username)).toEqual([]);
  expect([...leaksSeen(a), ...leaksSeen(t), ...leaksSeen(w)]).toEqual([]);
  await sweep(server);
});

test('a shield that blocks an arrow takes no damage, and the shot is written as a miss', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const blocker = await createPlayer();
  const b = watch(blocker.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [blocker.username, shooterX + 9]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await armToShoot(server, blocker, 'minecraft:shield', '');
  await face(blocker, archer);
  blocker.bot.activateItem();
  // A raised shield blocks once it has been up for a quarter of a second.
  await wait(600);

  await shootAt(archer, blocker);
  await wait(1000);
  blocker.bot.deactivateItem();
  expect(blocker.bot.health).toBe(20);
  await chatLine(b, /is attacking you/);

  // The shield out of their hands first: lowering it can reach the server late, and a shield still
  // up blocks the blow that is meant to kill them.
  await server.execute(`clear ${blocker.username}`);
  await wait(400);
  await hit(server, archer.username, blocker.username, 100);
  await casesAboutUntil(blocker.username, 1);
  const [blocked] = attacksOf(blocker.username);
  expect(blocked.damageType).toBe('PROJECTILE');
  expect(blocked.wasHit).toBe(false);
  expect(blocked.damage).toBe(0);
  expect(blocked.answering).toBe(idOf(archer));
  await sweep(server);
});

test('an ender pearl\'s own landing is the thrower\'s, not the doing of whoever hit them just before', async ({ player, server, createPlayer }) => {
  const tapper = await createPlayer();
  const pearler = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[pearler.username, shooterX], [tapper.username, shooterX + 1]]);
  await armToShoot(server, pearler, 'minecraft:ender_pearl', '');
  await leaveAt(server, pearler, 4);

  const dead = deathOf(pearler);
  await server.execute(`damage ${pearler.username} 1 minecraft:player_attack by ${tapper.username}`);
  await throwAt(pearler, { x: shooterX - 4.5, y: 100, z: z + 0.5 }, SNOWBALL);
  await dead;
  await settle();
  expect(casesAbout(pearler.username)).toBe(0);
  await sweep(server);
});

// ---------------------------------------------------------------- where it is a crime

const ARENA_Z = -55;

/** A strip of floor running east out of the no-crime arena, so one player can stand in it and one outside. */
async function arenaEdge(server: Console, build: boolean): Promise<void> {
  await server.execute(`fill -49 99 -56 -38 99 -54 minecraft:${build ? 'stone' : 'air'}`);
  // The arena allows PvP as the build writes it. Never cleared here: a region nobody is a member
  // of refuses PvP without the flag, and every later test in the arena would pass with nobody hurt.
}

test('a shot from inside the no-crime arena at somebody outside it is a crime', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await aside(server, player);
  await arenaEdge(server, true);
  try {
    await lineUp(server, ARENA_Z, [[archer.username, -53], [victim.username, -44]]);
    await armToShoot(server, archer, 'minecraft:bow');
    await leaveAt(server, victim, 4);
    await shootDead(archer, victim);
    await casesAboutUntil(victim.username, 1);
    expect(await chatLine(v, /is attacking you/)).toContain('You may defend yourself');
  } finally {
    await sweep(server);
    await arenaEdge(server, false);
  }
});

test('a shot from outside the no-crime arena at somebody inside it is no crime', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await aside(server, player);
  await arenaEdge(server, true);
  try {
    await lineUp(server, ARENA_Z, [[archer.username, -41], [victim.username, -52]]);
    await armToShoot(server, archer, 'minecraft:bow');
    await leaveAt(server, victim, 4);
    await shootDead(archer, victim);
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
    expect(v.chat.filter(line => /You may defend yourself/.test(line))).toEqual([]);
  } finally {
    await sweep(server);
    await arenaEdge(server, false);
  }
});

// ---------------------------------------------------------------- duels

test('arrows between two duellists are lawful: a death by them opens no case', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const rival = await createPlayer();
  const a = watch(archer.bot), b = watch(rival.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [rival.username, shooterX + 9]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await startDuel(archer, rival, a, b);

  await shootDead(archer, rival);
  expect(await chatLine(a, /ended with a death, and no case was opened/)).toContain(rival.username);
  await settle();
  expect(casesAbout(rival.username)).toBe(0);
  expect(b.chat.filter(line => /You may defend yourself/.test(line))).toEqual([]);
  expect([...leaksSeen(a), ...leaksSeen(b)]).toEqual([]);
  await sweep(server);
});

test('an arrow one duellist sends past the other is lawful, and tells neither', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const rival = await createPlayer();
  const outsider = await createPlayer();
  const a = watch(archer.bot), b = watch(rival.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [rival.username, shooterX + 2.5], [outsider.username, shooterX + 3]]);
  // Well clear of the arrow's path: passing close to the outsider would be a shot at them too.
  await server.execute(`tp ${outsider.username} ${shooterX + 3.5} 100 ${z + 6}`);
  await armToShoot(server, archer, 'minecraft:bow');
  await startDuel(archer, rival, a, b);

  await shootAt(archer, rival, 22, { x: 0, y: 0, z: -1.2 });
  await settle();
  expect(rival.bot.health).toBe(20);
  expect([...a.chat, ...b.chat].filter(line => /started a fight|is attacking you|is over/.test(line))).toEqual([]);

  // The miss is in the fight all the same, as a lawful one. An outsider's killing puts it in a case.
  await hit(server, outsider.username, rival.username, 100);
  await casesAboutUntil(rival.username, 1);
  const miss = attacksOf(rival.username).find(h => !h.wasHit)!;
  expect(miss.answering).toBe(idOf(archer));
  expect(miss.lawful).toBe(true);
  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, archer.username)).toEqual([]);
  await sweep(server);
});

test('a duellist\'s arrow that hits a third player ends the duel', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const rival = await createPlayer();
  const outsider = await createPlayer();
  const a = watch(archer.bot), b = watch(rival.bot), o = watch(outsider.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [rival.username, shooterX + 2], [outsider.username, shooterX + 9]]);
  await server.execute(`tp ${rival.username} ${shooterX + 0.5} 100 ${z - 2.5}`);
  await armToShoot(server, archer, 'minecraft:bow');
  await startDuel(archer, rival, a, b);

  await shootAt(archer, outsider);
  await hurtBelow(outsider, 20, 'the arrow on the outsider');

  expect(await chatLine(a, /is over, because .* got involved/)).toContain(outsider.username);
  expect(await chatLine(b, /is over, because .* got involved/)).toContain(outsider.username);
  expect(await chatLine(o, /is attacking you/)).toContain(archer.username);
  expect([...leaksSeen(a), ...leaksSeen(b), ...leaksSeen(o)]).toEqual([]);
  await sweep(server);
});

// ---------------------------------------------------------------- an arrow still in the air

test('an arrow still in the air when its shooter dies is still theirs when it kills', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 12]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await leaveAt(server, victim, 4);

  const dead = deathOf(victim);
  await aimAndKillShooterAsItFlies(server, archer, victim);
  await dead;
  await casesAboutUntil(victim.username, 1);
  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.answering).toBe(idOf(archer));
  await sweep(server);
});

/** Draws, lets go, and has the console kill the shooter on the same moment. */
async function aimAndKillShooterAsItFlies(server: Console, archer: Bot, victim: Bot): Promise<void> {
  await aimThrough(archer, await bodyOf(archer, victim), ARROW(3));
  archer.bot.activateItem();
  await wait(1160);
  archer.bot.deactivateItem();
  // The release reaches the server first, then the death, while the arrow is still on its way.
  await wait(60);
  await server.execute(`kill ${archer.username}`);
}

test('an arrow still in the air when its shooter logs out is still theirs when it kills', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX], [victim.username, shooterX + 12]]);
  await armToShoot(server, archer, 'minecraft:bow');
  await leaveAt(server, victim, 4);
  const archerId = idOf(archer);

  const dead = deathOf(victim);
  await aimThrough(archer, await bodyOf(archer, victim), ARROW(3));
  archer.bot.activateItem();
  await wait(1160);
  archer.bot.deactivateItem();
  // Long enough for the release to reach the server: quitting on its heels can leave the arrow unfired.
  await wait(150);
  archer.bot.quit();
  await dead;
  await casesAboutUntil(victim.username, 1);
  // The case names them. How the arrow itself is stored is in the findings spec.
  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.answering).toBe(archerId);
  await sweep(server);
});
