import { test, expect, describe } from '@plugwright/runner';
import { Case, claim, reportedMurder, statusUntil } from '../lib/cases.js';
import { open } from '../lib/files.js';
import { perceive } from '../lib/perception.js';
import { relog } from '../lib/session.js';
import { OFFICER } from '../lib/tracking.js';
import { chatLine, dbUntil, grant, leaksSeen, until, wait, watch } from '../lib/world.js';

/**
 * What a detective, a victim, an officer and a bystander are each told, in chat, and what the
 * clickable parts of those lines do. A bystander with no permission stands by throughout, and is
 * told nothing a case is about.
 */

/** A line that names the case or its parties, which only the people it is for may read. */
const ABOUT_A_CASE = /New case|detective on|Held responsible/;

describe.serial('a death, as the people around it are told', () => {
  let murder: Case;
  const who = { detective: '', bystander: '', killer: '', victim: '' };
  const lines = {} as Record<keyof typeof who, ReturnType<typeof perceive>>;
  const chat = {} as Record<keyof typeof who, ReturnType<typeof watch>>;

  test('a detective is told of the new case with a link that opens it, and nobody else is', async ({ server, createPlayer }) => {
    const detective = await createPlayer({ as: 'detective' });
    const bystander = await createPlayer({ as: 'bystander' });
    const killer = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    const bots = { detective, bystander, killer, victim };
    for (const name of Object.keys(who) as (keyof typeof who)[]) {
      who[name] = bots[name].username;
      lines[name] = perceive(bots[name].bot);
      chat[name] = watch(bots[name].bot);
    }
    await grant(server, detective.username, 'detective');

    murder = await reportedMurder(server, killer, victim);

    const notice = await until('the new case notice', () => lines.detective.lines.find(line => /New case/.test(line.text)), chat.detective, 8000);
    expect(notice.text).toBe(`POLICE » New case: ${who.victim} Murder. [Click here]`);
    expect(notice.clicks).toEqual([{ action: 'run_command', value: `/hs investigation open ${murder.reference}` }]);
    // The link does what the case board's row does for a detective: asks whether to claim it.
    const asked = await open(detective, notice.clicks[0].value);
    expect(asked.title).toBe(`CASE #${murder.reference} » Claim`);

    await wait(1500);
    for (const other of ['bystander', 'killer', 'victim'] as const) {
      expect(lines[other].lines.map(line => line.text).filter(text => /New case/.test(text))).toEqual([]);
    }
    expect(leaksSeen(chat.detective)).toEqual([]);
  });

  test('the detective who claims it is told with a link to the case, and the others hear nothing of it', async ({ createPlayer }) => {
    const detective = await createPlayer({ as: 'detective' });
    await claim(detective, who.victim);

    const told = await until('the claim notice', () => lines.detective.lines.find(line => /You.ve taken case/.test(line.text)), chat.detective, 8000);
    expect(told.text).toBe(`POLICE » You've taken case #${murder.reference}. [Open the case]`);
    expect(told.clicks).toEqual([{ action: 'run_command', value: `/hs investigation open ${murder.reference}` }]);
    // Now that it is theirs, the same link opens the case file.
    const file = await open(detective, told.clicks[0].value);
    expect(file.title).toBe(`CASE #${murder.reference} » Case file`);

    for (const other of ['bystander', 'killer', 'victim'] as const) {
      expect(lines[other].lines.map(line => line.text).filter(text => /You.ve taken case/.test(text))).toEqual([]);
    }
  });

  test('when it is solved the victim is told who is held responsible, and nobody else is told who that is', async ({ server }) => {
    await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
    await statusUntil(murder.id, 'SOLVED');

    const told = await chatLine(chat.victim, /The case into your death has been solved/);
    expect(told).toBe(`POLICE » The case into your death has been solved. Held responsible: ${who.killer}`);
    await wait(1500);
    for (const other of ['detective', 'bystander', 'killer'] as const) {
      expect(chat[other].chat.filter(line => /Held responsible/.test(line))).toEqual([]);
    }
    expect(chat.bystander.chat.filter(line => ABOUT_A_CASE.test(line))).toEqual([]);
    expect(leaksSeen(chat.victim)).toEqual([]);
  });
});

test('officers are told when a wanted player logs in, and a bystander is not', async ({ server, createPlayer }) => {
  const officer = await createPlayer();
  const bystander = await createPlayer();
  const crook = await createPlayer();
  await grant(server, officer.username, ...OFFICER);
  await server.execute(`hs admin wanted ${crook.username} add 2 20 300 Robbery by ${crook.username}`);
  await dbUntil('the wanted level', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Robbery by ${crook.username}'`, rows => rows[0][0] === '1');
  const told = watch(officer.bot);
  const ignorant = watch(bystander.bot);

  await relog(server, crook);

  expect(await chatLine(told, /Wanted player online/, 8000)).toBe(`POLICE » Wanted player online: ${crook.username}, level 2.`);
  await wait(1500);
  expect(ignorant.chat.filter(line => /Wanted player online/.test(line))).toEqual([]);
  expect(leaksSeen(told)).toEqual([]);
});
