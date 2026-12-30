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

// the catalogue and how the titles read
const { TITLE_KINDS, titleKindLabel, sortTitles, isV2, featuredOf } = await import('../web/js/data/titles.js');
const catalogue = JSON.parse(readFileSync(new URL('../web/js/data/titles.json', import.meta.url), 'utf8')).titles;
for (const t of catalogue) {
  check(TITLE_KINDS.includes(t.kind) && !!titleKindLabel(t.kind), `${t.id} : sorte sans libellé`);
  check((t.games || []).every((g) => !!GAMES[g]), `${t.id} : jeu inconnu de l'interface`);
  check(!!t.games === (t.gen != null), `${t.id} : un titre de tous les jeux n'a ni jeux ni génération, les autres ont les deux`);
  check(t.kind !== 'count' || (['talks', 'spent'].includes(t.count) && t.atLeast > 0), `${t.id} : compteur inconnu ou sans seuil`);
}
const list = [
  { id: 'g2.gym1', gen: 2, kind: 'gym' }, { id: 'g1.champion1', gen: 1, kind: 'champion' }, { id: 'g1.gym10', gen: 1, kind: 'gym' },
  { id: 'g1.gym2', gen: 1, kind: 'gym' }, { id: 'g1.gym2', gen: 1, kind: 'gym', variant: 'v2' },
];
const sorted = sortTitles(list);
check(sorted.map((t) => t.id).join() === 'g1.gym2,g1.gym2,g1.gym10,g1.champion1,g2.gym1', 'ordre : génération, sorte, numéro');
check(!isV2(sorted[0]) && isV2(sorted[1]), 'la v2 suit son titre de base');
check(list[0].id === 'g2.gym1', 'la liste reçue ne change pas');
check(featuredOf(list, 'g1.champion1')?.id === 'g1.champion1', 'titre mis en avant');
check(featuredOf(list, 'g9.gym1') === null && featuredOf(list, null) === null, 'titre plus détenu, ou aucun : rien');

// the titles by region: a title and its v2 as one, the League first in its region, only the regions held
const { titlesByRegion, REGIONS } = await import('../web/js/data/titles.js');
const groups = titlesByRegion(list);
check(groups.map((g) => g.region).join() === 'Kanto,Johto', 'les régions dans l\'ordre des jeux, seulement celles qui ont un titre');
check(groups[0].items.map((i) => i.title.id).join() === 'g1.champion1,g1.gym2,g1.gym10', 'la Ligue en tête de sa région, puis l\'ordre des titres');
check(groups[0].items[1].v2?.variant === 'v2' && !isV2(groups[0].items[1].title) && groups[0].items[2].v2 === null, 'un titre et sa v2 : un seul, marqué v2');
check(groups.reduce((n, g) => n + g.items.length, 0) === 4, 'quatre titres affichés pour cinq reçus');
check([1, 2, 3, 4, 5].every((g) => !!REGIONS[g]) && catalogue.every((t) => !!REGIONS[t.gen ?? 99]), 'une région pour chaque génération du catalogue');
const mixed = titlesByRegion([{ id: 'any.talks', kind: 'count' }, { id: 'g4.story1', gen: 4, kind: 'story' }, { id: 'g4.gym1', gen: 4, kind: 'gym' },
  { id: 'any.stock', kind: 'feat' }]);
check(mixed.map((g) => g.region).join() === 'Sinnoh,Tous les jeux', 'les titres de tous les jeux après les régions');
check(mixed[0].items.map((i) => i.title.id).join() === 'g4.gym1,g4.story1' && mixed[1].items.map((i) => i.title.id).join() === 'any.stock,any.talks',
  'dans une région : les combats puis l\'histoire ; ensuite les exploits, puis les compteurs');

console.log(failed ? `ÉCHEC  parties à titres : ${failed} cas` : 'ok     parties à titres');
process.exit(failed ? 1 : 0);
