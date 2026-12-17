import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { give, idOf, rested, walkTo } from '../lib/combat.js';
import {
  armWithSwords, beatToDeath, besides, countOf, FAR_AWAY, farFrom, fightLines, freeBrawl, hitsUntil,
  innerSpot, killsOf, latestCase, report, restoreDuelConfig, setDuelSeconds, solveAndCharge, startDuel, strikeInReach, suspectsShown,
} from '../lib/combat-brawls.js';
import { casesAbout, casesAboutUntil, chatLine, db, gather, hit, leaksSeen, Seen, settle, until, wait, watch } from '../lib/world.js';

/**
 * Fights between more than two players, fought with real swings: who is in a fight, who is told
 * what, and who a death is blamed on when several people were swinging.
 */

type Bot = PlayerWrapper;

function watchAll(players: Bot[]): Map<string, Seen> {
  return new Map(players.map(p => [p.username, watch(p.bot)]));
}

function leaksOfAll(seen: Map<string, Seen>): string[] {
  return [...seen.values()].flatMap(leaksSeen);
}

// ---------------------------------------------------------------- brawls

/** One free brawl of this many bots, as a test of its own. */
function freeBrawlOf(size: number): void {
  const title = `${size} bots brawling freely end with one case per death, naming the killer and nobody who never struck the dead one`;
  test(title, async ({ player, server, createPlayer }) => {
    const bots: Bot[] = [];
    for (let i = 0; i < size; i++) bots.push(await createPlayer());
    const observer = await createPlayer();
    const seen = watchAll(bots);
    const watcher = watch(observer.bot);
    await server.execute(`tp ${observer.username} ${FAR_AWAY}`);
    await server.execute(`tp ${player.username} ${FAR_AWAY}`);
    await gather(server, bots.map(b => b.username), innerSpot());
    await armWithSwords(server, bots, 'minecraft:stone_sword');
    // Twelve health each, so somebody dies well inside the time a test may run.
    for (const b of bots) await server.execute(`attribute ${b.username} minecraft:max_health base set 12`);
    await wait(400);

    // Each goes for the next one round, so somebody is hit by one and hits another.
    const pairs: [Bot, Bot][] = bots.map((b, i) => [b, bots[(i + 1) % size]]);
    const dead = await freeBrawl(bots, pairs);
    for (const d of dead) await casesAboutUntil(d.username, 1);
    await settle();
    for (const b of bots) expect(casesAbout(b.username)).toBe(dead.includes(b) ? 1 : 0);

    await player.makeOp();
    await wait(400);
    const ids = new Set(bots.map(idOf));
    for (const d of dead) {
      const { id } = await latestCase(d.username);
      const hits = await hitsUntil(id);
      expect(hits.every(h => h.attacker !== null && ids.has(h.attacker) && ids.has(h.victim))).toBe(true);
      // Of this death, one killing blow. A fight carries on after a death in it, so the blow that
      // killed somebody earlier in the brawl is in this case's fight too.
      expect(hits.filter(h => h.wasLethal && h.victim === idOf(d)).length).toBe(1);

      // Who else did a fair share is the rule's arithmetic, and CaseAttributionTest holds it. What a
      // free brawl can say for sure is that whoever dealt the killing blow is named.
      const killingBlow = hits.find(h => h.wasLethal && h.victim === idOf(d))!;
      const killer = bots.find(b => idOf(b) === killingBlow.answering);
      expect(killer).toBeDefined();
      const shown = await suspectsShown(player, d.username, bots.filter(b => b !== d));
      expect(shown.has(killer!.username)).toBe(true);

      // Nobody who never landed a blow on the dead one is named.
      const struckThem = new Set(hits.filter(h => h.wasHit && h.victim === idOf(d)).map(h => h.answering));
      expect(bots.filter(b => !struckThem.has(idOf(b))).some(b => shown.has(b.username))).toBe(false);
    }

    expect(leaksOfAll(seen)).toEqual([]);
    expect(fightLines(watcher)).toEqual([]);
  });
}

freeBrawlOf(3);
freeBrawlOf(4);

