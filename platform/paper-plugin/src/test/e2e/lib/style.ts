import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * A file of the plugin's in this run's server, as the server reads it, such as {@code config.yml}.
 * Compiled specs run from dist/lib; the server's folder is beside the sources.
 */
export function pluginFile(...path: string[]): string {
    return readFileSync(resolve(dirname(fileURLToPath(import.meta.url)),
        '..', '..', 'generated', 'local', 'run', 'plugins', 'HomelandSecurity', ...path), 'utf8');
}

/**
 * One value of the server's own dialog-style.yml, as the plugin reads it. The colours and labels
 * every screen shares are the style's, so the tests read them from the same file and cannot drift.
 */
export function styleValue(key: string): string {
    const style = pluginFile('game-config', 'menu-config', 'dialog-style.yml');
    const found = new RegExp(`^${key}:\\s*'((?:[^']|'')*)'\\s*$`, 'm').exec(style);
    if (!found) throw new Error(`dialog-style.yml has no quoted ${key}`);
    return found[1].split("''").join("'");
}

/** The title of the screen a screen that has to load shows first. It is not the answer. */
export const LOADING_TITLE = styleValue('loading-title');

/** The label of a list's button to the next page. */
export const NEXT_PAGE = styleValue('next-page-label');

/** The labels of the buttons around a list's rows: the page turns and Apply. */
export const PAGING_LABELS: ReadonlySet<string> = new Set(['previous-page-label', 'next-page-label', 'apply-label'].map(styleValue));
