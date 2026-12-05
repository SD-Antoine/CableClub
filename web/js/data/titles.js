// How the titles of a player read: the server sends them with their words (titles.json is their catalogue). Only the
// titles earned are ever shown, never the ones missing.

export const TITLE_KINDS = ['gym', 'elite', 'champion', 'boss', 'postgame', 'story', 'region', 'feat', 'count'];

export const titleKindLabel = (kind) => ({
  gym: 'Champion d’arène', elite: 'Conseil 4', champion: 'Maître', boss: 'Boss', postgame: 'Après la Ligue', story: 'Histoire',
  region: 'Région', feat: 'Exploit', count: 'Au fil des parties',
}[kind] || '');

/** A title earned again in a remake: a title of its own, with a mention and its own colour. */
export const isV2 = (title) => title?.variant === 'v2';

/** The generation a title is shown under: those of every game (no generation) after the five regions. */
const genOf = (t) => (t.gen == null ? 99 : t.gen);

/** In the order of the games: by generation, then by kind of fight, then in the order of the catalogue. */
export function sortTitles(titles) {
  const rank = (t) => TITLE_KINDS.indexOf(t.kind);
  return [...titles].sort((a, b) => (genOf(a) - genOf(b)) || (rank(a) - rank(b))
    || String(a.id).localeCompare(String(b.id), undefined, { numeric: true }) || (isV2(a) - isV2(b)));
}

/** The region of each generation, the heading its titles are shown under (99: the titles of every game). */
export const REGIONS = { 1: 'Kanto', 2: 'Johto', 3: 'Hoenn', 4: 'Sinnoh', 5: 'Unys', 99: 'Tous les jeux' };

/**
 * The titles by region, in the order of the games: [{gen, region, items: [{title, v2}]}]. A title and its v2 (the same
 * fight won again in a remake) are one item, {@code v2} being that v2 or null; the League first in its region.
 */
export function titlesByRegion(titles) {
  const groups = new Map();
  for (const t of sortTitles(titles)) {
    const gen = genOf(t);
    if (!groups.has(gen)) groups.set(gen, { gen, region: REGIONS[gen] || `Génération ${gen}`, items: [] });
    const items = groups.get(gen).items;
    const same = isV2(t) ? items.find((i) => i.title.id === t.id) : null;
    if (same) same.v2 = t;
    else items.push({ title: t, v2: isV2(t) ? t : null });
  }
  const league = (i) => (i.title.kind === 'champion' ? 0 : 1);
  return [...groups.values()].map((g) => ({ ...g, items: [...g.items].sort((a, b) => league(a) - league(b)) }));
}

/** The title a player shows, among those they hold (their choice may be gone). */
export const featuredOf = (titles, id) => (id ? titles.find((t) => t.id === id) || null : null);