test('two fights a few blocks apart stay two fights, and a death in one names nobody from the other', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer(), d = await createPlayer();
  const seen = watchAll([a, b, c, d]);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [a.username, b.username], here);
  await gather(server, [c.username, d.username], besides(here, 6));
  await armWithSwords(server, [a, b, c, d]);

  // Both fights going at once, blow for blow.
  for (let round = 0; round < 2; round++) {
    await rested();
    await strikeInReach(server, a, b);
    await strikeInReach(server, c, d);
    await strikeInReach(server, d, c);
  }
  await beatToDeath(server, a, b);
  await chatLine(seen.get(b.username)!, /You were killed/);
  const first = await latestCase(b.username);
  const hits = await hitsUntil(first.id);
  expect(new Set(hits.flatMap(h => [h.attacker, h.victim]))).toEqual(new Set([idOf(a), idOf(b)]));

  // The other fight goes on, and its death is about its own two.
  await beatToDeath(server, c, d);
  await chatLine(seen.get(d.username)!, /You were killed/);
  const second = await latestCase(d.username);
  const theirs = await hitsUntil(second.id);
  expect(new Set(theirs.flatMap(h => [h.attacker, h.victim]))).toEqual(new Set([idOf(c), idOf(d)]));

  await player.makeOp();
  await wait(400);
  expect(await suspectsShown(player, b.username, [a, c, d])).toEqual(new Set([a.username]));
  expect(await suspectsShown(player, d.username, [a, b, c])).toEqual(new Set([c.username]));
  expect(leaksOfAll(seen)).toEqual([]);
});

test('A attacks B, B runs and attacks C, C kills B: C is cleared as defending and only A gets a wanted point', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const seen = watchAll([a, b, c]);
  const sa = seen.get(a.username)!, sb = seen.get(b.username)!, sc = seen.get(c.username)!;
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [a.username, b.username], here);
  await gather(server, [c.username], besides(here, 4));
  await armWithSwords(server, [a, b, c]);

  // Until A has dealt well over half of B's health: a swing can miss, and one blow alone would
  // leave A short of a fair share once C has done the rest.
  for (let blow = 0; blow < 5 && b.bot.health > 8; blow++) {
    if (blow > 0) await rested();
    await strikeInReach(server, a, b);
    await wait(300);
  }
  expect(b.bot.health).toBeLessThanOrEqual(8);
  expect(await chatLine(sa, /You started a fight with/)).toContain(b.username);
  expect(await chatLine(sb, /is attacking you/)).toContain(a.username);
  expect(await chatLine(sc, /is attacking \S+ nearby/)).toContain(`${a.username} is attacking ${b.username}`);

  // B runs from A to C and opens on C.
  const [x, y, z] = besides(here, 4).split(' ').map(Number);
  await walkTo(b, x, y, z, 2);
  await strikeInReach(server, b, c);
  expect(await chatLine(sb, new RegExp(`You started a fight with ${c.username}`))).toBeTruthy();
  expect(await chatLine(sc, /is attacking you/)).toContain(b.username);
  await beatToDeath(server, c, b);
  await chatLine(sb, /You were killed/);

  const murder = await latestCase(b.username);
  // The killer was defending: B struck C first.
  expect(murder.selfDefence).toBe(true);
  await report(b, sb);
  const charged = await solveAndCharge(server, murder.id);
  expect(charged).toEqual([idOf(a)]);
  // A was already fighting B, so A was not told he may step in when B went for C.
  expect(countOf(sa, /is attacking \S+ nearby/)).toBe(0);
  expect(leaksOfAll(seen)).toEqual([]);
});

test('killed, respawned and killed again by the same player: two cases, the second holding only the second fight', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer();
  const sk = watch(killer.bot), sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [killer.username, victim.username], innerSpot());
  await armWithSwords(server, [killer]);
  await beatToDeath(server, killer, victim);
  await chatLine(sv, /You were killed/);
  const first = await latestCase(victim.username, 1);
  const firstHits = await hitsUntil(first.id);

  await wait(1500);
  await gather(server, [killer.username, victim.username], innerSpot());
  await wait(500);
  await beatToDeath(server, killer, victim);
  await until('the second death', () => countOf(sv, /You were killed/) === 2, sv, 8000);
  const second = await latestCase(victim.username, 2);
  const secondHits = await hitsUntil(second.id);

  expect(secondHits.every(h => h.at >= first.createdAt - 1000)).toBe(true);
  expect(secondHits.filter(h => h.victim === idOf(victim)).length).toBe(firstHits.filter(h => h.victim === idOf(victim)).length);
  expect(secondHits.filter(h => h.wasLethal).length).toBe(1);
  // A fresh fight, so both are told again that a fight started.
  expect(countOf(sk, /You started a fight with/)).toBe(2);
  expect([...leaksSeen(sk), ...leaksSeen(sv)]).toEqual([]);
});


test('a player who killed somebody another player had been beating is a suspect beside him', async ({ player, server, createPlayer }) => {
  const first = await createPlayer(), finisher = await createPlayer(), victim = await createPlayer();
  const sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [first.username, finisher.username, victim.username], innerSpot());
  await armWithSwords(server, [first, finisher]);

  await strikeInReach(server, first, victim);
  await rested();
  await strikeInReach(server, first, victim);
  await beatToDeath(server, finisher, victim);
  await chatLine(sv, /You were killed/);
  const murder = await latestCase(victim.username);
  const hits = await hitsUntil(murder.id);
  // Both struck the victim, and the finisher's blow killed him.
  const struck = new Set(hits.filter(h => h.wasHit && h.victim === idOf(victim)).map(h => h.answering));
  expect(struck).toEqual(new Set([idOf(first), idOf(finisher)]));
  expect(hits.find(h => h.wasLethal && h.victim === idOf(victim))?.answering).toBe(idOf(finisher));

  await player.makeOp();
  await wait(400);
  expect(await suspectsShown(player, victim.username, [first, finisher])).toEqual(new Set([first.username, finisher.username]));
});

