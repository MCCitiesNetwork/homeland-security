import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { casesAbout, casesAboutUntil, chatLine, dbUntil, gather, hit, leaksSeen, respawn, selfDefenceOf, settle, until, uuidOf, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';

/**
 * When killing somebody is no crime: they consented, the two are duelling, or the killer has hit
 * the kill limit and cannot hurt them at all. Each of these is asked by the death, the kill limit
 * and the fight notices alike, so a mistake here shows up in three places.
 */

// ---------------------------------------------------------------- consent

test('a player who consented to being killed dies without a case, and is told what consent means', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  victim.chat('/hs consent on');
  expect(await chatLine(v, /You have consented to being killed/)).toContain('Your death will open no case');
  await hit(server, player.username, victim.username, 100);
  await settle();

  expect(casesAbout(victim.username)).toBe(0);
  expect(leaksSeen(v)).toEqual([]);
});

test('a player who consented and struck back is not charged', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  victim.chat('/hs consent on');
  await chatLine(v, /You have consented/);
  await hit(server, player.username, victim.username, 2);
  expect(await chatLine(v, /is attacking you/)).toContain('You may defend yourself');
  await hit(server, victim.username, player.username, 100);
  await settle();

  // The attacker had not consented, so their death opens a case, with the consenting player named
  // and judged as defending: the stored self-defence flag is set.
  await casesAboutUntil(player.username, 1);
  await dbUntil('the case judged as self-defence', selfDefenceOf(player.username), rows => rows[0]?.[0] === '1');
});

test('withdrawing consent makes the next killing a crime again', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  victim.chat('/hs consent on');
  await chatLine(v, /You have consented/);
  victim.chat('/hs consent off');
  expect(await chatLine(v, /You have withdrawn your consent/)).toContain('investigated as a crime again');
  await hit(server, player.username, victim.username, 100);

  await casesAboutUntil(victim.username, 1);
});

test('consent is asked of the one who dies, not the one who kills', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const k = watch(player.bot);
  await gather(server, [player.username, victim.username]);

  player.chat('/hs consent on');
  await chatLine(k, /You have consented/);
  await hit(server, player.username, victim.username, 100);

  await casesAboutUntil(victim.username, 1);
});

test('consent cannot be changed in the middle of a fight', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  await hit(server, player.username, victim.username, 2);
  victim.chat('/hs consent on');
  expect(await chatLine(v, /You're in a fight/)).toContain('Wait until it\'s over to change this');
  await hit(server, player.username, victim.username, 100);

  // The refusal held: this is still a crime.
  await casesAboutUntil(victim.username, 1);
});

