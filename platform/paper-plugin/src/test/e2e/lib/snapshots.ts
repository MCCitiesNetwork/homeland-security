import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

// Compiled specs run from dist/lib; the snapshots are kept beside the sources, two levels up.
const PROJECT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');

/** The command that makes a snapshot, in the words an error should use. */
const UPDATE_COMMAND = 'UPDATE_SNAPSHOTS=1 ./gradlew plugwrightTest';

/** One place where what the plugin does now is not what the snapshot says. */
export interface Difference {
    /** The snapshot key: a command path. */
    key: string;
    /** The difference as a line a person can read. */
    line: string;
}

/** Whether this run is writing snapshots. Never on CI: there nobody reads the diff. */
export function updating(): boolean {
    if (process.env.UPDATE_SNAPSHOTS !== '1') return false;
    if (process.env.CI) {
        throw new Error('UPDATE_SNAPSHOTS=1 is refused when CI is set: a snapshot is written by a person who reads the diff');
    }
    return true;
}

/**
 * The folder the snapshots are kept in. It has to be the one checked in beside the sources; if a
 * change of layout moved it (to dist/, say) every snapshot would look missing, so this stops the
 * run rather than let it go on comparing against nothing.
 */
function snapshotDirectory(): string {
    const directory = resolve(PROJECT, 'snapshots');
    const inSources = existsSync(join(PROJECT, 'package.json')) && existsSync(join(PROJECT, 'tests'));
    if (!inSources || !existsSync(directory) || directory.split(sep).includes('dist')) {
        throw new Error(`the snapshot directory resolved to ${directory}, which is not the snapshots/ folder beside the specs`);
    }
    return directory;
}

function snapshotFile(name: string): string {
    return resolve(snapshotDirectory(), `${name}.json`);
}

function readSnapshot(name: string): Record<string, unknown> {
    const file = snapshotFile(name);
    if (!existsSync(file)) {
        throw new Error(`there is no snapshot at ${file}. To make it, run ${UPDATE_COMMAND} and read the file it writes`);
    }
    return JSON.parse(readFileSync(file, 'utf8')) as Record<string, unknown>;
}

/** How many entries the checked-in snapshot holds, so a guard on the size of a walk follows it. */
export function snapshotKeyCount(name: string): number {
    // A snapshot being made for the first time has no size to follow yet.
    if (updating() && !existsSync(snapshotFile(name))) return 0;
    return Object.keys(readSnapshot(name)).length;
}

/**
 * Compares {@code actual} with the snapshot checked in under {@code name}. An empty list means
 * they match.
 *
 * A snapshot that is not there is a failure. Only UPDATE_SNAPSHOTS=1 in the environment writes
 * one, and then it reports no difference. A snapshot is what the plugin did when somebody last
 * looked and agreed, so update it on purpose and read the diff.
 */
export function differences(name: string, actual: Record<string, unknown>): Difference[] {
    if (updating()) {
        writeFileSync(snapshotFile(name), serialise(actual));
        return [];
    }
    const expected = readSnapshot(name);
    return [...new Set([...Object.keys(expected), ...Object.keys(actual)])].sort()
        .map(key => differenceAt(key, expected[key], actual[key]))
        .filter((found): found is Difference => found !== undefined);
}

function differenceAt(key: string, expected: unknown, actual: unknown): Difference | undefined {
    const was = JSON.stringify(expected);
    const is = JSON.stringify(actual);
    if (was === is) return undefined;
    if (was === undefined) return { key, line: `new:     ${key} -> ${is}` };
    if (is === undefined) return { key, line: `gone:    ${key} (was ${was})` };
    return { key, line: `changed: ${key}\n           was ${was}\n           is  ${is}` };
}

function serialise(value: Record<string, unknown>): string {
    const sorted: Record<string, unknown> = {};
    for (const key of Object.keys(value).sort()) sorted[key] = value[key];
    return JSON.stringify(sorted, null, 2) + '\n';
}
