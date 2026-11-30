// Profiles, in two columns: on the left what a player is (name, picture, title shown, presence, bio, favourite modes
// and versions, favourite Pokémon, time played), editable on the player's own page; on the right their sections
// (history by mode and version, titles, suggestions). The same view, read only, opens on any name or picture.

import { h, mount, btn, avatar, modal, act, toast, errorToast, field, confirmDialog, dateTime, keepScroll, icon, switchEl, seg } from '../ui.js';
import { local, srv, openPage } from '../api.js';
import { store, refreshState, refreshFriends, me } from '../store.js';
import { GAMES, gameName } from '../data/games.js';
import { mobile } from '../platform.js';
import { isV2, sortTitles, featuredOf, titlesByRegion } from '../data/titles.js';
import { MODES } from './mode.js';
import { openReport, openDeleteAccount, adminDeleteAccount, openTitlesModeration, reportsCard, flaggedRunsCard, serverCard, legalLinks } from './moderation.js';

const BIO_MAX = 160;
const FAVOURITES = 3;

/** The titles of a player (none when the server has no titles yet). */
async function titlesOf(path) {
  try { return sortTitles((await srv.get(path)).titles || []); } catch { return []; }
}

/** A player's history by mode and version (empty when the server does not know it yet). */
async function historyOf(userId) {
  try { return (await srv.get(`/users/${encodeURIComponent(userId)}/history`)).modes || {}; } catch { return {}; }
}

const modeLabel = (id) => MODES[id]?.name || id;
const gameLabel = (id) => (GAMES[id] ? gameName(id) : id);
/** A version in the tables: its name without « Pokémon », which every one of them carries. */
const gameShort = (id) => gameLabel(id).replace(/^Pokémon (Version )?/, '');
const day = (at) => (at ? new Date(at).toLocaleDateString('fr-FR') : '');

/** A time played: « 42 h 05 », « 35 min », or a dash while nothing is measured. */
export function playTime(ms) {
  const minutes = Math.round((ms || 0) / 60000);
  if (!minutes) return '—';
  const hours = Math.floor(minutes / 60);
  return hours ? `${hours} h ${String(minutes % 60).padStart(2, '0')}` : `${minutes} min`;
}

/** The modes a player may choose among (the tabs of the modes that exist). */
const modeChoices = () => Object.entries(MODES).filter(([, m]) => !m.soon).map(([id, m]) => [id, m.name]);
const gameChoices = () => Object.keys(GAMES).map((id) => [id, gameName(id)]);

/** Three ranked choices (favourite modes or versions): a select each, a choice taken once. */
function rankedPicker(values, choices) {
  const selects = [];
  for (let i = 0; i < FAVOURITES; i++) {
    selects.push(h('select', { class: 'input', 'aria-label': `Choix ${i + 1}` }, h('option', { value: '' }, '—'),
      choices.map(([id, label]) => h('option', { value: id, selected: values[i] === id }, label))));
  }
  const el = h('div', { class: 'rank-list' }, selects.map((s, i) => h('div', { class: 'rank-row' }, h('span', { class: 'rank-n' }, i + 1), s)));
  // the chosen values, in their order, each once
  el.values = () => selects.map((s) => s.value).filter((v, i, all) => v && all.indexOf(v) === i);
  return el;
}

/** Three ranked favourites, read only. */
function rankedList(values, label) {
  if (!values?.length) return h('span', { class: 'faint small' }, '—');
  return h('ol', { class: 'rank-read' }, values.map((v) => h('li', null, label(v))));
}

