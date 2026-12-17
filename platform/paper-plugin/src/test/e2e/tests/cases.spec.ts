import { test, expect, describe } from '@plugwright/runner';
import { Case, caseAbout, referenceOf, reportedMurder, statusOf, statusUntil } from '../lib/cases.js';
import { follow, labels, open, pageWith } from '../lib/files.js';
import { chatLine, db, dbUntil, dbValue, gather, hit, leaksInDialog, leaksSeen, settle, until, wait, watch } from '../lib/world.js';

/**
 * A murder from the death to the verdict: reported, claimed, worked, solved, and what each of
 * those does to the board, to the record and to the database.
 */

test('a victim can report their own death, once, and is refused once a detective has it', async ({ server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [killer.username, victim.username]);
  await hit(server, killer.username, victim.username, 100);
  expect(await chatLine(v, /You were killed/)).toMatch(/in the next 2m 0s/);
  const { id } = await caseAbout(victim.username);
  expect(statusOf(id)).toBe('NOT_REPORTED');
  await wait(700);

  victim.chat('/911');
  expect(await chatLine(v, /You reported .+'s corpse\. Detectives have been notified/)).toMatch(/Your reference is #[0-9A-F]{4}-[0-9A-F]{4}\./);
  await statusUntil(id, 'REPORTED');

  victim.chat('/911');
  await chatLine(v, /This case has already been reported\. Nothing changed\./);
  expect(statusOf(id)).toBe('REPORTED');
  expect(leaksSeen(v)).toEqual([]);
});

test('somebody who did not die and is looking at no body has nothing to report', async ({ player }) => {
  const seen = watch(player.bot);
  player.chat('/911');
  await chatLine(seen, /You're not looking at a body\. Look at the body and try again/);
});

test('a reported murder is on the emergency calls list and the case board, for staff', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);

  const calls = await open(player, '/hs calls');
  expect(calls.title).toBe('CASES » Emergency calls');
  expect(labels(calls).some(label => label.startsWith(victim.username))).toBe(true);

  const board = await open(player, '/cases');
  const unclaimed = await follow(player, board, /^Unclaimed \(\d+\)$/);
  expect(labels(unclaimed).some(label => label.startsWith(`${victim.username} Murder`) && label.endsWith('CLAIM'))).toBe(true);
  expect([...leaksInDialog(calls), ...leaksInDialog(board), ...leaksInDialog(unclaimed)]).toEqual([]);
  expect(murder.reference).toMatch(/^[0-9A-F]{4}-[0-9A-F]{4}$/);
});

describe.serial('a murder, worked by a detective', () => {
  let murder: Case;
  const names = { killer: '', victim: '' };

  test('claiming it from the board makes the claimer its detective and opens the case', async ({ player, server, createPlayer }) => {
    const killer = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    names.killer = killer.username; names.victim = victim.username;
    murder = await reportedMurder(server, killer, victim, [4, 5, 100]);
    await player.makeOp();
    await wait(400);
    const seen = watch(player.bot);

    const board = await open(player, '/cases');
    const unclaimed = await pageWith(player, await follow(player, board, /^Unclaimed/), `${victim.username} Murder`);
    const confirm = await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`));
    expect(confirm.title).toBe(`CASE #${murder.reference} » Claim`);
    expect(confirm.body).toEqual([`Claim case #${murder.reference} for ${victim.username}?`]);
    expect(confirm.exit?.label).toBe('Cancel');
    const file = await follow(player, confirm, 'Claim case');

    expect(file.title).toBe(`CASE #${murder.reference} » Case file`);
    expect(file.body[0]).toBe('✔ You claimed this case.');
    expect(file.body).toContain(`Case #${murder.reference} | Victim: ${victim.username}`);
    expect(file.body).toContain('Status: Open');
    expect(file.body).toContain('Cause of Death: Melee attack');
    expect(await chatLine(seen, /You've taken case/)).toContain(murder.reference);
    await statusUntil(murder.id, 'OPEN');
    expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
    expect(leaksInDialog(file)).toEqual([]);
  });

  test('the board moves it from Unclaimed to Your cases', async ({ player }) => {
    const board = await open(player, '/cases');
    expect(labels(board).filter(label => /^Your cases \(1\)$/.test(label)).length).toBe(1);
    const mine = await follow(player, board, /^Your cases/);
    expect(labels(mine).some(label => label.startsWith(`${names.victim} Murder`))).toBe(true);
  });

  test('the case file lists its suspect, every blow and the evidence bare hands leave', async ({ player }) => {
    const file = await open(player, `/hs investigation ${murder.reference}`);
    expect(labels(file)).toContain('Suspects (1)');
    expect(labels(file)).toContain('Attacks (3)');

    const suspects = await follow(player, file, 'Suspects (1)');
    expect(labels(suspects)).toEqual([names.killer]);
    const suspect = await follow(player, suspects, names.killer);
    const text = suspect.body.join('\n');
    expect(text).toContain(`${names.killer} is a suspect in the death of ${names.victim}.`);
    expect(text).toContain('Weapon: bare hands.');
    expect(text).toMatch(/Attacks: 3, total damage /);
    expect(text).toContain('Lethal blow: Yes.');

    const again = await open(player, `/hs investigation ${murder.reference}`);
    const attacks = await follow(player, again, 'Attacks (3)');
    expect(labels(attacks).filter(label => label.includes('[LETHAL]')).length).toBe(1);
    expect(labels(attacks).filter(label => label.includes('[NON LETHAL]')).length).toBe(2);

    const third = await open(player, `/hs investigation ${murder.reference}`);
    const evidence = await follow(player, third, /^Evidence \(\d+\)$/);
    expect(labels(evidence).some(label => label.startsWith('Chipped tooth'))).toBe(true);
    expect([...leaksInDialog(suspects), ...leaksInDialog(suspect), ...leaksInDialog(attacks), ...leaksInDialog(evidence)]).toEqual([]);
  });

  test('the steps start with the visit done and the rest still to do', async ({ player }) => {
    const file = await open(player, `/hs investigation ${murder.reference}`);
    const steps = await follow(player, file, 'My steps');
    expect(labels(steps).length).toBe(4);
    expect(labels(steps)[0]).toMatch(/^1\/4 Visit the Scene/);
    expect(labels(steps)[3]).toMatch(/^4\/4 Solve the case! Locked$/);
  });

  test('a second member of staff is not offered the case to claim, and opens it without becoming its detective', async ({ createPlayer }) => {
    const second = await createPlayer({ as: 'second' });
    await second.makeOp();
    await wait(400);

    // Other tests leave cases of their own unclaimed, so the board may or may not have the list;
    // either way this case is not on it.
    const board = await open(second, '/cases');
    // The list is only there when some case is unclaimed; this one never is.
    const unclaimed = labels(board).some(label => /^Unclaimed/.test(label))
      ? labels(await pageWith(second, await follow(second, board, /^Unclaimed/), `${names.victim} Murder`))
      : [];
    expect(unclaimed.filter(label => label.startsWith(`${names.victim} Murder`))).toEqual([]);
    const file = await open(second, `/hs investigation open ${murder.reference}`);
    expect(file.title).toBe(`CASE #${murder.reference} » Case file`);
    expect(labels(file)).not.toContain('Claim case');
    expect(file.body).not.toContain('✔ You claimed this case.');
    expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
  });

  test('solving it charges the suspect a wanted point with time and a fine, and tells the officers and not the suspect', async ({ player, server, createPlayer }) => {
    const killer = await createPlayer({ as: 'killer' });
    const k = watch(killer.bot), officer = watch(player.bot);
    await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
    await statusUntil(murder.id, 'SOLVED');

    const charge = await dbUntil('the wanted point for the solved case',
        `SELECT newWantedLevel - previousWantedLevel, sentenceMinutes, fineCents, actorIdentifier FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`,
        rows => rows.length === 1);
    expect(charge[0]).toEqual(['1', '15', '42000', 'system:case-solved']);
    expect(await chatLine(officer, /is now wanted at level 1/)).toContain(names.killer);
    expect(k.chat.filter(line => /wanted/i.test(line))).toEqual([]);
    expect(leaksSeen(officer)).toEqual([]);
  });

  test('a solved case leaves the board and stays in the killer\'s file as a case they were a suspect in', async ({ player }) => {
    const board = await open(player, '/cases');
    expect(labels(board).some(label => /^Your cases/.test(label))).toBe(false);
    const file = await open(player, `/hs player ${names.killer}`);
    expect(labels(file)).toContain('Cases (1)');
    const points = await follow(player, file, 'Wanted Points');
    expect(labels(points).some(label => label.includes('+1'))).toBe(true);
  });
});

test('a killing in self-defence can be solved without a wanted point for the defender', async ({ server, createPlayer }) => {
  const attacker = await createPlayer();
  const defender = await createPlayer();
  const a = watch(attacker.bot);
  await gather(server, [attacker.username, defender.username]);
  await hit(server, attacker.username, defender.username, 4);
  await hit(server, defender.username, attacker.username, 100);
  await chatLine(a, /You were killed/);
  await wait(700);
  attacker.chat('/911');
  await chatLine(a, /You reported .+'s corpse\. Detectives have been notified/);
  const { id } = await caseAbout(attacker.username);

  await server.execute(`hs admin investigation status ${referenceOf(id)} SOLVED`);
  await statusUntil(id, 'SOLVED');
  await settle();

  expect(db(`SELECT newWantedLevel FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${id}'`)).toEqual([]);
});

test('a detective may hold two cases and is refused a third on the screen', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(300);
  for (let n = 1; n <= 3; n++) {
    await reportedMurder(server, killer, victim);
    const unclaimed = await pageWith(player, await follow(player, await open(player, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
    const confirm = await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`));
    if (n <= 2) {
      const file = await follow(player, confirm, 'Claim case');
      expect(file.title).toMatch(/» Case file$/);
    } else {
      // The third is refused where it was asked: the button is gone and the reason is on screen.
      expect(labels(confirm)).not.toContain('Claim case');
      expect(confirm.body.join(' ')).toMatch(/case limit/);
    }
  }
});

test('an unknown case reference is refused by name, for every command that takes one', async ({ player }) => {
  await player.makeOp();
  await wait(300);
  const seen = watch(player.bot);
  for (const command of ['/hs investigation F000-0000', '/hs investigation open F000-0000', '/hs replay F000-0000', '/hs steps set F000-0000',
                         '/hs admin investigation status F000-0000 SOLVED', '/hs admin investigation delete F000-0000']) {
    const before = seen.chat.length;
    player.chat(command);
    await until(`an answer to ${command}`, () => seen.chat.slice(before).some(line => /No case matches F000-0000\./.test(line)), seen);
  }
  expect(leaksSeen(seen)).toEqual([]);
});

test('deleting a case shows what it would destroy first, and then takes every row of it', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim, [3, 100]);
  await dbUntil('the stored blows', `SELECT COUNT(*) FROM Attack WHERE investigationUuid = '${murder.id}'`, rows => rows[0][0] === '2');
  await player.makeOp();
  await wait(300);
  const seen = watch(player.bot);

  player.chat(`/hs admin investigation delete ${murder.reference}`);
  expect(await chatLine(seen, /This can't be undone\. It removes the scene, clues, corpse and history/)).toContain(victim.username);
  await chatLine(seen, /run it again with confirm on the end/);
  await settle();
  expect(dbValue(`SELECT COUNT(*) FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');

  player.chat(`/hs admin investigation delete ${murder.reference} confirm`);
  await dbUntil('the case gone', `SELECT COUNT(*) FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '0');
  for (const table of ['Attack', 'Fight', 'ItemClue', 'PlayerCorpseClue', 'StepInNotice']) {
    expect(dbValue(`SELECT COUNT(*) FROM ${table} WHERE investigationUuid = '${murder.id}'`)).toBe('0');
  }
  for (const table of ['MurderInvestigation', 'InvestigationDetective']) {
    expect(dbValue(`SELECT COUNT(*) FROM ${table} WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('0');
  }
  expect(leaksSeen(seen)).toEqual([]);
});
