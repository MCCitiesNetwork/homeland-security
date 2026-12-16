import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import {
  aimThrough, armToShoot, ARROW, aside, bodyOf, deathOf, fireCrossbow, leaveAt, lineUp, loadCrossbow, names, row,
  SPLASH_POTION, sweep, throwAt,
} from '../lib/combat-ranged.js';
import { attacksOf, idOf } from '../lib/combat.js';
import { casesAboutUntil, chatLine, hit, until, wait, watch } from '../lib/world.js';
import { cluesOf } from '../lib/case-rows.js';

/**
 * What real shots showed the plugin had wrong, each fixed since: a near miss was measured from the
 * start of each tick of the arrow's flight, a fight opened by a poison or a splash was announced
 * with the wrong weapon, a rocket left no evidence, and an arrow that landed after its archer had
 * left was written as nobody's.
 */

type Bot = PlayerWrapper;

/** Lets go of a full draw over a player's head, close enough to be a near miss and nowhere near a hit. */
async function overTheHead(archer: Bot, target: Bot): Promise<void> {
  // Eight tenths of a block above the top of their head.
  await aimThrough(archer, await bodyOf(archer, target, { x: 0, y: 1.6, z: 0 }), ARROW(3));
  archer.bot.activateItem();
  await wait(1160);
  archer.bot.deactivateItem();
  await wait(1000);
}

/**
 * Arrows are judged one tick of flight at a time (ProjectileShots.sampleInFlight hands the
 * worker the three blocks or so each arrow flew since the last tick), and ShotIntent.candidates
 * measures "along" from the start of that stretch, not from the bow. So the muzzle exclusion of one
 * block is applied at the start of every tick's flight: a player whose nearest point falls in the
 * first block of a stretch is "beside the shooter" and the miss is dropped.
 */
test('every arrow that passes just over somebody\'s head is a near miss, however far they stand', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const distances = [6, 7, 8, 9.6, 12];
  const targets: Bot[] = [];
  for (const _ of distances) targets.push(await createPlayer());
  const seen = targets.map(t => watch(t.bot));
  await aside(server, player);
  await armToShoot(server, archer, 'minecraft:bow');
  // Each on a row of their own, so no arrow passes near two of them; the archer goes to each row.
  const rows = distances.map(() => row());
  for (let i = 0; i < targets.length; i++) {
    await server.execute(`gamemode survival ${targets[i].username}`);
    await server.execute(`tp ${targets[i].username} ${rows[i].shooterX + 0.5 + distances[i]} 100 ${rows[i].z + 0.5}`);
  }

  const told: string[] = [];
  for (let i = 0; i < targets.length; i++) {
    await lineUp(server, rows[i].z, [[archer.username, rows[i].shooterX]]);
    await overTheHead(archer, targets[i]);
    told.push(seen[i].chat.some(line => /is attacking you/.test(line)) ? `${distances[i]}: told` : `${distances[i]}: not told`);
  }
  expect(targets.every(t => t.bot.health === 20)).toBe(true);
  expect(told).toEqual(distances.map(d => `${d}: told`));
  await sweep(server);
});

/**
 * MissedShots.record stores `miss.alongBlocks()` as the shot's distance, and FightStartNotifications
 * reads that back as "from N blocks away". For an arrow it is how far the arrow had flown in its
 * last tick, never more than three blocks.
 */
test('a near miss from about twelve blocks away is told as about twelve blocks away', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const target = await createPlayer();
  const t = watch(target.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[archer.username, shooterX]]);
  await armToShoot(server, archer, 'minecraft:bow');

  // Not every near miss is written (see the test above), so the target steps back a block until one is.
  let line: string | undefined;
  let standing = 0;
  for (const distance of [12, 13, 11, 14]) {
    standing = distance;
    await lineUp(server, z, [[target.username, shooterX + distance]]);
    await overTheHead(archer, target);
    line = t.chat.find(l => /is attacking you/.test(l));
    if (line) break;
  }
  expect(line).toBeDefined();
  const said = Number(/from ([\d.]+) blocks away/.exec(line!)?.[1]);
  expect(said).toBeGreaterThan(standing - 1.5);
  expect(said).toBeLessThan(standing + 1.5);

  await hit(server, archer.username, target.username, 100);
  await casesAboutUntil(target.username, 1);
  const miss = attacksOf(target.username).find(h => !h.wasHit)!;
  expect(miss.distance ?? 0).toBeGreaterThan(standing - 1.5);
  await sweep(server);
});