/** What a player is: the left column (editable on their own page, then {@code onSave}). */
function infoColumn(p, titles, { editable = false, online = false, onSave = null, actions = null } = {}) {
  const featured = featuredOf(titles, p.featuredTitle);
  const presence = h('div', { class: 'tiny' }, h('span', { class: ['status-dot', online && 'on'] }), ' ', online ? 'En ligne' : 'Hors ligne',
    p.createdAt ? h('span', { class: 'faint' }, ` · membre depuis le ${day(p.createdAt)}`) : null);
  const time = h('div', { class: 'profile-time' }, h('span', { class: 'muted' }, icon('history'), ' Temps de jeu'), h('b', null, playTime(p.playTime)));
  const pic = avatar(p.name, 2, { size: 'xl', id: p.id, pic: p.avatar, opens: false });

  if (!editable) {
    return h('div', { class: 'card profile-info' },
      h('div', { class: 'profile-head' }, pic, h('div', { class: 'grow' }, h('h2', null, p.name), h('div', { class: 'muted small' }, `@${p.username}`))),
      featured ? h('div', null, h('span', { class: ['title-chip', isV2(featured) && 'v2'], title: featured.text }, featured.name)) : null,
      presence,
      p.bio ? h('p', { class: 'profile-bio' }, p.bio) : h('p', { class: 'faint small' }, 'Pas encore de bio.'),
      h('div', { class: 'profile-fav' }, h('small', null, 'Modes préférés'), rankedList(p.favModes, modeLabel)),
      h('div', { class: 'profile-fav' }, h('small', null, 'Versions préférées'), rankedList(p.favGames, gameLabel)),
      h('div', { class: 'profile-fav' }, h('small', null, 'Pokémon préféré'), p.favPokemon ? h('b', null, p.favPokemon) : h('span', { class: 'faint small' }, '—')),
      time,
      actions ? h('div', { class: 'row wrap' }, actions) : null);
  }

  const name = h('input', { class: 'input', value: p.name || '', maxlength: 24, 'aria-label': 'Nom affiché' });
  const counter = h('small', null, `${(p.bio || '').length} / ${BIO_MAX}`);
  const bio = h('textarea', { class: 'input', rows: 3, maxlength: BIO_MAX, placeholder: 'Quelques mots sur vous : vos jeux, vos défis préférés…',
    oninput: (e) => { counter.textContent = `${e.target.value.length} / ${BIO_MAX}`; } });
  bio.value = p.bio || '';
  const shown = h('select', { class: 'input' }, h('option', { value: '' }, titles.length ? 'Aucun' : 'Aucun titre pour l’instant'),
    titles.filter((t) => !isV2(t)).map((t) => h('option', { value: t.id, selected: featured?.id === t.id }, t.name)));
  const modes = rankedPicker(p.favModes || [], modeChoices());
  const games = rankedPicker(p.favGames || [], gameChoices());
  const mon = h('input', { class: 'input', value: p.favPokemon || '', maxlength: 24, placeholder: 'ex. Évoli' });
  const file = h('input', { type: 'file', accept: 'image/*', style: { display: 'none' }, onchange: async (e) => {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    try {
      await local.post('/api/me/avatar', { data: await shrink(f) });
      toast('Photo de profil changée.', 'ok');
      onSave?.();
    } catch (err) { errorToast(err); }
  } });

  return h('div', { class: 'card profile-info' },
    h('div', { class: 'profile-head' }, pic,
      h('div', { class: 'grow stack s' }, name, h('div', { class: 'muted small' }, `@${p.username}`),
        h('div', { class: 'row wrap' }, file,
          btn(p.avatar ? 'Changer la photo' : 'Choisir une photo', () => file.click(), { kind: 'small', iconName: 'image' }),
          p.avatar ? btn('Retirer', (e) => act(e.currentTarget, async () => {
            await local.post('/api/me/avatar/remove', {}); onSave?.();
          }), { kind: 'small ghost danger' }) : null))),
    field('Titre mis en avant', shown),
    presence,
    h('label', { class: 'field' }, h('span', null, 'Bio'), bio, counter),
    field('Modes préférés', modes),
    field('Versions préférées', games),
    field('Pokémon préféré', mon),
    time,
    h('div', { class: 'row' }, h('span', { class: 'grow' }),
      btn('Enregistrer', (e) => act(e.currentTarget, async () => {
        await local.post('/api/me/profile', { name: name.value.trim(), bio: bio.value.trim(), featuredTitle: shown.value,
          favModes: modes.values(), favGames: games.values(), favPokemon: mon.value.trim() });
        toast('Profil enregistré.', 'ok');
        onSave?.();
      }), { kind: 'primary' })));
}