test('a burn one player lit is his while another player finishes the victim', async ({ player, server, createPlayer }) => {
  const lighter = await createPlayer(), finisher = await createPlayer(), victim = await createPlayer();
  const sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [lighter.username, finisher.username, victim.username], innerSpot());
  await give(server, lighter, 'minecraft:diamond_sword[enchantments={fire_aspect:2}]');
  await give(server, finisher, 'minecraft:stone_sword');

  await rested();
  await strikeInReach(server, lighter, victim);
  await beatToDeath(server, finisher, victim);
  await chatLine(sv, /You were killed/);
  const murder = await latestCase(victim.username);
  const hits = await hitsUntil(murder.id);

  // Each tick of the burn is a hazard hit dealt by the one who lit it.
  const burns = hits.filter(h => h.victim === idOf(victim) && h.damageType === 'HAZARD');
  expect(burns.length).toBeGreaterThan(0);
  expect(burns.every(h => h.attacker === idOf(lighter) && h.answering === idOf(lighter) && h.wasHit)).toBe(true);
  // Whether the burn is a fair share is the rule's arithmetic (CaseAttributionTest); that each tick
  // is the lighter's is what this proves, and that the finisher is named.
  await player.makeOp();
  await wait(400);
  const shown = await suspectsShown(player, victim.username, [lighter, finisher]);
  expect(shown.has(finisher.username)).toBe(true);
});

// ---------------------------------------------------------------- stepping in

test('every bystander near an attack is told once that he may step in, and one who kills the attacker is cleared', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer(), helper = await createPlayer(), other = await createPlayer();
  const seen = watchAll([attacker, victim, helper, other]);
  const sa = seen.get(attacker.username)!, sh = seen.get(helper.username)!, so = seen.get(other.username)!;
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await gather(server, [helper.username, other.username], besides(here, 3));
  await armWithSwords(server, [attacker, helper]);

  for (let blow = 0; blow < 2; blow++) { await rested(); await strikeInReach(server, attacker, victim); }
  const notice = new RegExp(`${attacker.username} is attacking ${victim.username} nearby`);
  expect(await chatLine(sh, notice)).toContain('Step in to defend them');
  await chatLine(so, notice);

  await beatToDeath(server, helper, attacker);
  await chatLine(sa, /You were killed/);
  const murder = await latestCase(attacker.username);
  expect(murder.selfDefence).toBe(true);
  expect(countOf(sh, notice)).toBe(1);
  expect(countOf(so, notice)).toBe(1);
  const told = db(`SELECT bystanderUuid FROM StepInNotice WHERE investigationUuid = '${murder.id}' AND attackerUuid = '${idOf(attacker)}' AND victimUuid = '${idOf(victim)}'`).map(row => row[0]);
  expect(new Set(told)).toEqual(new Set([idOf(helper), idOf(other)]));
  // Each notice says the life of each of the three it was told in.
  const lives = db(`SELECT COALESCE(attackerLife, 'NULL'), COALESCE(victimLife, 'NULL'), COALESCE(bystanderLife, 'NULL') FROM StepInNotice WHERE investigationUuid = '${murder.id}'`);
  expect(lives.length).toBeGreaterThan(0);
  expect(lives.every(row => row.every(life => life !== 'NULL'))).toBe(true);

  await report(attacker, sa);
  expect(await solveAndCharge(server, murder.id)).toEqual([]);
  expect(leaksOfAll(seen)).toEqual([]);
});

test('a told bystander sees the DEFEND bar, and stepping in tells each side what happened', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer(), helper = await createPlayer(), other = await createPlayer();
  const sa = watch(attacker.bot), sh = watch(helper.bot), so = watch(other.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await gather(server, [helper.username, other.username], besides(here, 3));
  await armWithSwords(server, [attacker, helper]);

  await strikeInReach(server, attacker, victim);
  await chatLine(sh, new RegExp(`${attacker.username} is attacking ${victim.username} nearby`));
  const bar = await until('the DEFEND bar', () => sh.bossBars.find(line => /DEFEND/.test(line) && !/died/.test(line)), sh, 6000);
  expect(bar).toContain(victim.username);
  expect(bar).toContain(attacker.username);
  await chatLine(so, new RegExp(`${attacker.username} is attacking ${victim.username} nearby`));

  // Out of reach of a sword's sweep, which would hit the victim as well and start a fight of its own.
  await server.execute(`tp ${victim.username} ${besides(here, 8)}`);
  await rested();
  await strikeInReach(server, helper, attacker);
  await chatLine(sh, new RegExp(`You stepped in to defend ${victim.username} from ${attacker.username}`));
  await chatLine(sa, new RegExp(`${helper.username} stepped in to defend ${victim.username} from you. Fighting back isn't self-defence`));
  await wait(1200);
  expect(sh.chat.filter(line => /started a fight/.test(line))).toEqual([]);
  // Nobody is told they may defend the attacker from the one who stepped in.
  expect(countOf(so, new RegExp(`${helper.username} is attacking ${attacker.username} nearby`))).toBe(0);
  expect(countOf(sa, /You can defend yourself/)).toBe(0);
});

