import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import type { Entity } from 'prismarine-entity';
import { attacksOf, give, idOf, lookAt, rested, shoot, use } from '../lib/combat.js';
import { casesInFile } from '../lib/files.js';
import { casesAbout, casesAboutUntil, chatLine, dbUntil, settle, until, wait, watch } from '../lib/world.js';
import {
  blockAt, clear, deathOf, duel, entityNamed, evidenceOf, feelsKnockback, fill, hazardHitsOf, KNOCKBACK_STICK, ledgePoint, roomyPoint,
  killsCounted, ledge, maxHealth, petCaseAttacks, settled, Spot, standAt, strikeFacing, tamedWolf, unhurt, walkToward,
} from '../lib/combat-hazards.js';

type Console = { execute(command: string): Promise<unknown> };

/**
 * Deaths where what killed has no attacker on it - a fall, lava, a cactus, TNT, a wolf - and the
 * plugin has to work out who is behind it. Each is made with the real mechanic: a swing that
 * knocks somebody off a ledge, a block of lava, TNT lit with flint and steel. fights.spec.ts holds
 * the same rules with /damage.
 *
 * The windows are the shipped ones in investigation-lifecycle.yml: a hazard has to start within
 * hazard-kill-start-seconds (1) of the hit or the landing, then counts for hazard-kill-window-seconds
 * (5), and a fall somebody was sent on counts for hazard-kill-max-flight-seconds (10).
 */

/**
 * The wolf a bot sees standing on a block, so a wolf a test before left behind is never taken for it.
 * A wolf that is only there to be struck is summoned with NoAI, or it strolls off the block first.
 */
function wolfAt(who: Bot, x: number, z: number): Promise<Entity> {
  return until(`${who.username} seeing the wolf at ${x} ${z}`, () => Object.values(who.bot.entities).find(entity =>
    entity.name === 'wolf' && Math.abs(entity.position.x - (x + 0.5)) < 0.8 && Math.abs(entity.position.z - (z + 0.5)) < 0.8));
}

type Bot = PlayerWrapper;

/** The cases a player's file lists, as staff see them. */
async function filed(staff: Bot, name: string): Promise<string[]> {
  await staff.makeOp();
  await wait(400);
  return casesInFile(staff, name);
}

/** Two players on a ledge 25 blocks up, the victim on its far end: a fall from it kills. */
async function onLedge(server: Console, hitter: Bot, victim: Bot): Promise<{ at: Spot; y: number }> {
  feelsKnockback(hitter, victim);
  const at = ledgePoint();
  const y = await ledge(server, at, 25);
  await standAt(server, hitter, at.x, y, at.z);
  await standAt(server, victim, at.x + 1, y, at.z);
  await settled(hitter);
  await settled(victim);
  return { at, y };
}

/**
 * A ledge 25 blocks up, three blocks across and five deep, the victim on its east edge and the
 * tapper beside them to the south, so a punch pushes the victim along the edge and not off it. A
 * punch sends somebody further than it looks: two or three blocks, most of it in the air.
 */
async function onWideLedge(server: Console, tapper: Bot, victim: Bot): Promise<{ at: Spot; y: number }> {
  feelsKnockback(tapper, victim);
  const at = ledgePoint();
  await fill(server, at.x - 1, 124, at.z - 3, at.x + 1, 124, at.z + 1, 'minecraft:stone');
  await standAt(server, victim, at.x + 1, 125, at.z);
  await standAt(server, tapper, at.x + 1, 125, at.z + 1);
  await settled(tapper);
  await settled(victim);
  return { at, y: 125 };
}

/** The hitter to the west of the victim on the floor, with whatever is to the victim's east. */
async function onFloor(server: Console, hitter: Bot, victim: Bot): Promise<Spot> {
  feelsKnockback(hitter, victim);
  const at = roomyPoint();
  await standAt(server, hitter, at.x - 1, 100, at.z);
  await standAt(server, victim, at.x, 100, at.z);
  await settled(hitter);
  await settled(victim);
  return at;
}

/** A lava source sunk into the floor, one block deep, so it cannot spread. */
async function lavaPit(server: Console, x: number, z: number): Promise<void> {
  await server.execute(`setblock ${x} 98 ${z} minecraft:stone`);
  await server.execute(`setblock ${x} 99 ${z} minecraft:lava`);
}

// ---------------------------------------------------------------- a fall somebody was sent on