/** The history of one mode: its versions, the rooms played, won, in progress, the time played, and the total. */
function historyTable(games) {
  const rows = Object.entries(games);
  const total = rows.reduce((t, [, g]) => ({ played: t.played + (g.played || 0), won: t.won + (g.won || 0),
    running: t.running + (g.running || 0), time: t.time + (g.time || 0) }), { played: 0, won: 0, running: 0, time: 0 });
  const line = (label, g, cls) => h('tr', { class: cls }, h('td', null, label), h('td', null, g.played || 0), h('td', null, g.won || 0),
    h('td', null, g.running || 0), h('td', null, playTime(g.time)));
  return h('table', { class: 'stat-table' },
    h('thead', null, h('tr', null, ['Version', 'Jouées', 'Réussies', 'En cours', 'Temps'].map((c) => h('th', null, c)))),
    h('tbody', null, rows.map(([id, g]) => line(gameShort(id), g)), rows.length > 1 ? line('Total', total, 'total') : null));
}

/** The titles section: by region, each with its mode, versions, date and the share of the players who hold it. */
function titlesTable(titles, featuredId) {
  const groups = titlesByRegion(titles);
  if (!groups.length) return h('p', { class: 'muted small' }, 'Aucun titre pour l’instant. Ils se gagnent dans le mode Vanilla, en battant les grands combats du jeu.');
  return h('table', { class: 'stat-table titles' },
    h('thead', null, h('tr', null, ['Titre', 'Mode', 'Version', 'Date', 'Joueurs'].map((c) => h('th', null, c)))),
    groups.map((g) => h('tbody', null, h('tr', { class: 'region' }, h('td', { colspan: 5 }, g.region)),
      g.items.map(({ title: t, v2 }) => h('tr', { title: t.text },
        h('td', null, t.id === featuredId ? icon('star') : t.kind === 'champion' ? icon('crown') : null, t.name,
          v2 ? h('span', { class: 'title-mention' }, ' v2') : null),
        h('td', null, modeLabel(t.mode || 'vanilla')),
        h('td', null, [gameShort(t.game), v2 ? `v2 : ${gameShort(v2.game)}` : null].filter(Boolean).join(', ')),
        h('td', null, day(t.at)),
        h('td', null, t.share == null ? '—' : `${t.share} %`))))));
}

/** The right column: the sections of a profile (history, titles, suggestions), the chosen one scrolling on its own. */
function rubricsColumn(p, titles, history, { mine = false, leave = null } = {}) {
  const body = h('div', { class: 'rubric-body' });
  const head = h('div', { class: 'tabs' });
  let current = 'historique';
  let mode = (p.favModes || []).find((m) => history[m]) || Object.keys(history)[0] || null;

  function drawHistory() {
    const modes = Object.keys(history);
    const canList = mine || p.runsVisible;
    if (!modes.length) return h('p', { class: 'muted small' }, mine ? 'Vous n’avez encore lancé aucune partie.' : 'Aucune partie lancée pour l’instant.');
    return [modes.length > 1 ? seg(modes.map((m) => [m, modeLabel(m)]), mode, (m) => { mode = m; draw(); }) : null,
      h('div', { class: 'row mt-s' }, h('b', { class: 'grow' }, modeLabel(mode)),
        canList ? btn('Voir les parties', () => {
          if (mine) { leave?.(); location.hash = `#/${mode}/historique`; } else openRuns(p, mode);
        }, { kind: 'small ghost', iconName: 'history' }) : null),
      historyTable(history[mode] || {})];
  }

  function draw() {
    mount(head, [['historique', 'Historique'], ['titres', 'Titres'], ['suggestions', 'Suggestions']].map(([id, label]) =>
      h('button', { type: 'button', class: current === id ? 'active' : '', onclick: () => { current = id; draw(); } }, label)));
    // the player hides this part of their profile from this viewer (the server sends none of it)
    if (!mine && p.restricted && current !== 'suggestions') {
      mount(body, h('p', { class: 'muted small' }, p.profileVisibility === 'friends'
        ? `${p.name} réserve son profil à ses amis, certaines informations ne sont pas disponibles.`
        : `${p.name} possède un profil privé, certaines informations ne sont pas disponibles.`));
    } else if (current === 'historique') mount(body, drawHistory());
    else if (current === 'titres') {
      // the heading of my titles, touched: the secret access, for the accounts that opened it
      mount(body, h('h3', { class: 'rubric-title', onclick: mine ? openSecret : null }, mine ? 'Mes titres' : 'Titres'), titlesTable(titles, p.featuredTitle));
    } else {
      mount(body, h('p', { class: 'muted small' }, 'Bientôt : proposer des idées de modes de jeu et d’améliorations de Cable Club.'));
    }
  }

  draw();
  return h('div', { class: 'card profile-rubrics' }, head, body);
}

