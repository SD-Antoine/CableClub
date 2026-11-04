// What the interface knows of a partie à titres: node tests/titles.test.mjs
// Checks: the list of official copies has the right form (games of the interface, CRC32 only, nothing else) and the
// interface reads it as the server does.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

// the interface fetches the file next to known-roms.js: read it from the disk here
globalThis.fetch = async (url) => ({ ok: true, json: async () => JSON.parse(readFileSync(fileURLToPath(url), 'utf8')) });

const { loadKnownRoms, isKnownRom } = await import('../web/js/data/known-roms.js');
await loadKnownRoms();
const { GAMES, LANG } = await import('../web/js/data/games.js');

let failed = 0;
const check = (ok, what) => { if (!ok) { failed++; console.log(`  ${what}`); } };

const file = JSON.parse(readFileSync(new URL('../web/js/data/known-roms.json', import.meta.url), 'utf8'));
for (const [gameId, langs] of Object.entries(file.games)) {
  check(!!GAMES[gameId], `${gameId} : jeu inconnu de l'interface`);
  for (const [lang, crcs] of Object.entries(langs)) {
    check(!!LANG[lang], `${gameId} : langue ${lang} inconnue`);
    check(Array.isArray(crcs) && crcs.length > 0, `${gameId}/${lang} : liste vide`);
    for (const crc of crcs) check(/^[0-9A-F]{8}$/.test(crc), `${gameId}/${lang} : ${crc} n'est pas un CRC32`);
    check(new Set(crcs).size === crcs.length, `${gameId}/${lang} : doublon`);
  }
}

check(isKnownRom('red', 'fr', '337FCE11') && isKnownRom('red', 'fr', '337fce11'), 'copie reconnue, quelle que soit la casse');
check(!isKnownRom('red', 'en', '337FCE11') && !isKnownRom('blue', 'fr', '337FCE11') && !isKnownRom('red', 'fr', '00000000'), 'autre langue, autre jeu, autre copie');
check(!isKnownRom('red', 'fr', null) && !isKnownRom(undefined, undefined, undefined), 'rien de connu sans empreinte');

console.log(failed ? `ÉCHEC  parties à titres : ${failed} cas` : 'ok     parties à titres');
process.exit(failed ? 1 : 0);