test('anybody can ask whether another player has consented', async ({ player, createPlayer }) => {
  const other = await createPlayer();
  const a = watch(player.bot), o = watch(other.bot);

  player.chat(`/hs consent ${other.username}`);
  expect(await chatLine(a, /hasn't consented to being killed/)).toContain(other.username);
  other.chat('/consent on');
  await chatLine(o, /You have consented/);
  player.chat(`/consent ${other.username}`);
  expect(await chatLine(a, /has consented to being killed/)).toContain('Their death would open no case');
  player.chat('/hs consent');
  expect(await chatLine(a, /You haven't consented to being killed/)).toContain('/consent on');
  player.chat('/hs consent somebody_not_here');
  expect(await chatLine(a, /isn't online to check/)).toContain('somebody_not_here');
});

test('consent is kept when the player leaves and comes back', async ({ player }) => {
  const seen = watch(player.bot);
  player.chat('/hs consent on');
  await chatLine(seen, /You have consented/);
  await dbUntil('the stored consent', `SELECT consentToKills FROM PlayerSettings WHERE playerUniqueIdentifier = '${uuidOf(player.bot)}'`, rows => rows[0]?.[0] === '1');
  seen.stop();

  await player.rejoin();
  const again = watch(player.bot);
  player.chat('/hs consent');
  expect(await chatLine(again, /You have consented to being killed/)).toContain('/consent off');
});

// ---------------------------------------------------------------- duels

async function startDuel(a: PlayerWrapper, b: PlayerWrapper, sa: Seen, sb: Seen): Promise<void> {
  a.chat(`/duel ${b.username}`);
  await chatLine(sa, /You challenged .* to a duel/);
  await chatLine(sb, /challenged you to a duel/);
  b.chat(`/duel accept ${a.username}`);
  await chatLine(sa, /Your duel with .* has started/);
  await chatLine(sb, /Your duel with .* has started/);
}

test('a challenge tells both, and accepting it starts the duel for both', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);

  player.chat(`/duel ${rival.username}`);
  expect(await chatLine(a, /You challenged/)).toContain(rival.username);
  const received = await chatLine(b, /challenged you to a duel/);
  expect(received).toContain(player.username);
  expect(received).toContain('a kill between you two opens no case');
  expect(received).toMatch(/\[View\].*\[Accept\].*\[Decline\]/);

  rival.chat(`/duel accept ${player.username}`);
  expect(await chatLine(a, /has started/)).toContain(rival.username);
  expect(await chatLine(b, /has started/)).toContain(player.username);
  expect([...leaksSeen(a), ...leaksSeen(b)]).toEqual([]);
});

test('a kill between two duellists opens no case and ends the duel', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  await hit(server, player.username, rival.username, 5);
  await hit(server, player.username, rival.username, 100);

  expect(await chatLine(a, /ended with a death, and no case was opened/)).toContain(rival.username);
  expect(await chatLine(b, /ended with a death, and no case was opened/)).toContain(player.username);
  await settle();
  expect(casesAbout(rival.username)).toBe(0);
  // Blows inside a duel are lawful: nobody is told they may defend themselves.
  expect(b.chat.filter(line => /You may defend yourself/.test(line))).toEqual([]);
});

test('a duel shows the DUEL bar, and when it ends the bar goes and DUEL OVER flashes', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  expect(await until('the duel bar of the challenger', () => a.bossBars.find(title => /DUEL/.test(title)), a, 8000)).toContain(rival.username);
  expect(await until('the duel bar of the other', () => b.bossBars.find(title => /DUEL/.test(title)), b, 8000)).toContain(player.username);

  await hit(server, player.username, rival.username, 100);

  await until('the bar taken away', () => b.bossBars.at(-1) === '(removed)', b, 8000);
  await until('DUEL OVER above the hotbar', () => b.actionBars.find(line => /DUEL OVER/.test(line)), b, 8000);
  await until('DUEL OVER for the winner too', () => a.actionBars.find(line => /DUEL OVER/.test(line)), a, 8000);
  expect([...leaksSeen(a), ...leaksSeen(b)]).toEqual([]);
});

test('once a duel has ended with a death, the next kill between the two is a crime', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);
  await hit(server, player.username, rival.username, 100);
  await chatLine(a, /ended with a death/);
  await wait(800);
  await gather(server, [player.username, rival.username]);

  await hit(server, player.username, rival.username, 100);

  await casesAboutUntil(rival.username, 1);
});

test('declining a duel tells both, and a kill afterwards is a crime', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);

  player.chat(`/duel ${rival.username}`);
  await chatLine(b, /challenged you to a duel/);
  rival.chat(`/duel decline ${player.username}`);
  expect(await chatLine(b, /You declined/)).toContain(player.username);
  expect(await chatLine(a, /declined your duel/)).toContain(rival.username);

  await hit(server, player.username, rival.username, 100);
  await casesAboutUntil(rival.username, 1);
});