/** Another player's finished runs in one mode, in a dialog (when they show them to this viewer). */
async function openRuns(p, mode) {
  let runs;
  try { runs = (await srv.get(`/users/${encodeURIComponent(p.id)}/runs?mode=${encodeURIComponent(mode)}`)).runs || []; } catch (e) { errorToast(e); return; }
  const outcome = (r) => (r.won ? 'Réussie' : r.outcome === 'defeat' ? 'Perdue' : r.outcome === 'abandon' ? 'Arrêtée' : 'Terminée');
  modal({ title: `Parties de ${p.name} · ${modeLabel(mode)}`, wide: true, body: runs.length
    ? h('table', { class: 'stat-table' },
      h('thead', null, h('tr', null, ['Date', 'Salle', 'Version', 'Joueurs', 'Issue', 'Captures', 'Morts', 'Badges'].map((c) => h('th', null, c)))),
      h('tbody', null, runs.map((r) => h('tr', null, h('td', null, day(r.at)), h('td', null, r.room || '—'), h('td', null, gameShort(r.gameId)),
        h('td', null, r.players), h('td', null, outcome(r)), h('td', null, r.captures), h('td', null, r.deaths), h('td', null, r.badges)))))
    : h('p', { class: 'muted small' }, 'Aucune partie terminée dans ce mode.') });
}

/** The two columns of a profile (one above the other when the profile is narrow: a phone, a small window). */
function profileLayout(left, right) {
  return h('div', { class: 'profile-wrap' }, h('div', { class: 'profile-layout' }, left, right));
}

/** Whether the server is only reachable on this computer or its local network (the link then opens nowhere else). */
function localAddress(url) {
  let host;
  try { host = new URL(url).hostname.replace(/^\[|\]$/g, ''); } catch { return false; }
  return host === 'localhost' || host.endsWith('.local') || /^(127\.|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|169\.254\.)/.test(host)
    || host === '::1' || /^f[cd]|^fe80/i.test(host);
}

