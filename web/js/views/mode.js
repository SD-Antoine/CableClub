// The tab of a game mode: its rooms, its public rooms and its history. Each main mode of Cable Club has its own tab
// (Vanilla, Soul Link, Nuzlocke, Sololocke, Shinylocke); the other modes (the Nuzlocke Hardcore, the player's own)
// show in the tab of the mode they are closest to (modes.js, familyOf).

import { h, mount, btn, scrollTabs } from '../ui.js';
import { renderHome } from './home.js';
import { renderPublic } from './public.js';
import { renderHistory } from './history.js';
import { renderLeaderboard } from './leaderboard.js';
import { mobile } from '../platform.js';

export const MODES = {
  vanilla: {
    name: 'Vanilla',
    logo: 'img/vanilla.svg',
    hash: '#/vanilla',
    blurb: 'De 1 à 10 joueurs, le jeu sans aucune modification, chacun sa partie : aucune règle, et les grands combats gagnés donnent des titres. Sur une copie reconnue du jeu.',
    // no leaderboard: nothing is won or lost, the titles show on the profiles
    noLeaderboard: true,
  },
  soullink: {
    name: 'Soul Link',
    logo: 'img/soullink.svg',
    hash: '#/soullink',
    blurb: 'De 2 à 5 joueurs, chacun dans sa partie : les Pokémon capturés dans une même zone sont liés, et si l’un meurt, son partenaire aussi.',
  },
  nuzlocke: {
    name: 'Nuzlocke',
    logo: 'img/nuzlocke.svg',
    hash: '#/nuzlocke',
    blurb: 'De 1 à 10 joueurs, chacun son Nuzlocke : un Pokémon K.O. est mort, et seul le premier Pokémon sauvage rencontré dans chaque zone peut être capturé.',
  },
  sololocke: {
    name: 'Sololocke',
    logo: 'img/sololocke.svg',
    hash: '#/sololocke',
    blurb: 'De 1 à 10 joueurs, chacun le sien : un seul Pokémon dans l’équipe, et les règles du Nuzlocke autour de lui.',
  },
  shinylocke: {
    name: 'Shinylocke',
    logo: 'img/shinylocke.svg',
    hash: '#/shinylocke',
    blurb: 'De 1 à 10 joueurs, chacun le sien : seuls les Pokémon chromatiques peuvent être capturés, et un Pokémon K.O. est mort. Jeux de la 2e à la 5e génération.',
  },
};

const TABS = [['salles', 'Mes salles'], ['publiques', 'Salles publiques'], ['historique', 'Historique'], ['classements', 'Classements']];
// the phone has no side rail: the modes are chosen at the top of the page
const PHONE_TABS = [['salles', 'Salles'], ['publiques', 'Publiques'], ['historique', 'Historique'], ['classements', 'Classement']];

export function renderMode(container, mode, tab) {
  const m = MODES[mode]?.soon ? MODES.soullink : MODES[mode] || MODES.soullink;
  const tabs = (mobile ? PHONE_TABS : TABS).filter(([id]) => !(m.noLeaderboard && id === 'classements'));
  const current = tabs.some(([id]) => id === tab) ? tab : 'salles';
  const page = h('div', { class: 'page' });
  const body = h('div');
  mount(page,
    mobile ? h('div', { class: 'mode-switch' }, Object.values(MODES).map((x) => (x.soon
      ? h('span', { class: 'mode-pill soon' }, h('img', { src: x.logo, alt: '' }), x.name)
      : h('a', { class: ['mode-pill', x === m && 'active'], href: x.hash }, h('img', { src: x.logo, alt: '' }), x.name)))) : null,
    mobile ? null : h('div', { class: 'mode-head' }, h('img', { src: m.logo, alt: '' }),
      h('div', { class: 'grow' }, h('h1', null, m.name), h('p', { class: 'muted' }, m.blurb))),
    // the player's own modes: the rooms of a mode close to this one also show here
    mobile ? h('div', { class: 'row mb' }, btn('Mes modes', () => { location.hash = '#/modes'; }, { kind: 'small ghost', iconName: 'edit' })) : null,
    scrollTabs(h('div', { class: 'tabs' }, tabs.map(([id, label]) => h('button', { class: current === id ? 'active' : '',
      onclick: () => { location.hash = id === 'salles' ? m.hash : `${m.hash}/${id}`; } }, label)))),
    body);
  container.appendChild(page);
  const opts = { mode: MODES[mode]?.soon ? 'soullink' : MODES[mode] ? mode : 'soullink' };
  if (current === 'publiques') return renderPublic(body, opts);
  if (current === 'historique') return renderHistory(body, opts);
  if (current === 'classements') return renderLeaderboard(body, opts);
  return renderHome(body, opts);
}