test('a duel is refused for yourself, for somebody offline, and for a challenge that was never made', async ({ player, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot);

  player.chat(`/duel ${player.username}`);
  await chatLine(a, /You can't duel yourself/);
  player.chat('/duel somebody_not_here');
  expect(await chatLine(a, /isn't online/)).toContain('somebody_not_here');
  player.chat(`/duel accept ${rival.username}`);
  expect(await chatLine(a, /hasn't challenged you to a duel, or the challenge ran out/)).toContain(rival.username);
  player.chat(`/duel decline ${rival.username}`);
  await until('a second refusal', () => a.chat.filter(line => /hasn't challenged you/.test(line)).length >= 2, a);
  player.chat('/duel end');
  await chatLine(a, /You aren't in a duel/);
});

test('nobody can start a duel in the middle of a fight', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const other = await createPlayer();
  const a = watch(player.bot), o = watch(other.bot);
  await gather(server, [player.username, rival.username, other.username]);

  await hit(server, player.username, rival.username, 2);
  player.chat(`/duel ${rival.username}`);
  await chatLine(a, /You're in a fight/);
  other.chat(`/duel ${rival.username}`);
  expect(await chatLine(o, /is in a fight/)).toContain(rival.username);
});

test('ending a duel tells both, and a kill afterwards is a crime', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  player.chat('/duel end');
  expect(await chatLine(a, /You ended your duel with/)).toContain(rival.username);
  expect(await chatLine(b, /ended your duel/)).toContain(player.username);

  await hit(server, player.username, rival.username, 100);
  await casesAboutUntil(rival.username, 1);
});

test('a duellist who is already duelling cannot be challenged, and cannot challenge', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const third = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot), c = watch(third.bot);
  await gather(server, [player.username, rival.username, third.username]);
  await startDuel(player, rival, a, b);

  third.chat(`/duel ${player.username}`);
  expect(await chatLine(c, /is already in a duel/)).toContain(player.username);
  player.chat(`/duel ${third.username}`);
  await chatLine(a, /You're already in a duel/);
});

test('an outsider who hits a duellist ends the duel for all three, and the outsider\'s kill is a crime', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const outsider = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot), c = watch(outsider.bot);
  await gather(server, [player.username, rival.username, outsider.username]);
  await startDuel(player, rival, a, b);

  await hit(server, outsider.username, rival.username, 3);

  expect(await chatLine(a, /is over, because .* got involved/)).toContain(outsider.username);
  expect(await chatLine(b, /is over, because .* got involved/)).toContain(outsider.username);
  expect(await chatLine(c, /is over, because you got involved/)).toMatch(/The duel between/);
  await until('the flashing line above the hotbar', () => a.actionBars.some(line => /DUEL INTERRUPTED/.test(line)), a);
  expect(c.actionBars.some(line => /DUEL INTERRUPTED/.test(line))).toBe(true);

  await hit(server, outsider.username, rival.username, 100);
  await casesAboutUntil(rival.username, 1);
});

test('a duellist who hits an outsider ends the duel too', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const outsider = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username, outsider.username]);
  await startDuel(player, rival, a, b);

  await hit(server, player.username, outsider.username, 3);

  expect(await chatLine(a, /is over, because .* got involved/)).toContain(outsider.username);
  expect(await chatLine(b, /is over, because .* got involved/)).toContain(outsider.username);
});

test('a duellist who dies to something else ends the duel without a promise about a case', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  await server.execute(`kill ${rival.username}`);

  expect(await chatLine(a, /is over, because one of you died/)).toContain(rival.username);
  await chatLine(b, /is over, because one of you died/);
  expect(a.chat.filter(line => /no case was opened/.test(line))).toEqual([]);
});

test('a duel is over when one of the two leaves', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  rival.bot.quit();

  expect(await chatLine(a, /left, so your duel is over/)).toContain(rival.username);
});

// ---------------------------------------------------------------- the kill limit

test('after three kills of one player the killer cannot hurt them again, and is told for how long', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const k = watch(player.bot);
  for (let kill = 1; kill <= 3; kill++) {
    await gather(server, [player.username, victim.username]);
    await wait(400);
    await hit(server, player.username, victim.username, 100);
    await casesAboutUntil(victim.username, kill);
  }
  expect(await chatLine(k, /You have reached the kill limit against/)).toContain(victim.username);

  await gather(server, [player.username, victim.username]);
  await wait(400);
  // Read before the blow, not assumed full: a victim who respawned high may have landed before the
  // teleport, and the fall is no business of this test.
  const before = victim.bot.health;
  await hit(server, player.username, victim.username, 100);
  await settle();

  expect(await chatLine(k, /You can't hurt .* yet/)).toContain(victim.username);
  expect(before).toBeGreaterThan(0);
  expect(victim.bot.health).toBe(before);
  expect(casesAbout(victim.username)).toBe(3);
  expect(leaksSeen(k)).toEqual([]);
});

test('a duel ended by a death says nothing of a fight when the two only ever fought inside it', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  await startDuel(player, rival, a, b);

  await hit(server, player.username, rival.username, 5);
  await hit(server, player.username, rival.username, 100);
  await chatLine(a, /ended with a death, and no case was opened/);
  await respawn(rival.bot);
  await settle();

  expect(a.chat.filter(line => /Your fight with/.test(line))).toEqual([]);
  expect(b.chat.filter(line => /Your fight with/.test(line))).toEqual([]);
});