/** The link of a profile, opened in any web browser: only public profiles show there. */
function shareProfile(p, mine) {
  const server = store.state?.link?.server;
  if (!server) return;
  const url = `${server.replace(/\/+$/, '')}/joueur/${encodeURIComponent(p.username)}`;
  const input = h('input', { class: 'input mono', value: url, readonly: true, onfocus: (e) => e.target.select() });
  const pub = p.profileVisibility === 'public';
  modal({
    title: mine ? 'Partager mon profil' : `Partager le profil de ${p.name}`,
    body: h('div', { class: 'stack' },
      h('p', { class: 'muted small' }, 'Ce lien ouvre le profil dans n’importe quel navigateur, sans compte Cable Club.'),
      input,
      !pub ? h('p', { class: 'small' }, mine
        ? 'Votre profil n’est pas public : le lien affichera seulement « Ce profil n’est pas public ». Vous pouvez le rendre public dans Réglages › Confidentialité.'
        : 'Ce profil n’est pas public : le lien n’affichera rien de lui.') : null,
      pub && mine ? h('p', { class: 'faint small' }, p.historyVisibility === 'all'
        ? 'La page montre la partie gauche de votre profil, votre historique, vos titres et la liste de vos parties terminées.'
        : 'La page montre la partie gauche de votre profil, votre historique et vos titres ; pas la liste de vos parties (réservée selon Réglages › Confidentialité).') : null,
      localAddress(server) ? h('p', { class: 'small' }, 'Ce serveur a une adresse locale : le lien ne s’ouvre que sur cet ordinateur ou ce réseau.') : null),
    actions: [
      btn('Ouvrir dans le navigateur', () => openPage('joueur', { username: p.username }).catch(errorToast), { kind: 'ghost', iconName: 'globe' }),
      btn('Copier le lien', () => {
        input.select();
        navigator.clipboard?.writeText(url).then(() => toast('Lien du profil copié.', 'ok', { ms: 1500 }), () => {});
      }, { kind: 'primary' }),
    ],
  });
}

/** The profile of a player, read only, in a large dialog (it opens on any name, in a game too). */
export async function openProfile(userId) {
  const self = me();
  let p;
  let titles;
  let history;
  try {
    [p, titles, history] = await Promise.all([srv.get(`/users/${encodeURIComponent(userId)}`),
      titlesOf(`/users/${encodeURIComponent(userId)}/titles`), historyOf(userId)]);
  } catch (e) { errorToast(e); return; }
  const body = h('div');
  const dlg = modal({ title: 'Profil', body, wide: true });
  dlg.box.classList.add('profile-modal');

  function draw() {
    mount(body, profileLayout(infoColumn(p, titles, { online: p.online, actions: actions() }),
      rubricsColumn(p, titles, history, { leave: () => dlg.close() })));
  }

  function actions() {
    // my own card (my name in a room, in a game): what others see, and the way to change it
    if (p.friend === 'me') {
      return [btn('Modifier mon profil', () => { dlg.close(); location.hash = '#/profil'; }, { kind: 'primary', iconName: 'edit' }),
        btn('Partager', () => shareProfile({ ...p, ...me() }, true), { kind: 'ghost', iconName: 'globe' })];
    }
    const out = [];
    if (p.friend === 'friends') {
      out.push(btn('Message privé', () => { dlg.close(); location.hash = `#/chat/dm-${p.id}`; }, { kind: 'primary', iconName: 'chat' }));
      out.push(btn('Retirer des amis', (e) => act(e.currentTarget, async () => {
        await srv.post(`/friends/${p.id}/remove`); p.friend = 'none'; await refreshFriends(); draw();
      }), { kind: 'ghost' }));
    } else if (p.friend === 'received') {
      out.push(btn('Accepter la demande', (e) => act(e.currentTarget, async () => {
        await srv.post(`/friends/${p.id}/accept`); p.friend = 'friends'; await refreshFriends(); draw();
      }), { kind: 'primary' }));
    } else if (p.friend === 'sent') {
      out.push(btn('Demande envoyée', null, { disabled: true }));
    } else {
      out.push(btn('Ajouter en ami', (e) => act(e.currentTarget, async () => {
        const r = await srv.post('/friends/request', { username: p.username });
        p.friend = r.result === 'friends' ? 'friends' : 'sent';
        toast(r.result === 'friends' ? `${p.name} et vous êtes maintenant amis.` : `Demande envoyée à ${p.name}.`, 'ok');
        await refreshFriends(); draw();
      }), { kind: 'primary', iconName: 'plus' }));
    }
    out.push(btn(p.blocked ? 'Débloquer' : 'Bloquer', async (e) => {
      const b = e.currentTarget;
      if (!p.blocked && !await confirmDialog(`Bloquer ${p.name}`, 'Vous ne verrez plus ses messages dans le chat et il ne pourra plus vous écrire en privé.', { okLabel: 'Bloquer', danger: true })) return;
      act(b, async () => { await srv.post(`/users/${p.id}/block`, { on: !p.blocked }); p.blocked = !p.blocked; draw(); });
    }, { kind: 'ghost danger small', iconName: 'block' }));
    if (p.profileVisibility === 'public') out.push(btn('Partager', () => shareProfile(p, false), { kind: 'ghost small', iconName: 'globe' }));
    out.push(btn('Signaler', () => openReport({ userId: p.id, name: p.name }), { kind: 'ghost small', iconName: 'flag' }));
    if (self?.admin) {
      out.push(btn('Rendre muet 24 h', (e) => act(e.currentTarget, async () => {
        await srv.post('/chat/mute', { userId: p.id, minutes: 1440 }); toast(`${p.name} ne peut plus écrire dans le chat général pendant 24 h.`, 'ok');
      }), { kind: 'ghost small' }));
      out.push(btn('Rendre la parole', (e) => act(e.currentTarget, async () => {
        await srv.post('/chat/mute', { userId: p.id, minutes: 0 }); toast(`${p.name} peut de nouveau écrire.`, 'ok');
      }), { kind: 'ghost small' }));
      out.push(btn('Titres (modération)', () => openTitlesModeration(p), { kind: 'ghost small' }));
      out.push(btn('Supprimer le compte', () => adminDeleteAccount(p, () => dlg.close()), { kind: 'ghost small danger', iconName: 'trash' }));
    }
    return out;
  }

  draw();
}

