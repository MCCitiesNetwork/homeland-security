import { definePlugin } from '@plugwright/runner';

/**
 * Gives each bot a name that does not repeat inside a run, and lays out the world the specs play in.
 */
export default definePlugin({
    name: 'test-world',

    async setup({ env, session }) {
        const createBot = session.createBot.bind(session);
        // The runner names a bot pw_ and four random hex digits. A run makes hundreds of bots,
        // so two draw the same name now and then - and a name is a player: the second bot would
        // carry the first one's record, consent and kill count. Each invented name is replaced
        // with one that does not repeat inside a run, by its count. The run's part repeats every
        // 28 minutes or so, which is safe only because each run starts on a fresh database. A name
        // a test asked for is left alone.
        const run = Date.now().toString(36).slice(-4);
        let made = 0;
        const unique = (name: string) => /^pw_[0-9a-f]{4}$/.test(name) ? `pw_${run}_${(made++).toString(36)}` : name;
        session.createBot = options => createBot({ ...options, username: unique(options.username) });

        const serverConsole = env.console();
        if (!serverConsole) {
            throw new Error('test-world: the environment has no server console, so the world cannot be laid out');
        }

        // The world the specs play in: a stone floor to stand on at the spawn, and floors under
        // the jail, the processing room and the arena.
        for (const command of [
            // Nothing may hurt or heal a bot but the test: no creatures, no hunger, no healing by
            // itself. A death is followed by a respawn at once, at the spawn, so no bot lies dead.
            'difficulty easy', 'gamerule spawn_mobs false', 'gamerule natural_health_regeneration false',
            'gamerule immediate_respawn true', 'gamerule respawn_radius 0',
            'gamerule advance_time false', 'time set day', 'gamerule advance_weather false', 'weather clear',
            'forceload add -48 -48 63 63',
            // A wide floor, so every test stands somewhere no test stood before: a crime scene
            // leaves things where a body fell. Whatever an earlier run left there is cleared.
            'fill -32 99 -32 15 99 15 minecraft:stone', 'fill -32 100 -32 15 104 15 minecraft:air',
            // And three more of it to the south: FLOOR in lib/world.ts. A run takes more spots
            // than one of these has, and came round to ground another test had used.
            'forceload add -48 -176 31 -33',
            'fill -32 99 -80 15 99 -33 minecraft:stone', 'fill -32 100 -80 15 104 -33 minecraft:air',
            'fill -32 99 -128 15 99 -81 minecraft:stone', 'fill -32 100 -128 15 104 -81 minecraft:air',
            'fill -32 99 -176 15 99 -129 minecraft:stone', 'fill -32 100 -176 15 104 -129 minecraft:air',
            // The jail and the processing room each stand on a floor wider than themselves, so a
            // bot can walk out of one and still be standing.
            'fill 16 99 16 34 99 34 minecraft:stone', 'fill 16 100 16 34 104 34 minecraft:air',
            'fill 36 99 36 54 99 54 minecraft:stone', 'fill 36 100 36 54 104 54 minecraft:air',
            // The solitary cell a recaptured fugitive is put in.
            'forceload add 64 16 79 47', 'fill 56 99 16 74 99 34 minecraft:stone', 'fill 56 100 16 74 104 34 minecraft:air',
            'setworldspawn 0 100 0',
            // Where killing is no crime. The regions themselves are in WorldGuard's own file,
            // written before the server starts: see the build script.
            'forceload add -64 -64 -49 -49', 'fill -60 99 -60 -50 99 -50 minecraft:stone', 'fill -60 100 -60 -50 104 -50 minecraft:air',
        ]) {
            await serverConsole.execute(command);
        }
        // Nothing above the floors, up to the top of the world, whatever the world grew there. A
        // floor under a mountain was a room five blocks high: the spawn moved to the mountain's top,
        // a bot put six blocks up stood in stone and choked, a block a test set up high stayed in
        // stone and never fell, and a structure a failed test left above the fifth block stood
        // there in the next run. Done after the floors, so the spawn is found on one.
        await serverConsole.execute(`gamerule max_block_modifications ${CLEARING_BLOCKS}`);
        for (const command of AIR_ABOVE.flatMap(clearAbove)) {
            const answer = await serverConsole.execute(command);
            // A fill that is refused says why and changes nothing: too many blocks, or not loaded.
            if (command.startsWith('fill') && !/Successfully filled|No blocks were filled/.test(answer)) {
                throw new Error(`test-world: '${command}' did not clear the air above the floor: ${answer}`);
            }
        }
        await serverConsole.execute(`gamerule max_block_modifications ${DEFAULT_BLOCK_MODIFICATIONS}`);
        // Last, after every fill: the fills knock plants loose, and they land on the floor as items.
        // Killed before the clearing, a hundred or more stayed there, and a killer stood on one picked
        // it up between two blows: the second was then a blow with a flower, and left a clue of its own.
        await serverConsole.execute('kill @e[type=!minecraft:player]');
        await serverConsole.execute('setworldspawn 0 100 0');
        await new Promise(resolve => setTimeout(resolve, 1500));
    },
});

/** A box over the ground, by its corners on the x and z axes. */
interface Area { west: number; north: number; east: number; south: number }

/**
 * Where the tests stand, each with four blocks round it so no wall stands beside a floor: the floor
 * of lib/world.ts, the jail, the processing room and the solitary cell, and the arena.
 */
const AIR_ABOVE: Area[] = [
    { west: -36, north: -180, east: 19, south: 19 },
    { west: 12, north: 12, east: 78, south: 58 },
    { west: -64, north: -64, east: -46, south: -46 },
];

/** The world's top block. */
const TOP = 319;

/** How many blocks one fill may change while the floors are cleared, and the server's own number. */
const CLEARING_BLOCKS = 1_000_000;
const DEFAULT_BLOCK_MODIFICATIONS = 32768;

/** The commands that make an area air from the floor's top up to the world's, in slabs a fill may change. */
function clearAbove(area: Area): string[] {
    const layer = (area.east - area.west + 1) * (area.south - area.north + 1);
    const height = Math.floor(CLEARING_BLOCKS / layer);
    const slabs = Math.ceil((TOP - 100 + 1) / height);
    // The chunks are kept loaded first: a fill that reaches an unloaded chunk does nothing.
    const load = `forceload add ${area.west} ${area.north} ${area.east} ${area.south}`;
    return [load, ...Array.from({ length: slabs }, (_, slab) => {
        const bottom = 100 + slab * height;
        return `fill ${area.west} ${bottom} ${area.north} ${area.east} ${Math.min(TOP, bottom + height - 1)} ${area.south} minecraft:air`;
    })];
}
