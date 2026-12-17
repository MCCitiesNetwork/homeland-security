import { test, expect } from '@plugwright/runner';
import { casesInFile } from '../lib/files.js';
import { casesAbout, casesAboutUntil, chatLine, db, dbUntil, gather, hit, hurt, leaksSeen, NO_CRIME_ARENA, respawn, settle, until, wait, watch } from '../lib/world.js';

/**
 * Who a death is blamed on. Every rule here is one the plugin got wrong in production once:
 * bystanders named as suspects, a tap charged for a fall, a defender charged for defending.
 */

test('the first blow tells both players, and nobody else', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const far = await createPlayer();
  const a = watch(player.bot), v = watch(victim.bot), f = watch(far.bot);
  await gather(server, [player.username, victim.username]);
  // Further from every spot on the floor than defend-others-notice-radius-blocks (25), and in no
  // police region: the arena only switches murder cases off, and nobody is hurt there.
  await server.execute(`tp ${far.username} ${NO_CRIME_ARENA}`);

  await hit(server, player.username, victim.username, 2);

  expect(await chatLine(a, /You started a fight with/)).toBe(`POLICE » You started a fight with ${victim.username} using your bare hands.`);
  expect(await chatLine(v, /is attacking you/)).toContain('You may defend yourself');
  await wait(800);
  expect(f.chat.filter(line => /fight|attacking|step in/i.test(line))).toEqual([]);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
});

test('a second attacker joining in is not a reason to tell the first he may defend the victim', async ({ player, server, createPlayer }) => {
  const second = await createPlayer();
  const victim = await createPlayer();
  const onlooker = await createPlayer();
  const first = watch(player.bot), o = watch(onlooker.bot);
  await gather(server, [player.username, second.username, victim.username, onlooker.username]);

  await hit(server, player.username, victim.username, 2);
  await chatLine(first, /You started a fight/);
  await hit(server, second.username, victim.username, 2);

  // Somebody who only stood there is told, twice: once for each attacker.
  await until('both notices', () => o.chat.filter(line => /You can step in to defend them/.test(line)).length === 2, o);
  await wait(600);
  expect(first.chat.filter(line => /step in to defend/.test(line))).toEqual([]);
});

test('a second blow in the same fight says nothing more', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const a = watch(player.bot), v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);
  await hit(server, player.username, victim.username, 2);
  await chatLine(a, /You started a fight/);
  await hit(server, player.username, victim.username, 2);
  await hit(server, victim.username, player.username, 2);
  await wait(1200);

  expect(a.chat.filter(line => /started a fight|is attacking you/.test(line)).length).toBe(1);
  expect(v.chat.filter(line => /started a fight|is attacking you/.test(line)).length).toBe(1);
});

test('a killing opens one case, stores every blow, and marks only the last as the one that killed', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);

  await hit(server, killer.username, victim.username, 3);
  await hit(server, killer.username, victim.username, 4);
  await hit(server, killer.username, victim.username, 100);

  expect(await chatLine(v, /You were killed/)).toMatch(/Report it with \/911/);
  await casesAboutUntil(victim.username, 1);
  const [[status, type]] = db(`SELECT status, investigationType FROM Investigation WHERE titlePlainText LIKE '${victim.username} %'`);
  expect(status).toBe('NOT_REPORTED');
  expect(type).toBe('MURDER');
  const blows = await dbUntil('three stored blows',
      `SELECT a.damage, a.wasLethal, a.wasHit FROM Attack a JOIN Investigation i ON i.investigationUniqueIdentifier = a.investigationUuid WHERE i.titlePlainText LIKE '${victim.username} %' ORDER BY a.dealtOrder`,
      rows => rows.length === 3);
  expect(blows.map(row => row[1])).toEqual(['0', '0', '1']);
  expect(blows.every(row => row[2] === '1')).toBe(true);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
  expect(leaksSeen(v)).toEqual([]);
});