/** Makes any image a square PNG of at most 256 pixels (sent in base64; the server makes it 128). */
function shrink(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      const side = Math.min(img.naturalWidth, img.naturalHeight);
      const out = Math.min(256, side);
      const c = document.createElement('canvas');
      c.width = out;
      c.height = out;
      const ctx = c.getContext('2d');
      // small pixel art (sprites) stays sharp
      ctx.imageSmoothingEnabled = side > 128;
      ctx.imageSmoothingQuality = 'high';
      ctx.drawImage(img, (img.naturalWidth - side) / 2, (img.naturalHeight - side) / 2, side, side, 0, 0, out, out);
      URL.revokeObjectURL(url);
      resolve(c.toDataURL('image/png'));
    };
    img.onerror = () => { URL.revokeObjectURL(url); reject(new Error('Image illisible (PNG, JPEG, GIF, WebP…).')); };
    img.src = url;
  });
}

/**
 * The heading of my titles, touched: the words of the secret access for an account that opened it (the server alone
 * knows them); nothing at all for the others, not even an error.
 */
async function openSecret() {
  let text;
  try { text = (await srv.get('/me/secret')).text; } catch { return; }
  if (text) modal({ title: 'Mes titres', body: h('div', { class: 'stack' }, text.split(/\n{2,}/).map((p) => h('p', { style: { whiteSpace: 'pre-line' } }, p))) });
}

