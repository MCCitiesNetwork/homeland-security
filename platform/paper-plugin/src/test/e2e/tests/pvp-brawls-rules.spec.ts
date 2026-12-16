import { test, expect } from '@plugwright/runner';
import { rested } from '../lib/combat.js';
import { armWithSwords, beatToDeath, besides, countOf, FAR_AWAY, innerSpot, latestCase, startDuel, strikeInReach } from '../lib/combat-brawls.js';
import { chatLine, gather, wait, watch } from '../lib/world.js';

/**
 * What real brawls showed the plugin had wrong, each fixed since: a death took the whole fight with
 * it and left the others with no history, the blows of a duel counted as an exchange, and somebody
 * killed under consent was held in combat by the fight they had died in.
 */

/**
 * A death that opens a case closed the whole fight (FightRouting.closeOrCreateFallbackFight removes
 * it from the manager), and every hit after it started a new fight, so the survivors of a brawl lost
 * the record of who struck whom first. FightRouting.carryOn now puts the survivors' fight back.
 */
test('a death in a brawl does not wipe who struck first between the survivors', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const sa = watch(a.bot), sc = watch(c.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  // C stands apart from B, out of reach of a sword's sweep, so no blow on B touches C.
  const here = innerSpot();
  await gather(server, [a.username, c.username], here);
  await gather(server, [b.username], besides(here, 5));
  await armWithSwords(server, [a, c]);

  // A opens on C, then kills B. C never struck anybody yet.
  await strikeInReach(server, a, c);
  await chatLine(sc, new RegExp(`${a.username} is attacking you`));
  await beatToDeath(server, a, b);
  await latestCase(b.username);

  // C now hits back at the man who attacked him a few seconds ago, and kills him.
  await rested();
  await strikeInReach(server, c, a);
  await wait(400);
  // Nothing new started: C is defending himself in the fight A opened.
  expect(countOf(sc, /You started a fight with/)).toBe(0);
  expect(countOf(sa, new RegExp(`${c.username} is attacking you`))).toBe(0);
  await beatToDeath(server, c, a);
  await chatLine(sa, /You were killed/);
  const murder = await latestCase(a.username);
  expect(murder.selfDefence).toBe(true);
});

test('a death in a brawl leaves the survivors still in combat with each other', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), c = await createPlayer();
  const sa = watch(a.bot), sc = watch(c.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  // C stands apart from B, out of reach of a sword's sweep, so no blow on B touches C.
  const here = innerSpot();
  await gather(server, [a.username, c.username], here);
  await gather(server, [b.username], besides(here, 5));
  await armWithSwords(server, [a, c]);

  await strikeInReach(server, a, c);
  await rested();
  await strikeInReach(server, c, a);
  await beatToDeath(server, a, b);
  await latestCase(b.username);

  // A and C were trading blows a moment ago, and nothing has gone quiet.
  a.chat('/hs consent on');
  c.chat('/hs consent on');
  await wait(1000);
  expect(countOf(sa, /You're in a fight/)).toBe(1);
  expect(countOf(sc, /You're in a fight/)).toBe(1);
  if (countOf(sa, /You have consented/) > 0) a.chat('/hs consent off');
  if (countOf(sc, /You have consented/) > 0) c.chat('/hs consent off');
  await wait(400);
});

/**
 * A lawful hit was recorded as an exchange (FightDtoImp.recordExchangedPair had no lawful check), so
 * once a duel ended the first criminal blow between the two was not a "first exchange" and nobody
 * was told. recordExchangedPair now passes over a lawful hit. CLAUDE.md: a lawful hit "starts no
 * exchange".
 */
test('after an interrupted duel, the first blow that is a crime tells its victim and the bystanders', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), outsider = await createPlayer(), watcher = await createPlayer();
  const sa = watch(a.bot), sb = watch(b.bot), sw = watch(watcher.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  const here = innerSpot();
  await gather(server, [a.username, b.username, outsider.username], here);
  await gather(server, [watcher.username], besides(here, 4));
  await armWithSwords(server, [a, outsider]);
  await startDuel(a, b, sa, sb);

  await strikeInReach(server, a, b);
  await rested();
  await strikeInReach(server, outsider, b);
  await chatLine(sb, /is over, because .* got involved/);
  await wait(2600);
  const before = sb.chat.length;
  await strikeInReach(server, a, b);

  await wait(1500);
  expect(sb.chat.slice(before).filter(line => new RegExp(`${a.username} is attacking you`).test(line)).length).toBe(1);
  expect(sw.chat.filter(line => new RegExp(`${a.username} attacked ${b.username} near you`).test(line)).length).toBe(1);
});

/**
 * A death that opens no case leaves the fight open (DeathInvestigationListener stamps the blow and
 * returns), so the dead player is still "in combat" after respawning (CombatState), and cannot
 * withdraw the consent he died under while his killer keeps coming. A death that is a crime closes
 * the fight, so the same player killed without consent is out of combat at once.
 */
test('a player killed under consent can withdraw it once he has respawned', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer();
  const sv = watch(victim.bot);
  await server.execute(`tp ${player.username} ${FAR_AWAY}`);
  await gather(server, [killer.username, victim.username], innerSpot());
  await armWithSwords(server, [killer]);
  victim.chat('/hs consent on');
  await chatLine(sv, /You have consented/);
  await beatToDeath(server, killer, victim);
  await wait(1500);
  victim.chat('/hs consent off');
  await wait(1000);
  expect(countOf(sv, /You're in a fight/)).toBe(0);
  expect(countOf(sv, /You have withdrawn/)).toBe(1);
});