test('a bystander has ten seconds after the victim is killed to stop the attacker, and is not charged for it', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer(), helper = await createPlayer();
  const sa = watch(attacker.bot), sh = watch(helper.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await gather(server, [helper.username], besides(here, 3));
  await armWithSwords(server, [attacker, helper]);

  await strikeInReach(server, attacker, victim);
  await chatLine(sh, new RegExp(`${attacker.username} is attacking ${victim.username} nearby`));
  expect(await beatToDeath(server, attacker, victim)).toBe(true);
  const grace = await until('the bar after the death', () => sh.bossBars.find(line => /died\. You can still stop/.test(line)), sh, 6000);
  expect(grace).toContain(victim.username);
  expect(grace).toContain(attacker.username);

  expect(await beatToDeath(server, helper, attacker)).toBe(true);
  await chatLine(sa, /You were killed/);
  const murder = await latestCase(attacker.username);
  expect(murder.selfDefence).toBe(true);
  await report(attacker, sa);
  expect(await solveAndCharge(server, murder.id)).toEqual([]);
});

test('a bystander who is too late sees the bar go and is told so', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer(), helper = await createPlayer();
  const sh = watch(helper.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await gather(server, [helper.username], besides(here, 3));
  await armWithSwords(server, [attacker]);

  await strikeInReach(server, attacker, victim);
  await chatLine(sh, new RegExp(`${attacker.username} is attacking ${victim.username} nearby`));
  expect(await beatToDeath(server, attacker, victim)).toBe(true);
  await until('the grace bar', () => sh.bossBars.some(line => /died\. You can still stop/.test(line)), sh, 6000);
  await until('the bar gone', () => sh.bossBars[sh.bossBars.length - 1] === '(removed)', sh, 14000);
  const late = await until('the too late line', () => sh.actionBars.find(line => /TOO LATE TO DEFEND/.test(line)), sh, 3000);
  expect(late).toContain(victim.username);
  expect(late).toContain(attacker.username);
});

test('a bystander too far away to be told, who comes over and kills the attacker, is not cleared', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer(), far = await createPlayer();
  const sa = watch(attacker.bot), sf = watch(far.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await gather(server, [far.username], farFrom(here));
  await armWithSwords(server, [attacker, far]);

  for (let blow = 0; blow < 2; blow++) { await rested(); await strikeInReach(server, attacker, victim); }
  await wait(800);
  expect(countOf(sf, /is attacking \S+ nearby/)).toBe(0);

  await server.execute(`tp ${far.username} ${here}`);
  await wait(400);
  await beatToDeath(server, far, attacker);
  await chatLine(sa, /You were killed/);
  const murder = await latestCase(attacker.username);
  expect(murder.selfDefence).toBe(false);
  await report(attacker, sa);
  expect(await solveAndCharge(server, murder.id)).toEqual([idOf(far)]);
});

describe.serial('a bystander who steps in long after the attack stopped', () => {
  const names: Record<string, string> = {};
  let firstBlowAt = 0;

  test('is told he may step in when the attack lands, and the fight stays going without it', async ({ player, server, createPlayer }) => {
    const attacker = await createPlayer({ as: 'attacker' }), victim = await createPlayer({ as: 'victim' });
    const helper = await createPlayer({ as: 'helper' }), sparring = await createPlayer({ as: 'sparring' });
    names.attacker = attacker.username; names.victim = victim.username; names.helper = helper.username; names.sparring = sparring.username;
    const sh = watch(helper.bot);
    await server.execute(`tp ${player.username} ${FAR_AWAY}`);
    const here = innerSpot();
    names.here = here;
    await gather(server, [attacker.username, victim.username, helper.username, sparring.username], here);
    await armWithSwords(server, [helper]);

    await strikeInReach(server, attacker, victim);
    firstBlowAt = Date.now();
    await chatLine(sh, new RegExp(`${attacker.username} is attacking ${victim.username} nearby`));
    // Somebody else goes on hitting the attacker, which keeps the fight open, and the attacker leaves
    // the victim alone. Not the other way round: an attack by the attacker on somebody else would be
    // one the bystander may step in against too. /damage, since only the fight's being open matters.
    for (let n = 0; n < 2; n++) {
      await wait(8500);
      await hit(server, sparring.username, attacker.username, 1);
    }
  });

  // A test of its own, so that no one test both waits out the window and then kills and reports: the
  // two together came within a moment of the thirty seconds a test may take, and went over on a busy
  // machine.
  test('and the fight is kept going past the window by somebody else', async ({ server }) => {
    await wait(Math.max(0, firstBlowAt + 26000 - Date.now()));
    await hit(server, names.sparring, names.attacker, 1);
  });

  test('and kills the attacker over thirty seconds later is not cleared', async ({ server, createPlayer }) => {
    const attacker = await createPlayer({ as: 'attacker' }), helper = await createPlayer({ as: 'helper' });
    const sa = watch(attacker.bot);
    await wait(Math.max(0, firstBlowAt + 34000 - Date.now()));
    await beatToDeath(server, helper, attacker);
    await chatLine(sa, /You were killed/);
    const murder = await latestCase(attacker.username);
    expect(murder.selfDefence).toBe(false);
    await report(attacker, sa);
    expect(await solveAndCharge(server, murder.id)).toEqual([idOf(helper)]);
  });
});