test('a player knocked off a ledge dies of the fall, and the fall is the hitter\'s hit and kill', async ({ player, server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const { at } = await onLedge(server, hitter, victim);
  try {
    await give(server, hitter, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(hitter, victim);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    expect(hits.map(hit => [hit.damageType, hit.wasHit, hit.wasLethal])).toEqual([['WEAPON', true, false], ['HAZARD', true, true]]);
    const fall = hits[1];
    expect(fall.damager).toBe('FALL');
    expect(fall.attacker).toBe(idOf(hitter));
    expect(fall.answering).toBe(idOf(hitter));
    expect(fall.lawful).toBe(false);
    // The stick that sent them is kept as what the fall was dealt with.
    expect(fall.hasWeapon).toBe(true);
    await until('the kill counted for the hitter', () => killsCounted(hitter, victim) === 1);
    expect(await filed(player, hitter.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('a tap on a ledge and a step off it straight after is the tapper\'s fall', async ({ player, server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  const { at } = await onWideLedge(server, tapper, victim);
  try {
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(tapper, victim);
    // Well inside hazard-kill-start-seconds: they are over the edge within half a second.
    await walkToward(victim, at.x + 8, at.z + 0.5, 700);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const falls = hazardHitsOf(victim.username);
    expect(falls.map(fall => [fall.damager, fall.answering, fall.wasLethal])).toEqual([['FALL', idOf(tapper), true]]);
    expect(await filed(player, tapper.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('a tap on a ledge and a walk off it two seconds later is nobody\'s fall', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  const { at, y } = await onWideLedge(server, tapper, victim);
  try {
    await rested();
    await strikeFacing(tapper, victim);
    await wait(2000);
    // Past hazard-kill-start-seconds, and still on the ledge: the tap sent them nowhere.
    expect(Math.round(victim.bot.entity.position.y)).toBe(y);
    const dead = deathOf(victim);
    // Until they are off it: one walk can fall short of the edge late in a full run.
    for (let walks = 0; walks < 4 && victim.bot.entity.position.y > y - 1; walks++) {
      await walkToward(victim, at.x + 8, victim.bot.entity.position.z, 700);
    }
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

test('a tap on a ledge and a step off it at once the other way, back past where they stood, is nobody\'s fall', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  const { at } = await onWideLedge(server, tapper, victim);
  try {
    // They hold most of the punch, so they are still by the edge to step off it.
    await server.execute(`attribute ${victim.username} minecraft:knockback_resistance base set 0.7`);
    // The tapper to their south-west: the punch pushes them north-east, and they go off south-east.
    await standAt(server, tapper, at.x, 125, at.z + 1);
    await settled(tapper);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(tapper, victim);
    await walkToward(victim, at.x + 3, at.z + 3.5, 700);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

/**
 * A block where their head is suffocates them. On this server a bot takes the first point of it and
 * no more, so the victim has two points: the tap's and the block's. A tap and the world are then a
 * fair share each, so the case opens either way, and the stored hit says whose the block was.
 */
for (const [when, pause, charged] of [['just after', 600, true], ['two seconds after', 2000, false]] as [string, number, boolean][]) {
  test(`a block put where their head is ${when} a tap: suffocating is ${charged ? 'the tapper\'s' : 'nobody\'s'}`, async ({ server, createPlayer }) => {
    const tapper = await createPlayer();
    const victim = await createPlayer();
    const at = await onFloor(server, tapper, victim);
    try {
      await server.execute(`attribute ${victim.username} minecraft:knockback_resistance base set 1`);
      await maxHealth(server, victim, 2);
      await rested();
      const dead = deathOf(victim);
      await strikeFacing(tapper, victim);
      // Past the half second the tap leaves them unhurtable, and for the first, inside the second
      // a hazard has to start in.
      await wait(pause);
      const { x, z } = victim.bot.entity.position;
      await server.execute(`setblock ${Math.floor(x)} 101 ${Math.floor(z)} minecraft:stone`);
      await dead;
      await casesAboutUntil(victim.username, 1);
      const lethal = attacksOf(victim.username).filter(hit => hit.wasLethal);
      expect(lethal.map(hit => [hit.damageType, hit.damager, hit.answering])).toEqual(
        [charged ? ['HAZARD', 'SUFFOCATION', idOf(tapper)] : ['ANONYMOUS', null, null]]);
    } finally {
      await clear(server, at);
    }
  });
}

test('a hit on somebody already falling takes nothing of the fall from whoever sent them', async ({ player, server, createPlayer }) => {
  const sender = await createPlayer();
  const victim = await createPlayer();
  const tapper = await createPlayer();
  const { at } = await onLedge(server, sender, victim);
  try {
    feelsKnockback(tapper);
    // A pillar of its own beside the way down, where the victim passes half a second in.
    await fill(server, at.x + 6, 124, at.z + 2, at.x + 6, 124, at.z + 2, 'minecraft:stone');
    await standAt(server, tapper, at.x + 6, 125, at.z + 2);
    await settled(tapper);
    await give(server, sender, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(sender, victim);
    await wait(430);
    await strikeFacing(tapper, victim);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    // The tap on the way down landed, and is in the case as the tapper's own.
    expect(hits.filter(hit => hit.damageType === 'WEAPON' && hit.answering === idOf(tapper)).length).toBe(1);
    const falls = hits.filter(hit => hit.damageType === 'HAZARD');
    expect(falls.map(fall => [fall.damager, fall.answering, fall.wasLethal])).toEqual([['FALL', idOf(sender), true]]);
    expect(await filed(player, tapper.username)).toEqual([]);
    expect(await casesInFile(player, sender.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at, 7);
  }
});

// ---------------------------------------------------------------- lava, fire, cactus, berries

test('knocked into lava, the lava and the burn it leaves are the hitter\'s, and a death in the burn names them', async ({ player, server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const at = await onFloor(server, hitter, victim);
  try {
    // A row of lava sunk into the floor, with a half step out of it on the south side.
    for (let x = at.x + 1; x <= at.x + 3; x++) {
      await lavaPit(server, x, at.z);
      await server.execute(`setblock ${x} 99 ${at.z + 1} minecraft:stone_slab[type=bottom]`);
    }
    await rested();
    const dead = deathOf(victim, 25000);
    await strikeFacing(hitter, victim);
    await wait(400);
    // Out of the lava and burning, away from it to the south.
    await walkToward(victim, victim.bot.entity.position.x, at.z + 5, 1800);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hazards = hazardHitsOf(victim.username);
    expect(hazards.length).toBeGreaterThan(2);
    expect(hazards.every(hit => hit.answering === idOf(hitter) && hit.lawful === false)).toBe(true);
    expect(hazards.some(hit => hit.damager === 'LAVA')).toBe(true);
    const lethal = attacksOf(victim.username).filter(hit => hit.wasLethal);
    expect(lethal.map(hit => [hit.damageType, hit.damager, hit.answering])).toEqual([['HAZARD', 'FIRE', idOf(hitter)]]);
    expect(await filed(player, hitter.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

/**
 * The victim holds most of any knockback, so a punch moves them a quarter of a block, and they
 * step where they like at once: the lava is reached well inside hazard-kill-start-seconds either
 * way. The hitter stands to their north-west, so the punch pushes them south-east.
 */
async function intoLava(server: Console, hitter: Bot, victim: Bot, lavaX: number, lavaZ: number, at: Spot): Promise<void> {
  await server.execute(`attribute ${victim.username} minecraft:knockback_resistance base set 0.7`);
  await standAt(server, hitter, at.x - 1, 100, at.z - 1);
  await settled(hitter);
  await lavaPit(server, lavaX, lavaZ);
  await rested();
  const dead = deathOf(victim);
  await strikeFacing(hitter, victim);
  await walkToward(victim, lavaX + 0.5, lavaZ + 0.5, 700);
  await dead;
}

test('hit beside lava and stepping on into it, the way the hit sent them, is the hitter\'s', async ({ player, server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const at = await onFloor(server, hitter, victim);
  try {
    // East of them: along the push.
    await intoLava(server, hitter, victim, at.x + 1, at.z, at);
    await casesAboutUntil(victim.username, 1);
    expect(hazardHitsOf(victim.username).some(hit => hit.damager === 'LAVA' && hit.answering === idOf(hitter))).toBe(true);
    expect(await filed(player, hitter.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('hit beside lava and walking back into it, against the push, is nobody\'s', async ({ server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const at = await onFloor(server, hitter, victim);
  try {
    // North of them: back past where they stood, against the push.
    await intoLava(server, hitter, victim, at.x, at.z - 1, at);
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

/** Punches a victim with a few points of health into whatever stands to their east. */
async function punchedInto(server: Console, hitter: Bot, victim: Bot, health: number, place: (at: Spot) => Promise<void>): Promise<Spot> {
  const at = await onFloor(server, hitter, victim);
  await maxHealth(server, victim, health);
  await place(at);
  await rested();
  const dead = deathOf(victim);
  await strikeFacing(hitter, victim);
  await dead;
  return at;
}

for (const [hazard, health, place] of [
  ['CACTUS', 4, async (server: Console, at: Spot) => {
    // Sand falls, and there is nothing under the floor.
    await server.execute(`setblock ${at.x + 1} 98 ${at.z} minecraft:stone`);
    await server.execute(`setblock ${at.x + 1} 99 ${at.z} minecraft:sand`);
    await server.execute(`setblock ${at.x + 1} 100 ${at.z} minecraft:cactus`);
  }],
  ['BERRY_BUSH', 2, async (server: Console, at: Spot) => {
    await server.execute(`setblock ${at.x + 1} 99 ${at.z} minecraft:grass_block`);
    await server.execute(`setblock ${at.x + 1} 100 ${at.z} minecraft:sweet_berry_bush[age=3]`);
  }],
  ['FIRE', 3, async (server: Console, at: Spot) => {
    await server.execute(`setblock ${at.x + 1} 100 ${at.z} minecraft:fire`);
    // A punch would carry them through a fire before it burned them: a wall stops them in it.
    await fill(server, at.x + 2, 100, at.z - 1, at.x + 2, 101, at.z + 1, 'minecraft:stone');
  }],
] as [string, number, (server: Console, at: Spot) => Promise<void>][]) {
  test(`punched into ${hazard.toLowerCase().replace('_', ' ')}, what it deals is the puncher's`, async ({ player, server, createPlayer }) => {
    const hitter = await createPlayer();
    const victim = await createPlayer();
    let at: Spot | undefined;
    try {
      at = await punchedInto(server, hitter, victim, health, spot => place(server, spot));
      await casesAboutUntil(victim.username, 1);
      const hazards = hazardHitsOf(victim.username);
      expect(hazards.length).toBeGreaterThan(0);
      expect(hazards.every(hit => hit.answering === idOf(hitter))).toBe(true);
      expect(hazards[0].damager).toBe(hazard);
      expect(attacksOf(victim.username).filter(hit => hit.wasLethal).map(hit => hit.damageType)).toEqual(['HAZARD']);
      expect(await filed(player, hitter.username)).toEqual([`${victim.username} Murder | Suspect`]);
    } finally {
      if (at) await clear(server, at);
    }
  });
}

// ---------------------------------------------------------------- what wipes the slate

test('a teleport by command in the middle of the fall makes the landing nobody\'s', async ({ server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const { at } = await onLedge(server, hitter, victim);
  try {
    await give(server, hitter, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(hitter, victim);
    await wait(250);
    await server.execute(`tp ${victim.username} ${at.x + 9.5} 128 ${at.z + 0.5}`);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at, 10);
  }
});

test('a creature\'s hit in the middle of the fall, here a husk\'s dealt by /damage, makes the landing nobody\'s', async ({ server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const { at, y } = await onLedge(server, hitter, victim);
  try {
    await server.execute(`summon minecraft:husk ${at.x - 0.5} ${y} ${at.z + 0.5} {NoAI:1b,Tags:["hazardhusk"]}`);
    await give(server, hitter, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(hitter, victim);
    // Past the half second the stick leaves them unhurtable, so the husk's hit lands.
    await wait(520);
    await server.execute(`damage ${victim.username} 1 minecraft:mob_attack by @e[type=minecraft:husk,tag=hazardhusk,limit=1]`);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await server.execute('kill @e[type=minecraft:husk]');
    await clear(server, at, 10);
  }
});

test('their own wind charge just after a tap makes the fall it launches them on nobody\'s', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  const { at, y } = await onWideLedge(server, tapper, victim);
  try {
    await give(server, victim, 'minecraft:wind_charge', 'weapon.mainhand', 4);
    await rested();
    const dead = deathOf(victim);
    await strikeFacing(tapper, victim);
    // At the ledge just behind their feet: the blast throws them east, off it.
    const { x, z } = victim.bot.entity.position;
    await lookAt(victim, x - 0.8, y, z);
    await use(victim);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

test('an ender pearl of their own in the middle of the fall makes the lava they land in nobody\'s', async ({ server, createPlayer }) => {
  const hitter = await createPlayer();
  const victim = await createPlayer();
  const { at } = await onLedge(server, hitter, victim);
  try {
    // Lava under the whole way down, sunk into the floor.
    await fill(server, at.x + 2, 98, at.z - 7, at.x + 12, 98, at.z + 8, 'minecraft:stone');
    await fill(server, at.x + 2, 99, at.z - 7, at.x + 12, 99, at.z + 8, 'minecraft:lava');
    await give(server, victim, 'minecraft:ender_pearl', 'weapon.mainhand', 4);
    await give(server, hitter, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(victim, 20000);
    await strikeFacing(hitter, victim);
    await wait(250);
    const { x, z } = victim.bot.entity.position;
    await lookAt(victim, x + 0.5, 90, z);
    await use(victim);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at, 12);
  }
});

// ---------------------------------------------------------------- what moves without hurting

test('a wind charge that blasts somebody off a ledge is written as a miss, and the fall is the thrower\'s', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  feelsKnockback(thrower, victim);
  const at = ledgePoint();
  try {
    await fill(server, at.x - 3, 124, at.z, at.x + 1, 124, at.z, 'minecraft:stone');
    await standAt(server, thrower, at.x - 3, 125, at.z);
    await standAt(server, victim, at.x + 1, 125, at.z);
    await settled(thrower);
    await settled(victim);
    await give(server, thrower, 'minecraft:wind_charge', 'weapon.mainhand', 4);
    const dead = deathOf(victim);
    // At the ledge just in front of the victim, so the charge bursts there and not on them.
    await lookAt(thrower, at.x + 0.6, 125, at.z + 0.5);
    await use(thrower);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    expect(hits.map(hit => [hit.damageType, hit.wasHit, hit.damage, hit.answering])).toEqual([
      ['PROJECTILE', false, 0, idOf(thrower)],
      ['HAZARD', true, hits[1]?.damage, idOf(thrower)],
    ]);
    expect(hits[0].hasProjectile).toBe(true);
    expect(hits[1].damager).toBe('FALL');
    expect(hits[1].wasLethal).toBe(true);
    expect(await filed(player, thrower.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('somebody blasted by a wind charge who kills the thrower acted in self-defence, since the blast is on record first', async ({ server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const at = await onFloor(server, thrower, victim);
  try {
    // Far enough apart that the blast does not throw the thrower as well.
    await standAt(server, thrower, at.x - 2, 100, at.z);
    await standAt(server, victim, at.x + 2, 100, at.z);
    await settled(thrower);
    await settled(victim);
    await give(server, thrower, 'minecraft:wind_charge', 'weapon.mainhand', 4);
    // At the floor just short of the victim, so it bursts there and deals nothing.
    await lookAt(thrower, at.x + 1.4, 100, at.z + 0.5);
    await use(thrower);
    await wait(1500);
    await standAt(server, victim, at.x - 1, 100, at.z);
    await settled(victim);
    await give(server, victim, 'minecraft:iron_sword');
    // So the sword does not knock the thrower out of reach, or off the floor.
    await server.execute(`attribute ${thrower.username} minecraft:knockback_resistance base set 1`);
    let died = false;
    const dead = deathOf(thrower).then(() => { died = true; });
    for (let blow = 0; blow < 5 && !died; blow++) {
      await rested();
      await strikeFacing(victim, thrower);
    }
    await dead;
    await casesAboutUntil(thrower.username, 1);

    const hits = attacksOf(thrower.username);
    expect(hits[0]).toMatchObject({ damageType: 'PROJECTILE', wasHit: false, answering: idOf(thrower) });
    const flag = await dbUntil('the self-defence flag',
      `SELECT m.isSelfDefence FROM MurderInvestigation m JOIN Investigation i ON i.investigationUniqueIdentifier = m.investigationUniqueIdentifier WHERE i.titlePlainText LIKE '${thrower.username} %'`,
      rows => rows.length === 1);
    expect(flag[0][0]).toBe('1');
  } finally {
    await clear(server, at);
  }
});

test('a fishing rod reeled in on somebody is written as a miss, and a fall straight after is the fisher\'s', async ({ player, server, createPlayer }) => {
  const fisher = await createPlayer();
  const victim = await createPlayer();
  feelsKnockback(fisher, victim);
  const at = ledgePoint();
  try {
    await fill(server, at.x - 4, 124, at.z, at.x - 4, 124, at.z, 'minecraft:stone');
    await fill(server, at.x + 1, 124, at.z, at.x + 1, 124, at.z, 'minecraft:stone');
    await standAt(server, fisher, at.x - 4, 125, at.z);
    await standAt(server, victim, at.x + 1, 125, at.z);
    await settled(fisher);
    await settled(victim);
    await give(server, fisher, 'minecraft:fishing_rod');
    await lookAt(fisher, at.x + 1.5, 126.6, at.z + 0.5);
    fisher.bot.activateItem();
    // The bobber says which entity it has hooked, as that entity's id plus one.
    await until('the bobber on the victim', () => Object.values(fisher.bot.entities).some(entity =>
      entity.name === 'fishing_bobber' && Object.values<unknown>(entity.metadata ?? {}).includes(victim.bot.entity.id + 1)));
    const dead = deathOf(victim);
    fisher.bot.activateItem();
    // The pull moves no player on this server (see the report), so they step off toward the fisher.
    await walkToward(victim, at.x - 4, at.z + 0.5, 500);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    expect(hits.map(hit => [hit.damageType, hit.wasHit, hit.answering])).toEqual([
      ['PROJECTILE', false, idOf(fisher)],
      ['HAZARD', true, idOf(fisher)],
    ]);
    // The rod is kept as what it was done with.
    expect(hits[0].hasWeapon).toBe(true);
    expect(hits[1].damager).toBe('FALL');
    expect(await filed(player, fisher.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at, 5);
  }
});

// ---------------------------------------------------------------- explosions

/** Somebody standing beside a block of TNT, on obsidian so the floor survives the blast. */
async function besideTnt(server: Console, victim: Bot, others: Bot[]): Promise<Spot> {
  const at = roomyPoint();
  await fill(server, at.x - 4, 99, at.z - 4, at.x + 4, 99, at.z + 4, 'minecraft:obsidian');
  await standAt(server, victim, at.x + 1, 100, at.z);
  for (const other of others) {
    await standAt(server, other, at.x - 2, 100, at.z);
    await unhurt(server, other);
  }
  await server.execute(`setblock ${at.x} 100 ${at.z} minecraft:tnt`);
  await settled(victim);
  for (const other of others) await settled(other);
  return at;
}

test('TNT lit with flint and steel beside somebody is the lighter\'s killing, with blast fragments as evidence', async ({ player, server, createPlayer }) => {
  const lighter = await createPlayer();
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, [lighter]);
  try {
    await give(server, lighter, 'minecraft:flint_and_steel');
    const dead = deathOf(victim);
    await lighter.bot.activateBlock(blockAt(lighter, at.x, 100, at.z));
    await dead;
    await casesAboutUntil(victim.username, 1);

    expect(attacksOf(victim.username).map(hit => [hit.damageType, hit.damager, hit.attacker, hit.answering, hit.wasLethal]))
      .toEqual([['ENTITY', 'TNT', null, idOf(lighter), true]]);
    expect(evidenceOf(victim.username).map(clue => [clue.name, clue.owner])).toEqual([['Scorched fragments', idOf(lighter)]]);
    await until('the kill counted for the lighter', () => killsCounted(lighter, victim) === 1);
    expect(await filed(player, lighter.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('their own TNT killing them opens no case', async ({ server, createPlayer }) => {
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, []);
  try {
    await give(server, victim, 'minecraft:flint_and_steel');
    const dead = deathOf(victim);
    await victim.bot.activateBlock(blockAt(victim, at.x, 100, at.z));
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

test('TNT set off by a redstone block, with somebody standing by, is nobody\'s', async ({ server, createPlayer }) => {
  const bystander = await createPlayer();
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, [bystander]);
  try {
    const dead = deathOf(victim);
    await server.execute(`setblock ${at.x} 100 ${at.z - 1} minecraft:redstone_block`);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

test('TNT set off by a flaming arrow is the archer\'s killing', async ({ player, server, createPlayer }) => {
  const archer = await createPlayer();
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, []);
  try {
    await standAt(server, archer, at.x - 6, 100, at.z);
    await unhurt(server, archer);
    await settled(archer);
    await give(server, archer, 'minecraft:bow[minecraft:enchantments={"minecraft:flame":1}]');
    await server.execute(`item replace entity ${archer.username} hotbar.8 with minecraft:arrow 8`);
    const dead = deathOf(victim);
    await lookAt(archer, at.x + 0.5, 100.6, at.z + 0.5);
    archer.bot.activateItem();
    await wait(1100);
    archer.bot.deactivateItem();
    await dead;
    await casesAboutUntil(victim.username, 1);

    const lethal = attacksOf(victim.username).filter(hit => hit.wasLethal);
    expect(lethal.map(hit => [hit.damager, hit.answering])).toEqual([['TNT', idOf(archer)]]);
    expect(await filed(player, archer.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at, 7);
  }
});

test('an end crystal punched beside somebody is the puncher\'s killing', async ({ player, server, createPlayer }) => {
  const puncher = await createPlayer();
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, [puncher]);
  try {
    await server.execute(`setblock ${at.x} 100 ${at.z} minecraft:air`);
    await server.execute(`summon minecraft:end_crystal ${at.x + 0.5} 100 ${at.z + 0.5} {ShowBottom:0b}`);
    const crystal = await entityNamed(puncher.bot, 'end_crystal');
    await puncher.bot.lookAt(crystal.position.offset(0, 1, 0), true);
    const dead = deathOf(victim);
    puncher.bot.attack(crystal);
    await dead;
    await casesAboutUntil(victim.username, 1);

    expect(attacksOf(victim.username).map(hit => [hit.damageType, hit.damager, hit.answering, hit.wasLethal]))
      .toEqual([['ENTITY', 'END_CRYSTAL', idOf(puncher), true]]);
    expect(evidenceOf(victim.username).map(clue => [clue.name, clue.owner])).toEqual([['Scorched fragments', idOf(puncher)]]);
    expect(await filed(player, puncher.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

test('a respawn anchor set off beside somebody in the overworld is the killing of whoever set it off', async ({ player, server, createPlayer }) => {
  const user = await createPlayer();
  const victim = await createPlayer();
  const at = await besideTnt(server, victim, [user]);
  try {
    await server.execute(`setblock ${at.x} 100 ${at.z} minecraft:respawn_anchor[charges=1]`);
    const dead = deathOf(victim);
    await user.bot.activateBlock(blockAt(user, at.x, 100, at.z));
    await dead;
    // The server names nobody for this blast. It was a way to kill with no case and no kill counted.
    await casesAboutUntil(victim.username, 1);
    const blast = attacksOf(victim.username).find(h => h.wasLethal)!;
    expect(blast.answering).toBe(idOf(user));
    await player.makeOp();
    await wait(400);
    expect(await casesInFile(player, user.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await clear(server, at);
  }
});

for (const [what, place] of [
  ['an anvil', async (server: Console, at: Spot) => server.execute(`setblock ${at.x} 125 ${at.z} minecraft:anvil`)],
  ['pointed dripstone', async (server: Console, at: Spot) => {
    await server.execute(`setblock ${at.x} 126 ${at.z} minecraft:stone`);
    await server.execute(`setblock ${at.x} 125 ${at.z} minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]`);
    await server.execute(`setblock ${at.x} 126 ${at.z} minecraft:air`);
  }],
] as [string, (server: Console, at: Spot) => Promise<unknown>][]) {
  test(`${what} dropped on somebody is nobody's, whoever is nearby`, async ({ server, createPlayer }) => {
    const nearby = await createPlayer();
    const victim = await createPlayer();
    const at = roomyPoint();
    try {
      await standAt(server, victim, at.x, 100, at.z);
      await standAt(server, nearby, at.x - 2, 100, at.z);
      await settled(victim);
      const dead = deathOf(victim);
      await place(server, at);
      await dead;
      await settle();
      expect(casesAbout(victim.username)).toBe(0);
    } finally {
      await clear(server, at);
    }
  });
}

test('an anvil a player drops on somebody, by breaking what held it up, is that player\'s killing', async ({ player, server, createPlayer }) => {
  const dropper = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    await standAt(server, victim, at.x, 100, at.z);
    await settled(victim);
    // A ledge for the dropper beside a slime block, which breaks at a touch, with the anvil on it.
    await server.execute(`setblock ${at.x - 1} 121 ${at.z} minecraft:stone`);
    await server.execute(`setblock ${at.x} 124 ${at.z} minecraft:slime_block`);
    await server.execute(`setblock ${at.x} 125 ${at.z} minecraft:anvil`);
    await standAt(server, dropper, at.x - 1, 122, at.z);
    await settled(dropper);
    const dead = deathOf(victim);
    await dropper.bot.dig(blockAt(dropper, at.x, 124, at.z));
    await dead;
    await casesAboutUntil(victim.username, 1);
    const blow = attacksOf(victim.username).find(h => h.wasLethal)!;
    expect(blow.answering).toBe(idOf(dropper));
    await player.makeOp();
    await wait(400);
    expect(await casesInFile(player, dropper.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await server.execute(`setblock ${at.x - 1} 121 ${at.z} minecraft:air`);
    await server.execute(`fill ${at.x} 100 ${at.z} ${at.x} 126 ${at.z} minecraft:air`);
    await clear(server, at);
  }
});

test('lightning called down with a Channeling trident, and the fire it lights, are the thrower\'s', async ({ player, server, createPlayer }) => {
  const thrower = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    // No rain in a desert, so the burn the bolt lights is not put out.
    await server.execute(`fillbiome ${at.x - 6} 95 ${at.z - 6} ${at.x + 6} 130 ${at.z + 6} minecraft:desert`);
    await server.execute('weather thunder');
    // Both on the floor whichever spot this is: it ends two blocks west of the first.
    await standAt(server, thrower, at.x - 2, 100, at.z);
    await standAt(server, victim, at.x + 1, 100, at.z);
    // The bolt strikes a moment after the trident, while the trident's hit still leaves them
    // unhurtable, and only what it deals beyond the trident's gets through. So their armour takes
    // most of a projectile and little else, and three points are left for the bolt to take.
    for (const slot of ['head', 'chest', 'legs', 'feet']) {
      const piece = { head: 'leather_helmet', chest: 'leather_chestplate', legs: 'leather_leggings', feet: 'leather_boots' }[slot];
      await server.execute(`item replace entity ${victim.username} armor.${slot} with minecraft:${piece}[minecraft:enchantments={"minecraft:projectile_protection":4}]`);
    }
    await maxHealth(server, victim, 3);
    await settled(thrower);
    await settled(victim);
    await give(server, thrower, 'minecraft:trident[minecraft:enchantments={"minecraft:channeling":1}]');
    // A storm takes a few seconds to build before the server counts it as thundering.
    await wait(5500);
    const dead = deathOf(victim);
    await shoot(thrower, victim, 1100);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    // The bolt deals only what it has over the trident's hit a moment before, and some runs that
    // is nothing; the fire it lights under them then kills. Either way it is the thrower's.
    const struck = hits.filter(hit => hit.damager === 'LIGHTNING_BOLT' || hit.damager === 'FIRE');
    expect(struck.length).toBeGreaterThan(0);
    expect(struck.every(hit => hit.answering === idOf(thrower))).toBe(true);
    expect(hits.filter(hit => hit.wasLethal).map(hit => hit.answering)).toEqual([idOf(thrower)]);
    expect(await filed(player, thrower.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await server.execute('weather clear');
    await clear(server, at, 6);
  }
});

// ---------------------------------------------------------------- pets

test('a wolf that finishes off its owner\'s victim makes it the owner\'s killing, with a tuft of fur as evidence', async ({ player, server, createPlayer }) => {
  const owner = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    await standAt(server, owner, at.x - 1, 100, at.z);
    await standAt(server, victim, at.x + 1, 100, at.z);
    await tamedWolf(server, owner, at.x - 2, 100, at.z, 'hazardwolf1');
    await settled(owner);
    await settled(victim);
    const dead = deathOf(victim, 20000);
    // A punch from the owner sets the wolf on them.
    await strikeFacing(owner, victim);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const hits = attacksOf(victim.username);
    const bites = hits.filter(hit => hit.attacker !== idOf(owner));
    expect(bites.length).toBeGreaterThan(3);
    expect(bites.every(hit => hit.damageType === 'WEAPON' && hit.answering === idOf(owner))).toBe(true);
    expect(hits[hits.length - 1].wasLethal).toBe(true);
    expect(evidenceOf(victim.username).filter(clue => clue.name === 'Tuft of fur').map(clue => clue.owner)).toEqual([idOf(owner)]);
    expect(await filed(player, owner.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await server.execute('kill @e[type=minecraft:wolf,tag=hazardwolf1]');
  }
});

test('putting down your own wolf opens no case', async ({ server, createPlayer }) => {
  const owner = await createPlayer();
  const at = roomyPoint();
  const since = Date.now();
  await standAt(server, owner, at.x - 1, 100, at.z);
  await tamedWolf(server, owner, at.x + 1, 100, at.z, 'hazardwolf2', ',Health:4f,NoAI:1b');
  await settled(owner);
  await give(server, owner, 'minecraft:iron_sword');
  const wolf = await wolfAt(owner, at.x + 1, at.z);
  await owner.bot.lookAt(wolf.position.offset(0, 0.5, 0), true);
  await rested();
  owner.bot.attack(wolf);
  await until('the wolf dead', () => !owner.bot.entities[wolf.id]);
  await settle();
  expect(petCaseAttacks(owner, since)).toEqual([]);
  await server.execute('kill @e[type=minecraft:wolf,tag=hazardwolf2]');
});

test('killing somebody\'s wolf is a case about the wolf, struck on its owner\'s side', async ({ server, createPlayer }) => {
  const owner = await createPlayer();
  const killer = await createPlayer();
  const o = watch(owner.bot);
  const at = roomyPoint();
  const since = Date.now();
  await standAt(server, owner, at.x - 3, 100, at.z);
  await standAt(server, killer, at.x - 1, 100, at.z);
  await tamedWolf(server, owner, at.x + 1, 100, at.z, 'hazardwolf3', ',Health:4f,NoAI:1b');
  await settled(killer);
  await give(server, killer, 'minecraft:iron_sword');
  const wolf = await wolfAt(killer, at.x + 1, at.z);
  await killer.bot.lookAt(wolf.position.offset(0, 0.5, 0), true);
  await rested();
  killer.bot.attack(wolf);
  await chatLine(o, /Your pet .* was killed at/);

  const hits = await until('the case about the wolf', () => { const rows = petCaseAttacks(owner, since); return rows.length > 0 ? rows : undefined; });
  expect(hits.map(hit => [hit.damageType, hit.answering, hit.answeringVictim, hit.wasLethal])).toEqual([['WEAPON', idOf(killer), idOf(owner), true]]);
});

test('a wolf that kills another player\'s wolf makes it its owner\'s killing', async ({ server, createPlayer }) => {
  const owner = await createPlayer();
  const other = await createPlayer();
  const at = roomyPoint();
  const since = Date.now();
  try {
    await standAt(server, owner, at.x - 1, 100, at.z);
    await standAt(server, other, at.x + 4, 100, at.z + 3);
    await tamedWolf(server, owner, at.x - 2, 100, at.z, 'hazardwolf4');
    await tamedWolf(server, other, at.x + 1, 100, at.z, 'hazardwolf5', ',Health:4f,NoAI:1b');
    await settled(owner);
    const prey = await wolfAt(owner, at.x + 1, at.z);
    await owner.bot.lookAt(prey.position.offset(0, 0.5, 0), true);
    // A punch sets the owner's wolf on it; the punch leaves it three points, and one bite kills.
    owner.bot.attack(prey);
    const hits = await until('the case about the other wolf', () => {
      const rows = petCaseAttacks(other, since);
      return rows.some(row => row.wasLethal) ? rows : undefined;
    }, undefined, 10000);
    const lethal = hits.filter(hit => hit.wasLethal);
    expect(lethal.map(hit => [hit.damageType, hit.answering, hit.answeringVictim])).toEqual([['WEAPON', idOf(owner), idOf(other)]]);
  } finally {
    await server.execute('kill @e[type=minecraft:wolf,tag=hazardwolf4]');
    await server.execute('kill @e[type=minecraft:wolf,tag=hazardwolf5]');
  }
});

// ---------------------------------------------------------------- creatures

test('somebody beaten to their last heart and finished by a husk is the beater\'s killing', async ({ player, server, createPlayer }) => {
  const beater = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    await standAt(server, beater, at.x - 1, 100, at.z);
    await standAt(server, victim, at.x + 1, 100, at.z);
    await settled(victim);
    await give(server, beater, 'minecraft:iron_sword');
    for (let blow = 0; blow < 3; blow++) {
      await rested();
      await strikeFacing(beater, victim);
    }
    expect(victim.bot.health).toBe(2);
    // Out of the husk's way, and on the floor: a death of theirs would close the fight (see the findings).
    await server.execute(`tp ${beater.username} 12 100 12`);
    const dead = deathOf(victim);
    await server.execute(`summon minecraft:husk ${at.x + 2.5} 100 ${at.z + 0.5} {Tags:["hazardhusk2"]}`);
    await dead;
    await casesAboutUntil(victim.username, 1);

    const lethal = attacksOf(victim.username).filter(hit => hit.wasLethal);
    expect(lethal.map(hit => [hit.damageType, hit.damager, hit.answering])).toEqual([['ENTITY', 'HUSK', null]]);
    expect(await filed(player, beater.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await server.execute('kill @e[type=minecraft:husk,tag=hazardhusk2]');
  }
});

test('a tap and then a husk doing all the rest is nobody\'s murder', async ({ server, createPlayer }) => {
  const tapper = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    await standAt(server, tapper, at.x - 1, 100, at.z);
    await standAt(server, victim, at.x + 1, 100, at.z);
    await settled(victim);
    await rested();
    await strikeFacing(tapper, victim);
    await server.execute(`tp ${tapper.username} 12 100 9`);
    const dead = deathOf(victim, 25000);
    await server.execute(`summon minecraft:husk ${at.x + 2.5} 100 ${at.z + 0.5} {Tags:["hazardhusk3"]}`);
    await dead;
    await settle();
    expect(casesAbout(victim.username)).toBe(0);
  } finally {
    await server.execute('kill @e[type=minecraft:husk,tag=hazardhusk3]');
  }
});

// ---------------------------------------------------------------- duels

test('knocked off a ledge to their death by the other duellist opens no case', async ({ server, createPlayer }) => {
  const one = await createPlayer();
  const two = await createPlayer();
  const { at } = await onLedge(server, one, two);
  try {
    const a = watch(one.bot);
    await duel(one, two);
    await give(server, one, KNOCKBACK_STICK);
    await rested();
    const dead = deathOf(two);
    await strikeFacing(one, two);
    await dead;
    expect(await chatLine(a, /ended with a death, and no case was opened/)).toContain(two.username);
    await settle();
    expect(casesAbout(two.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});

test('a landing after the duel was interrupted in the middle of the fall is as lawful as the knock', async ({ server, createPlayer }) => {
  const one = await createPlayer();
  const two = await createPlayer();
  const outsider = await createPlayer();
  const { at, y } = await onLedge(server, one, two);
  try {
    feelsKnockback(outsider);
    // So the outsider's punch leaves the duellist where they stand.
    await server.execute(`attribute ${one.username} minecraft:knockback_resistance base set 1`);
    await fill(server, at.x - 1, y - 1, at.z + 1, at.x - 1, y - 1, at.z + 1, 'minecraft:stone');
    await standAt(server, outsider, at.x - 1, y, at.z + 1);
    await settled(outsider);
    const a = watch(one.bot);
    await duel(one, two);
    await give(server, one, KNOCKBACK_STICK);
    await rested();
    let diedAt = 0;
    const dead = deathOf(two).then(() => { diedAt = Date.now(); });
    await strikeFacing(one, two);
    await wait(300);
    await strikeFacing(outsider, one);
    await chatLine(a, /is over, because .* got involved/);
    const overAt = Date.now();
    await dead;
    // The duel was over before they landed.
    expect(diedAt).toBeGreaterThan(overAt);
    await settle();
    expect(casesAbout(two.username)).toBe(0);
  } finally {
    await clear(server, at);
  }
});