/**
 * A splash poison deals no damage itself, so the first thing written between the two is the
 * first tick of poison, a HazardAttackDto. FightStartNotifications picks its line by the attack's
 * type, and a hazard attack is neither a weapon attack nor a shot nor indirect, so it falls to
 * How.UNARMED.
 */
test('a fight opened by a splash potion of poison does not say it was bare hands', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const a = watch(thrower.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:poison"}]', '');

  await throwAt(thrower, await bodyOf(thrower, victim), SPLASH_POTION);
  const told = await chatLine(v, /is attacking you/, 6000);
  const started = await chatLine(a, /You started a fight with/);
  expect(told).not.toContain('bare hands');
  expect(started).not.toContain('bare hands');
  await sweep(server);
});

/**
 * ProjectileShots.landed forgets a projectile's shot (its weapon, where it was
 * thrown from) as soon as it hits a block, since a hit on a block is a miss. A splash potion that
 * bursts on the floor hits a block first and hurts the people near it after, so their damage finds
 * no shot: it is stored with no weapon and a distance of 0, and the fight notice reads "using
 * their  from 0.0 blocks away".
 */
test('a splash potion of harming that bursts on the floor beside somebody says what it was and from how far', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const a = watch(thrower.bot), v = watch(victim.bot);
  await aside(server, player);
  const { z, shooterX } = row();
  await lineUp(server, z, [[thrower.username, shooterX], [victim.username, shooterX + 4.5]]);
  await armToShoot(server, thrower, 'minecraft:splash_potion[potion_contents={potion:"minecraft:harming"}]', '');

  // At the floor half a block short of their feet.
  await throwAt(thrower, { x: shooterX + 4.5, y: 100, z: z + 0.5 }, SPLASH_POTION);
  const told = await chatLine(v, /is attacking you/);
  await chatLine(a, /You started a fight with/);
  await wait(700);
  await hit(server, thrower.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);
  const [splash] = attacksOf(victim.username);

  expect(told).not.toMatch(/using their\s+from/);
  expect(told).not.toContain('from 0.0 blocks away');
  expect(names(splash.weaponText, 'splash_potion')).toBe(true);
  expect(splash.distance ?? 0).toBeGreaterThan(2);
  await sweep(server);
});

/**
 * ProjectileShots.resolveProjectileItemStack reads a firework through getPickItemStack,
 * which gives nothing for one, so the rocket is stored as no projectile at all and cannot be laid
 * at the scene as evidence beside the crossbow.
 */
test('a firework shot from a crossbow is stored with the firework as its projectile', async ({ player, server, createPlayer }) => {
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
  expect(names(shot.projectileText, 'firework_rocket')).toBe(true);
  await sweep(server);
});

/**
 * Once the shooter has gone, FightRecorder.handleProjectileDamage finds no valid attacker
 * (FightParticipants.isValidId looks the shooter up in the world) and writes an
 * AnonymousProjectileAttackDto. The case still names the shooter, because the server's damage
 * source names them, but AttackRowMapper.toEntity writes the weapon, the projectile and the
 * distance only for a ProjectileAttackDto, so the killing is stored as anonymous damage with no
 * bow, no arrow and no attacker, and no arrow is laid at the scene.
 */
test('an arrow that kills after its shooter logged out is stored as their shot, with the bow and the arrow', async ({ player, server, createPlayer }) => {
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
  archer.bot.quit();
  await dead;
  await casesAboutUntil(victim.username, 1);

  const shot = attacksOf(victim.username).find(h => h.wasLethal)!;
  expect(shot.answering).toBe(archerId);
  expect(shot.damageType).toBe('PROJECTILE');
  expect(shot.attacker).toBe(archerId);
  expect(names(shot.weaponText, 'bow')).toBe(true);
  expect(names(shot.projectileText, 'arrow')).toBe(true);
  // Laid at the scene as an arrow, not as the gunpowder an explosion leaves.
  const clues = await until('the clues laid at the scene', () => { const c = cluesOf(victim.username); return c.length ? c : undefined; });
  expect(clues.map(c => names(c.item, 'arrow') ? 'arrow' : names(c.item, 'gunpowder') ? 'gunpowder' : 'other')).toContain('arrow');
  expect(clues.some(c => names(c.item, 'gunpowder'))).toBe(false);
  await sweep(server);
});