// ---------------------------------------------------------------- a fight that pauses

describe.serial('a fight that goes quiet for longer than the window and starts again', () => {
  let firstBlowAt = 0;

  test('opens with one player striking the other', async ({ player, server, createPlayer }) => {
    const opener = await createPlayer({ as: 'opener' }), other = await createPlayer({ as: 'other' });
    const so = watch(opener.bot);
    await server.execute(`tp ${player.username} ${FAR_AWAY}`);
    await gather(server, [opener.username, other.username], innerSpot());
    await armWithSwords(server, [opener, other]);
    await strikeInReach(server, opener, other);
    firstBlowAt = Date.now();
    await chatLine(so, /You started a fight with/);
    opener.chat('/hs consent on');
    await chatLine(so, /You're in a fight/);
    await wait(22000);
  });

  test('is over by then: neither is in combat, and whoever strikes next started the second round', async ({ server, createPlayer }) => {
    const opener = await createPlayer({ as: 'opener' }), other = await createPlayer({ as: 'other' });
    const so = watch(opener.bot), st = watch(other.bot);
    await wait(Math.max(0, firstBlowAt + 32000 - Date.now()));
    opener.chat('/hs consent on');
    await chatLine(so, /Consent on\./);
    opener.chat('/hs consent off');
    await chatLine(so, /Consent off\./);

    await strikeInReach(server, other, opener);
    expect(await chatLine(st, /You started a fight with/)).toContain(opener.username);
    expect(await chatLine(so, /is attacking you/)).toContain(other.username);
    await beatToDeath(server, opener, other);
    await chatLine(st, /You were killed/);
    const murder = await latestCase(other.username);
    // The opener was defending: the first round says nothing about the second.
    expect(murder.selfDefence).toBe(true);
    const hits = await hitsUntil(murder.id);
    expect(hits.every(h => h.at >= firstBlowAt + 25000)).toBe(true);
  });
});

// ---------------------------------------------------------------- leaving mid-fight

test('a killer who logs out straight after the killing blow is still the suspect', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer();
  const sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [killer.username, victim.username], innerSpot());
  await armWithSwords(server, [killer]);
  victim.bot.once('death', () => killer.bot.quit());
  await beatToDeath(server, killer, victim);
  await chatLine(sv, /You were killed/);
  const murder = await latestCase(victim.username);
  const hits = await hitsUntil(murder.id);
  expect(hits.find(h => h.wasLethal)?.answering).toBe(idOf(killer));
  await player.makeOp();
  await wait(400);
  expect(await suspectsShown(player, victim.username, [killer])).toEqual(new Set([killer.username]));
});

test('a victim who logs out at low health opens no case, and the fight waits for him: killed on his return, every earlier blow counts', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer(), victim = await createPlayer();
  const sa = watch(attacker.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [attacker.username, victim.username], here);
  await armWithSwords(server, [attacker]);
  for (let blow = 0; blow < 3; blow++) { await rested(); await strikeInReach(server, attacker, victim); }
  const before = victim.bot.health;
  expect(before).toBeLessThan(5);

  victim.bot.quit();
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
  // Nothing about the fight changes for the one still there.
  attacker.chat('/hs consent on');
  await chatLine(sa, /You're in a fight/);

  await victim.rejoin();
  const sv = watch(victim.bot);
  await gather(server, [attacker.username, victim.username], here);
  await wait(600);
  expect(victim.bot.health).toBeLessThan(5);
  await beatToDeath(server, attacker, victim);
  await chatLine(sv, /You were killed/);
  const murder = await latestCase(victim.username);
  const hits = await hitsUntil(murder.id);
  expect(hits.filter(h => h.victim === idOf(victim) && h.wasHit).length).toBeGreaterThanOrEqual(4);
});