/** My profile: the same two columns, editable, then the settings of the account. */
export function renderProfile(container) {
  const page = h('div', { class: 'page' });
  container.appendChild(page);
  const columns = h('div');
  let titles = [];
  let history = {};
  let alive = true;

  function drawColumns() {
    const u = me() || {};
    mount(columns, profileLayout(
      infoColumn(u, titles, { editable: true, online: true, onSave: async () => { await refreshState(); drawColumns(); } }),
      rubricsColumn(u, titles, history, { mine: true })));
  }

  function draw() {
    const u = me() || {};
    const oldPw = h('input', { class: 'input', type: 'password', autocomplete: 'current-password' });
    const newPw = h('input', { class: 'input', type: 'password', autocomplete: 'new-password' });
    const restore = keepScroll(page);
    mount(page,
      h('div', { class: 'page-head' }, h('div', { class: 'row top' },
        mobile ? h('a', { class: 'btn ghost icon-only', href: '#/moi', title: 'Retour' }, icon('back')) : null,
        h('div', { class: 'grow' }, h('h1', null, 'Mon profil'), h('p', null, 'Ce que les autres joueurs voient en touchant votre nom ou votre photo.')),
        btn('Partager', () => shareProfile(me() || {}, true), { kind: 'ghost', iconName: 'globe' }))),
      columns,
      // the leaderboards: nobody appears in them without asking (point 3)
      h('div', { class: 'section-title' }, h('h2', null, 'Classements')),
      h('div', { class: 'card' }, h('div', { class: 'rule-row' },
        h('div', { class: 'grow' }, h('b', null, 'Apparaître dans les classements'),
          h('small', null, 'Votre pseudo, votre photo et vos résultats (parties terminées, victoires, morts, survie) deviennent visibles par tous les joueurs de ce serveur, dans l’onglet « Classements » de chaque mode. Désactivé tant que vous ne le demandez pas ; vous pouvez le retirer à tout moment.')),
        switchEl(!!u.ranked, (v) => act(null, async () => {
          await local.post('/api/me/profile', { ranked: v });
          await refreshState();
          toast(v ? 'Vous apparaissez dans les classements.' : 'Vous n’apparaissez plus dans les classements.', 'ok');
          draw();
        })))),
      // the account: not shown to the other players
      h('div', { class: 'section-title' }, h('h2', null, 'Compte')),
      h('div', { class: 'card stack' },
        h('p', { class: 'muted small' }, `Connecté en tant que @${u.username || '?'} sur ${store.state?.link?.server || 'le serveur'}.`),
        h('div', { class: 'grid2' }, field('Mot de passe actuel', oldPw), field('Nouveau mot de passe', newPw, '8 caractères minimum.')),
        h('div', { class: 'row wrap' }, btn('Changer le mot de passe', (e) => act(e.currentTarget, async () => {
          await local.post('/api/me/password', { old: oldPw.value, new: newPw.value });
          oldPw.value = ''; newPw.value = '';
          toast('Mot de passe changé. Vos autres appareils devront se reconnecter.', 'ok');
        })), h('span', { class: 'grow' }),
        btn('Se déconnecter', async (e) => {
          const b = e.currentTarget;
          if (await confirmDialog('Se déconnecter', 'Le jeu en cours sera fermé.')) act(b, async () => { await local.post('/api/auth/logout'); location.hash = '#/'; location.reload(); });
        }, { kind: 'ghost danger', iconName: 'logout' })),
        h('div', { class: 'row top danger-zone stack-phone' },
          h('div', { class: 'grow' }, h('b', null, 'Supprimer mon compte'),
            h('div', { class: 'tiny muted' }, 'Définitif : profil, amis, messages et sauvegardes du serveur.')),
          btn('Supprimer…', () => openDeleteAccount(), { kind: 'ghost danger small', iconName: 'trash' }))),
      u.admin ? [h('div', { class: 'section-title' }, h('h2', null, 'État du serveur')), serverCard(),
        h('div', { class: 'section-title' }, h('h2', null, 'Modération')), reportsCard(),
        h('div', { class: 'section-title' }, h('h2', null, 'Parties à vérifier')), flaggedRunsCard()] : null,
      h('div', { class: 'center mt' }, legalLinks()),
      u.createdAt ? h('p', { class: 'tiny faint center' }, `Compte créé le ${dateTime(u.createdAt)}`) : null);
    restore();
  }

  draw();
  drawColumns();
  const u = me();
  Promise.all([titlesOf('/me/titles'), u ? historyOf(u.id) : {}]).then(([t, hist]) => {
    if (!alive) return;
    titles = t;
    history = hist;
    drawColumns();
  });
  return () => { alive = false; };
}

export const profileOf = () => store.state?.link?.user;