test('somebody who only stood there is not a suspect', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const bystander = await createPlayer();
  await gather(server, [killer.username, victim.username, bystander.username]);

  await hit(server, killer.username, victim.username, 5);
  await hit(server, killer.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, bystander.username)).toEqual([]);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('a tap is not a share of a killing somebody else did', async ({ player, server, createPlayer }) => {
  const tapper = await createPlayer();
  const killer = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [tapper.username, killer.username, victim.username]);

  // Twenty points of health between two dealers: a fair share is ten, and eight clears the bar.
  await hit(server, tapper.username, victim.username, 1);
  await hit(server, killer.username, victim.username, 19);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, tapper.username)).toEqual([]);
  expect(await casesInFile(player, killer.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('two who each did their share are both suspects, whoever landed the last blow', async ({ player, server, createPlayer }) => {
  const first = await createPlayer();
  const second = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [first.username, second.username, victim.username]);

  // Twenty points between two dealers: a fair share is ten, and the bar is 0.8 of it, eight
  // (blame-fair-share-fraction). The first dealt nine, the second eleven: both clear it.
  await hit(server, first.username, victim.username, 9);
  await hit(server, second.username, victim.username, 9);
  await hit(server, second.username, victim.username, 2);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, first.username)).toEqual([`${victim.username} Murder | Suspect`]);
  expect(await casesInFile(player, second.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('the one who was attacked first and killed their attacker acted in self-defence', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const defender = await createPlayer();
  await gather(server, [attacker.username, defender.username]);

  await hit(server, attacker.username, defender.username, 4);
  await hit(server, defender.username, attacker.username, 100);
  await casesAboutUntil(attacker.username, 1);

  const flag = await dbUntil('the self-defence flag',
      `SELECT m.isSelfDefence FROM MurderInvestigation m JOIN Investigation i ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${attacker.username} %'`,
      rows => rows.length === 1);
  expect(flag[0][0]).toBe('1');
});

test('the one who struck first and then killed did not act in self-defence', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [attacker.username, victim.username]);

  await hit(server, attacker.username, victim.username, 4);
  await hit(server, victim.username, attacker.username, 3);
  await hit(server, attacker.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  const flag = await dbUntil('the self-defence flag',
      `SELECT m.isSelfDefence FROM MurderInvestigation m JOIN Investigation i ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${victim.username} %'`,
      rows => rows.length === 1);
  expect(flag[0][0]).toBe('0');
});

test('a death nobody had a hand in opens no case', async ({ server, createPlayer }) => {
  const victim = await createPlayer();
  await gather(server, [victim.username]);
  await hurt(server, victim.username, 100, 'minecraft:fall');
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('killing yourself opens no case', async ({ server, createPlayer }) => {
  const victim = await createPlayer();
  await gather(server, [victim.username]);
  await hit(server, victim.username, victim.username, 100);
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('/kill opens no case, even just after somebody hit them', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [tapper.username, victim.username]);
  await hit(server, tapper.username, victim.username, 1);
  await wait(1500);
  await server.execute(`kill ${victim.username}`);
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('a tap, and then a fall of their own much later, is nobody\'s murder', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [tapper.username, victim.username]);
  await hit(server, tapper.username, victim.username, 1);
  // Past the moment a hazard would count as the hitter's doing.
  await wait(2500);
  await hurt(server, victim.username, 100, 'minecraft:cactus');
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('somebody beaten to their last heart is a murder even when the world finishes them', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [attacker.username, victim.username]);
  await hit(server, attacker.username, victim.username, 18);
  await wait(2500);
  await hurt(server, victim.username, 2, 'minecraft:cactus');
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, attacker.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('a fall far harder than it needed to be does not clear whoever beat them down', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [attacker.username, victim.username]);
  await hit(server, attacker.username, victim.username, 9);
  await hit(server, attacker.username, victim.username, 9);
  await wait(2500);
  // A hundred damage onto one heart is one heart of harm: eighteen of the twenty were the attacker's.
  await hurt(server, victim.username, 100, 'minecraft:cactus');
  await casesAboutUntil(victim.username, 1);

  const stored = db(`SELECT a.damage FROM Attack a JOIN Investigation i ON i.investigationUniqueIdentifier = a.investigationUuid WHERE i.titlePlainText LIKE '${victim.username} %' ORDER BY a.dealtOrder`).map(row => Number(row[0]));
  expect(stored).toEqual([9, 9, 2]);
  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, attacker.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('a last blow far harder than it needed to be does not clear the other attacker', async ({ player, server, createPlayer }) => {
  const first = await createPlayer();
  const second = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [first.username, second.username, victim.username]);

  await hit(server, first.username, victim.username, 9);
  await hit(server, second.username, victim.username, 9);
  await hit(server, second.username, victim.username, 100);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, first.username)).toEqual([`${victim.username} Murder | Suspect`]);
  expect(await casesInFile(player, second.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('lava straight after a blow is the hitter\'s killing', async ({ player, server, createPlayer }) => {
  const attacker = await createPlayer();
  const victim = await createPlayer();
  await gather(server, [attacker.username, victim.username]);
  // Lava on the tick of the blow, inside hazard-kill-start-seconds (1.0), and more than the blow so
  // it lands. Two console commands are two round trips; the test server's e2e:hit_then_lava
  // function (written by the build script) runs both on one tick.
  const ran = await server.execute(`function e2e:hit_then_lava {victim:"${victim.username}",attacker:"${attacker.username}"}`);
  expect(ran.replace(/§./g, '')).toMatch(/^Running function e2e:hit_then_lava/);
  await casesAboutUntil(victim.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, attacker.username)).toEqual([`${victim.username} Murder | Suspect`]);
});

test('where a region switches murder cases off, a killing opens none', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const seen = watch(victim.bot);
  await gather(server, [killer.username, victim.username], NO_CRIME_ARENA);
  await hit(server, killer.username, victim.username, 5);
  await hit(server, killer.username, victim.username, 100);
  // The killing has to have happened: a region nobody is a member of refuses PvP unless it says otherwise.
  await chatLine(seen, new RegExp(`${victim.username} was (slain|killed) by ${killer.username}`));
  await settle();
  expect(casesAbout(victim.username)).toBe(0);
});

test('a fight shows a bar naming the opponent, and when the fight ends the bar goes and FIGHT OVER flashes', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const killer = await createPlayer();
  const a = watch(player.bot), v = watch(victim.bot);
  await gather(server, [player.username, victim.username, killer.username]);

  await hit(server, player.username, victim.username, 2);

  expect(await until('the fight bar of the attacker', () => a.bossBars.find(title => /IN A FIGHT/.test(title)), a, 8000)).toContain(victim.username);
  expect(await until('the fight bar of the victim', () => v.bossBars.find(title => /IN A FIGHT/.test(title)), v, 8000)).toContain(player.username);

  // A death ends the dead player's fight at once, with no wait for the clock.
  await hit(server, killer.username, player.username, 100);

  await until('the bar taken away', () => a.bossBars.at(-1) === '(removed)', a, 8000);
  await until('FIGHT OVER above the hotbar', () => a.actionBars.find(line => /FIGHT OVER/.test(line)), a, 8000);
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
});

test('after a death the survivor is told the fight is over, and the dead player is told once they are back', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const a = watch(player.bot), v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  await hit(server, player.username, victim.username, 2);
  await hit(server, player.username, victim.username, 100);

  const told = await chatLine(a, /died\. Your fight with them is over/);
  expect(told).toContain(victim.username);
  expect(told).toContain('killing them before they attack you is a crime');

  await respawn(victim.bot);
  const back = await chatLine(v, /Your fight with .* is over/);
  expect(back).toContain(player.username);
  expect(back).toContain('you start a new one');
  expect([...leaksSeen(a), ...leaksSeen(v)]).toEqual([]);
});