// ---------------------------------------------------------------- duels

test('a duel fought to the death with swords opens no case, and nobody is told to step in', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), watcher = await createPlayer();
  const seen = watchAll([a, b, watcher]);
  const sa = seen.get(a.username)!, sb = seen.get(b.username)!, sw = seen.get(watcher.username)!;
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [a.username, b.username], here);
  await gather(server, [watcher.username], besides(here, 4));
  await armWithSwords(server, [a, b]);
  await startDuel(a, b, sa, sb);

  const dead = await freeBrawl([a, b], [[a, b], [b, a]]);
  expect(dead.length).toBe(1);
  await chatLine(sa, /ended with a death, and no case was opened/);
  await chatLine(sb, /ended with a death, and no case was opened/);
  await settle();
  expect(casesAbout(a.username) + casesAbout(b.username)).toBe(0);
  expect([...sa.chat, ...sb.chat].filter(line => /is attacking you|You started a fight/.test(line))).toEqual([]);
  expect(countOf(sw, /is attacking \S+ nearby/)).toBe(0);
  expect(leaksOfAll(seen)).toEqual([]);
});

test('a third player\'s swing ends a duel, and each duellist then has one blow of grace on the other', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const seen = watchAll([a, b, c]);
  const sa = seen.get(a.username)!, sb = seen.get(b.username)!;
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [a.username, b.username, c.username], innerSpot());
  await armWithSwords(server, [a, b, c]);
  await startDuel(a, b, sa, sb);

  await strikeInReach(server, a, b);
  await rested();
  await strikeInReach(server, c, b);
  await chatLine(sa, /is over because .* got involved/);
  await wait(600);
  await strikeInReach(server, a, b);   // inside the grace: still the duel
  await wait(700);
  await strikeInReach(server, a, b);   // the grace was one blow: a crime
  await beatToDeath(server, a, b);
  await chatLine(sb, /You were killed/);

  const murder = await latestCase(b.username);
  const hits = await hitsUntil(murder.id);
  const byA = hits.filter(h => h.attacker === idOf(a) && h.victim === idOf(b));
  expect(byA.slice(0, 3).map(h => h.lawful)).toEqual([true, true, false]);
  expect(byA.slice(0, 2).map(h => h.lawfulness)).toEqual(['DUEL', 'DUEL']);
  expect(byA[2].lawfulness).toBe('CRIME');
  expect(byA.slice(2).every(h => h.lawful === false)).toBe(true);
  expect(hits.find(h => h.attacker === idOf(c))?.lawful).toBe(false);
  expect(leaksOfAll(seen)).toEqual([]);
});

test('a duellist\'s blow after the grace has run out is a crime', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const sa = watch(a.bot), sb = watch(b.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [a.username, b.username, c.username], innerSpot());
  await armWithSwords(server, [a, b, c]);
  await startDuel(a, b, sa, sb);

  await strikeInReach(server, a, b);
  await rested();
  await strikeInReach(server, c, b);
  await chatLine(sb, /is over because .* got involved/);
  await wait(2600);
  await strikeInReach(server, a, b);
  await beatToDeath(server, a, b);
  await chatLine(sb, /You were killed/);

  const murder = await latestCase(b.username);
  const hits = await hitsUntil(murder.id);
  const byA = hits.filter(h => h.attacker === idOf(a) && h.victim === idOf(b));
  expect(byA[0].lawful).toBe(true);
  expect(byA[0].lawfulness).toBe('DUEL');
  expect(byA.length).toBeGreaterThan(1);
  expect(byA.slice(1).every(h => h.lawful === false)).toBe(true);
  await player.makeOp();
  await wait(400);
  expect((await suspectsShown(player, b.username, [a])).has(a.username)).toBe(true);
});

test('a duellist who swings at a third player ends the duel for all three', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const sa = watch(a.bot), sb = watch(b.bot), sc = watch(c.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [a.username, b.username, c.username], innerSpot());
  await armWithSwords(server, [a]);
  await startDuel(a, b, sa, sb);
  await strikeInReach(server, a, c);
  expect(await chatLine(sa, /is over because .* got involved/)).toContain(c.username);
  expect(await chatLine(sb, /is over because .* got involved/)).toContain(c.username);
  await chatLine(sc, /is over because you got involved/);
  expect(await chatLine(sc, /is attacking you/)).toContain(a.username);
});

