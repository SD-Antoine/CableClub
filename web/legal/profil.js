// A player's profile shared as a link (/joueur/<identifiant>), read in any web browser without an account: only the
// profiles their players made public. Everything the player wrote is put in as text, never as HTML.
(function () {
  'use strict';

  const GAMES = {
    red: 'Rouge', blue: 'Bleue', yellow: 'Jaune', gold: 'Or', silver: 'Argent', crystal: 'Cristal',
    ruby: 'Rubis', sapphire: 'Saphir', emerald: 'Émeraude', firered: 'Rouge Feu', leafgreen: 'Vert Feuille',
    diamond: 'Diamant', pearl: 'Perle', platinum: 'Platine', heartgold: 'Or HeartGold', soulsilver: 'Argent SoulSilver',
    black: 'Noire', white: 'Blanche', black2: 'Noire 2', white2: 'Blanche 2',
  };
  const MODES = { vanilla: 'Vanilla', soullink: 'Soul Link', nuzlocke: 'Nuzlocke', sololocke: 'Sololocke', shinylocke: 'Shinylocke' };
  const OUTCOMES = { victory: 'Victoire', defeat: 'Défaite', abandon: 'Abandon' };

  const game = (id) => GAMES[id] || id || '—';
  const mode = (id) => MODES[id] || id || '—';
  const short = (ms) => (ms ? new Date(ms).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) : '—');
  const day = (ms) => (ms ? new Date(ms).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' }) : '—');
  const playTime = (ms) => {
    const min = Math.floor((ms || 0) / 60000);
    if (min < 60) return `${min} min`;
    return `${Math.floor(min / 60)} h ${String(min % 60).padStart(2, '0')}`;
  };

  /** An element: attributes, then children (strings become text). */
  function el(tag, attrs, ...children) {
    const e = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs || {})) {
      if (v != null && v !== false) e.setAttribute(k, v);
    }
    for (const c of children.flat(Infinity)) {
      if (c != null && c !== false) e.append(c instanceof Node ? c : String(c));
    }
    return e;
  }
  const table = (head, rows) => el('table', null, el('thead', null, el('tr', null, head.map((x) => el('th', null, x)))),
    el('tbody', null, rows.map((r) => el('tr', null, r.map((x) => el('td', null, x))))));
  const ranked = (values, label) => (values && values.length
    ? el('ol', { class: 'ranked' }, values.map((v) => el('li', null, label(v)))) : el('span', { class: 'muted' }, '—'));

  const root = document.getElementById('profile');
  const name = decodeURIComponent(location.pathname.replace(/^\/joueur\//, '').replace(/\/$/, ''));

  function notPublic() {
    document.title = 'Profil — Cable Club';
    root.replaceChildren(el('div', { class: 'card' }, el('h1', null, "Ce profil n'est pas public."),
      el('p', { class: 'muted' }, "Son joueur ne le montre pas sur le web. S'il est votre ami, vous pouvez le voir dans l'application Cable Club.")));
  }

  function info(p, titles) {
    const featured = titles.find((t) => t.id === p.featuredTitle);
    const pic = p.avatar
      ? el('img', { class: 'avatar', src: `/api/public/players/${encodeURIComponent(p.username)}/avatar?v=${p.avatar}`, alt: '' })
      : el('div', { class: 'avatar' }, (p.name || '?').trim().charAt(0).toUpperCase());
    return el('section', { class: 'card info' },
      el('div', { class: 'who' }, pic, el('div', null, el('h1', null, p.name), el('div', { class: 'muted' }, `@${p.username}`))),
      featured ? el('div', null, el('span', { class: 'chip', title: featured.text || '' }, featured.name)) : null,
      el('div', { class: 'muted small' }, el('span', { class: p.online ? 'dot on' : 'dot' }), p.online ? ' En ligne' : ' Hors ligne',
        p.createdAt ? ` · membre depuis le ${day(p.createdAt)}` : ''),
      p.bio ? el('p', { class: 'bio' }, p.bio) : el('p', { class: 'muted small' }, 'Pas encore de bio.'),
      el('div', { class: 'fav' }, el('small', null, 'Modes préférés'), ranked(p.favModes, mode)),
      el('div', { class: 'fav' }, el('small', null, 'Versions préférées'), ranked(p.favGames, game)),
      el('div', { class: 'fav' }, el('small', null, 'Pokémon préféré'), p.favPokemon ? el('b', null, p.favPokemon) : el('span', { class: 'muted' }, '—')),
      el('div', { class: 'fav' }, el('small', null, 'Temps de jeu'), el('b', null, playTime(p.playTime))));
  }

  function history(p) {
    const modes = Object.entries(p.history || {});
    if (!modes.length) return el('p', { class: 'muted' }, 'Aucune partie pour l’instant.');
    return modes.map(([m, games]) => {
      const rows = Object.entries(games).map(([g, s]) => [game(g), s.played || 0, s.won || 0, s.running || 0, playTime(s.time)]);
      return [el('h3', null, mode(m)), table(['Version', 'Parties', 'Réussies', 'En cours', 'Temps de jeu'], rows)];
    });
  }

  function titleList(titles) {
    if (!titles.length) return el('p', { class: 'muted' }, 'Aucun titre pour l’instant.');
    const sorted = [...titles].sort((a, b) => (a.gen ?? 99) - (b.gen ?? 99) || (a.at || 0) - (b.at || 0));
    return table(['Titre', 'Mode', 'Version', 'Obtenu le', 'Joueurs qui l’ont'],
      sorted.map((t) => [el('b', { title: t.text || '' }, t.name), mode(t.mode), game(t.game), short(t.at), t.share == null ? '—' : `${t.share} %`]));
  }

  function runs(list) {
    if (!list.length) return el('p', { class: 'muted' }, 'Aucune partie terminée pour l’instant.');
    return table(['Date', 'Salle', 'Mode', 'Version', 'Fin', 'Captures', 'Morts', 'Badges'],
      list.map((r) => [short(r.at), r.room || '—', mode(r.family || r.mode), game(r.gameId), OUTCOMES[r.outcome] || r.outcome,
        r.captures, r.deaths, r.badges]));
  }

  function show(p) {
    const titles = p.titles || [];
    document.title = `${p.name} — Cable Club`;
    const right = el('section', { class: 'card' },
      el('h2', null, 'Historique'), history(p),
      el('h2', null, 'Titres'), titleList(titles),
      p.runs ? [el('h2', null, 'Parties terminées'), runs(p.runs)] : null);
    root.replaceChildren(el('div', { class: 'profile' }, info(p, titles), right));
  }

  if (!/^[A-Za-z0-9_.-]{1,40}$/.test(name)) {
    notPublic();
    return;
  }
  fetch(`/api/public/players/${encodeURIComponent(name)}`)
    .then((r) => (r.ok ? r.json() : null))
    .then((p) => (p ? show(p) : notPublic()))
    .catch(() => root.replaceChildren(el('p', { class: 'msg err' }, 'Le profil n’a pas pu être chargé. Réessayez plus tard.')));
})();