test('in the middle of a duel\'s fight neither duellist can end it, change consent or start another', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const sa = watch(a.bot), sb = watch(b.bot), sc = watch(c.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [a.username, b.username], innerSpot());
  await armWithSwords(server, [a]);
  await startDuel(a, b, sa, sb);
  await strikeInReach(server, a, b);
  await wait(300);

  a.chat('/duel end');
  expect(await chatLine(sa, /You're in a fight/)).toContain('start or end a duel');
  b.chat('/duel end');
  await chatLine(sb, /You're in a fight/);
  a.chat('/hs consent on');
  expect(await chatLine(sa, /You're in a fight.*change this/)).toBeTruthy();
  a.chat(`/duel ${c.username}`);
  await chatLine(sa, /You're already in a duel/);
  c.chat(`/duel ${a.username}`);
  expect(await chatLine(sc, /is already in a duel/)).toContain(a.username);
  await wait(500);
  expect(sa.chat.filter(line => /You ended your duel|Consent on\./.test(line))).toEqual([]);
  expect([...leaksSeen(sa), ...leaksSeen(sb), ...leaksSeen(sc)]).toEqual([]);
});

test('a duel that runs out mid-fight warns both, and the next killing between them is a crime', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer();
  const sa = watch(a.bot), sb = watch(b.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [a.username, b.username], innerSpot());
  await armWithSwords(server, [a, b]);
  const original = await setDuelSeconds(server, 9, 4);
  try {
    await startDuel(a, b, sa, sb);
    await strikeInReach(server, a, b);
    await rested();
    await strikeInReach(server, b, a);
    expect(await chatLine(sa, /ends in/, 9000)).toContain('Killing them after that is a crime');
    await chatLine(sa, /Your duel with .* is over/, 9000);
    await chatLine(sb, /Your duel with .* is over/, 3000);
    await beatToDeath(server, a, b);
    await chatLine(sb, /You were killed/);
    const murder = await latestCase(b.username);
    const hits = await hitsUntil(murder.id);
    expect(hits.filter(h => h.lawful).length).toBe(2);
    expect(hits.filter(h => h.lawful).every(h => h.lawfulness === 'DUEL')).toBe(true);
    expect(hits.filter(h => h.wasLethal)[0].lawful).toBe(false);
  } finally {
    await restoreDuelConfig(server, original);
  }
});

// ---------------------------------------------------------------- consent

test('killing somebody who consented, sword in hand, opens no case, and opens a fight that tells him and the one nearby', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer(), watcher = await createPlayer();
  const sk = watch(killer.bot), sv = watch(victim.bot), sw = watch(watcher.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [killer.username, victim.username], here);
  // Out of reach of a sword's sweep, which would hit him too.
  await gather(server, [watcher.username], besides(here, 4));
  await armWithSwords(server, [killer]);
  victim.chat('/hs consent on');
  await chatLine(sv, /Consent on\./);
  await beatToDeath(server, killer, victim);
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
  // A consent hit opens a fight like any but a duel's: the one struck may defend himself, and the one near may step in.
  expect(sk.chat.filter(line => /You started a fight/.test(line)).length).toBe(1);
  expect(sv.chat.filter(line => /is attacking you/.test(line)).length).toBe(1);
  expect(sw.chat.filter(line => /is attacking \S+ nearby/.test(line)).length).toBe(1);
});

test('consent cannot be withdrawn in the middle of a fight, so the killing stays no crime', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer();
  const sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [killer.username, victim.username], innerSpot());
  await armWithSwords(server, [killer, victim]);
  victim.chat('/hs consent on');
  await chatLine(sv, /Consent on\./);
  await strikeInReach(server, killer, victim);
  await rested();
  await strikeInReach(server, victim, killer);
  victim.chat('/hs consent off');
  expect(await chatLine(sv, /You're in a fight/)).toContain('change this');
  await beatToDeath(server, killer, victim);
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('in one brawl, the player who consented dies without a case and the one who had not opens one', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), willing = await createPlayer(), unwilling = await createPlayer();
  const sw = watch(willing.bot), su = watch(unwilling.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [killer.username, willing.username, unwilling.username], innerSpot());
  await armWithSwords(server, [killer]);
  willing.chat('/hs consent on');
  await chatLine(sw, /Consent on\./);

  await strikeInReach(server, killer, willing);
  await rested();
  await strikeInReach(server, killer, unwilling);
  expect(await chatLine(su, /is attacking you/)).toContain(killer.username);
  await beatToDeath(server, killer, willing);
  await chatLine(sw, /Your fight with .+ is over/);
  await beatToDeath(server, killer, unwilling);
  await chatLine(su, /You were killed/);
  await settle();
  expect(casesAbout(willing.username)).toBe(0);
  const murder = await latestCase(unwilling.username);
  const hits = await hitsUntil(murder.id);
  // The killing of the one who consented is in the fight the other's case took, and every blow of it lawful.
  const onWilling = hits.filter(h => h.victim === idOf(willing));
  expect(onWilling.length).toBeGreaterThan(0);
  expect(onWilling.every(h => h.lawful)).toBe(true);
  expect(onWilling.every(h => h.lawfulness === 'CONSENT')).toBe(true);
  await player.makeOp();
  await wait(400);
  expect(await suspectsShown(player, unwilling.username, [killer, willing])).toEqual(new Set([killer.username]));
});

// ---------------------------------------------------------------- the kill limit

test('a kill two players share counts toward the kill limit of both, and a defender\'s kill counts for nobody', async ({ player, server, createPlayer }) => {
  const one = await createPlayer(), two = await createPlayer(), victim = await createPlayer();
  const opener = await createPlayer(), defender = await createPlayer();
  const sv = watch(victim.bot), so = watch(opener.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [one.username, two.username, victim.username], innerSpot());
  await armWithSwords(server, [one, two, defender]);

  // A sword just put in hand swings for a fraction until its cooldown has run: one's first blow
  // dealt 1.4, under a fair share of the twenty, and the kill was not his. It used to land whole
  // only because a stale view of the victim made `strikeInReach` teleport him first.
  await rested();
  await strikeInReach(server, one, victim);
  await rested();
  await strikeInReach(server, one, victim);
  await beatToDeath(server, two, victim);
  await chatLine(sv, /You were killed/);
  await until('both kills counted', () => killsOf(one, victim) === 1 && killsOf(two, victim) === 1, sv, 6000);

  await gather(server, [opener.username, defender.username], innerSpot());
  await strikeInReach(server, opener, defender);
  await beatToDeath(server, defender, opener);
  await chatLine(so, /You were killed/);
  await latestCase(opener.username);
  await settle();
  expect(killsOf(defender, opener)).toBe(0);
});

test('past the kill limit a killer\'s sword deals the victim nothing, he is told so, and anyone else he can still hurt', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer(), other = await createPlayer();
  const sk = watch(player.bot), sv = watch(victim.bot);
  // The three kills are /damage, since the test is about what happens after them.
  for (let kill = 1; kill <= 3; kill++) {
    await gather(server, [player.username, victim.username], innerSpot());
    await wait(400);
    await hit(server, player.username, victim.username, 100);
    await casesAboutUntil(victim.username, kill);
  }
  expect(await chatLine(sk, /You've reached the kill limit against/)).toContain(victim.username);

  await gather(server, [player.username, victim.username, other.username], innerSpot());
  await give(server, player, 'minecraft:iron_sword');
  await wait(400);
  const seenBefore = sv.chat.length;
  for (let blow = 0; blow < 2; blow++) { await rested(); await strikeInReach(server, player, victim); }
  await wait(500);
  expect(victim.bot.health).toBe(20);
  expect(await chatLine(sk, /You can't hurt .* for another/)).toContain(victim.username);
  expect(sv.chat.slice(seenBefore).filter(line => /attacking you/.test(line))).toEqual([]);

  await rested();
  await strikeInReach(server, player, other);
  await until('the other player hurt', () => other.bot.health < 20, sk, 3000);
  expect(casesAbout(victim.username)).toBe(3);
  expect(leaksSeen(sk)).toEqual([]);
});

// ---------------------------------------------------------------- combat state

describe.serial('what a player in a fight may not do, and that it ends with the fight', () => {
  let blowAt = 0;

  test('both sides of a fight are refused consent and a duel, and a bystander is not', async ({ player, server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), c = await createPlayer({ as: 'c' });
    const sa = watch(a.bot), sb = watch(b.bot), sc = watch(c.bot);
    await server.execute(`tp ${player.username} ${FAR_AWAY}`);
    await gather(server, [a.username, b.username, c.username], innerSpot());
    await armWithSwords(server, [a]);
    await strikeInReach(server, a, b);
    blowAt = Date.now();

    a.chat('/hs consent on');
    await chatLine(sa, /You're in a fight/);
    b.chat('/hs consent on');
    await chatLine(sb, /You're in a fight/);
    b.chat(`/duel ${a.username}`);
    await chatLine(sb, /You're in a fight.*start or end a duel/);
    c.chat(`/duel ${a.username}`);
    expect(await chatLine(sc, /is in a fight/)).toContain(a.username);
    c.chat('/hs consent on');
    await chatLine(sc, /Consent on\./);
    c.chat('/hs consent off');
    await chatLine(sc, /Consent off\./);
    expect([...leaksSeen(sa), ...leaksSeen(sb), ...leaksSeen(sc)]).toEqual([]);
    await wait(15000);
  });

  test('once the fight has been quiet for the window, both may consent and duel again', async ({ createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' });
    const sa = watch(a.bot), sb = watch(b.bot);
    await wait(Math.max(0, blowAt + 31500 - Date.now()));
    a.chat('/hs consent on');
    await chatLine(sa, /Consent on\./);
    a.chat('/hs consent off');
    await chatLine(sa, /Consent off\./);
    b.chat(`/duel ${a.username}`);
    await chatLine(sb, /You challenged/);
    await chatLine(sa, /challenged you to a duel/);
  });
});
