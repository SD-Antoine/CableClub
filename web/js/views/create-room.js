// New room: game, players and name → rules → randomization.

import { h, mount, keepScroll, modal, btn, field, seg, icon, errorToast, switchEl } from '../ui.js';
import { local, srv } from '../api.js';
import { store } from '../store.js';
import { GAMES, LANG, GEN_SHORT, support, gameName } from '../data/games.js';
import { ruleDefaults, playerChoices, modeAvailable, modeGenerations } from '../data/rules.js';
import { specOf, modeName, modesOfFamily, isOfficial, playersOf } from '../data/modes.js';
import { defaultRando } from '../data/rando.js';
import { isKnownRom } from '../data/known-roms.js';
import { rulesEditor, randoEditor, modeInfo } from './parts.js';

// the rules a partie à titres keeps off (the server refuses them too)
const TITLED_RULES = { saveStates: false, honorNoEvolution: false };

/**
 * A new room of a tab's mode, or of a given mode (an official id or an imported mode file, from the mode editor).
 * A tab with several official modes (the Nuzlocke and the Nuzlocke Hardcore) lets the player choose.
 */
export async function openCreateRoom(tab = 'soullink', given = null, { published = false } = {}) {
  const choices = given ? [specOf(given)] : modesOfFamily(tab).length ? modesOfFamily(tab) : [specOf(tab)];
  let mode = choices.find((s) => s.id === tab) || choices[0];
  const custom = !isOfficial(mode);
  // an imported mode gives a public room once it is in the gallery (« published »: this very file)
  const privateOnly = custom && !published;
  let all;
  try {
    all = (await local.get('/api/library')).roms.filter((r) => r.present);
  } catch (e) { errorToast(e); return; }
  // the games this mode can be played with (the Shinylocke needs shinies: not the first generation)
  let library = all.filter((r) => modeAvailable(mode, r.gen, r.gameId));

  const user = store.state?.link?.user;
  const st = {
    step: 0,
    romId: library[0]?.id || null,
    name: '',
    maxPlayers: playersOf(mode).min === 1 ? 1 : Math.max(2, playersOf(mode).min),
    visibility: 'private',
    titled: false,
    rules: { ...ruleDefaults(mode) },
    rando: null,
  };
  const body = h('div');
  const foot = h('div', { class: 'row', style: { width: '100%' } });
  const m = modal({ title: custom ? `Nouvelle salle « ${mode.name} »` : `Nouvelle salle ${modeName(mode)}`, body: h('div', null, body), wide: true, actions: [foot] });

  const rom = () => library.find((r) => r.id === st.romId);
  const gen = () => Number(rom()?.gen || 3);

  let drawnStep = -1;
  function draw() {
    // a redraw within the same step keeps the scroll position (switches, options)
    const restore = drawnStep === st.step ? keepScroll(body) : () => {};
    drawnStep = st.step;
    const steps = ['Jeu', 'Règles', 'Randomisation'];
    const head = h('div', { class: 'row mb' }, steps.map((s, i) => h('span', { class: ['chip', i === st.step && 'accent'] }, `${i + 1}. ${s}`)));
    let content;
    if (st.step === 0) content = gameStep();
    else if (st.step === 1) content = h('div', null, h('p', { class: 'muted mb' }, 'Vous pourrez les ajuster à tout moment, même en cours de partie.'),
      st.titled ? h('p', { class: 'tiny muted mb' }, 'Partie à titres : pas de sauvegardes d’état, pas de règle « Pas d’évolution ».') : null,
      rulesEditor(st.rules, { editable: true, mode, gen: gen(), gameId: rom()?.gameId, onChange: (c) => { Object.assign(st.rules, c, st.titled ? TITLED_RULES : {}); draw(); } }));
    else if (st.titled) content = h('div', { class: 'empty' }, h('b', null, 'Jeu original'),
      h('p', null, 'Une partie à titres se joue sur votre copie du jeu, sans randomisation et avec le taux de chromatiques du jeu.'));
    else {
      if (!st.rando) st.rando = defaultRando(gen());
      content = randoEditor(st.rando, gen(), () => {});
    }
    mount(body, head, content);
    restore();
    requestAnimationFrame(restore);
    mount(foot,
      st.step > 0 ? btn('Retour', () => { st.step--; draw(); }) : h('span'),
      h('span', { class: 'grow' }),
      st.step < 2 ? btn('Continuer', () => { if (st.step === 0 && !rom()) return; st.step++; draw(); }, { kind: 'primary', disabled: !rom() })
        : btn('Créer la salle', (e) => create(e.currentTarget), { kind: 'primary', iconName: 'check' }));
  }

  /** Another official mode of the tab (the Nuzlocke Hardcore…): its rules, players and games. */
  function chooseMode(id) {
    mode = choices.find((s) => s.id === id) || mode;
    library = all.filter((r) => modeAvailable(mode, r.gen, r.gameId));
    if (!library.some((r) => r.id === st.romId)) st.romId = library[0]?.id || null;
    st.rules = { ...ruleDefaults(mode), ...(st.titled ? TITLED_RULES : {}) };
    const { min, max } = playersOf(mode);
    st.maxPlayers = Math.max(min, Math.min(max, st.maxPlayers));
    draw();
  }

  function modePicker() {
    if (custom) return modeInfo(mode);
    if (choices.length < 2) return null;
    return h('div', { class: 'stack' }, field('Mode', seg(choices.map((s) => [s.id, s.name]), mode.id, chooseMode)),
      mode.description ? h('p', { class: 'tiny muted' }, mode.description) : null);
  }

  function gameStep() {
    if (!library.length) {
      // a mode some generations cannot play (the Shinylocke: none in generation 1) tells from which one it can
      const gens = modeGenerations(mode);
      const limited = gens.length < 5;
      return h('div', { class: 'stack l' }, modePicker(), h('div', { class: 'empty' }, h('b', null, limited ? `Aucun jeu compatible dans votre bibliothèque` : 'Aucune ROM dans votre bibliothèque'),
        h('p', null, limited ? `Le ${modeName(mode)} se joue avec les jeux de la ${gens[0]}e génération et plus : ajoutez-en un dans « Mes ROMs ».`
          : 'Ajoutez d’abord les ROMs de vos jeux (copies de vos cartouches).'),
        h('div', { class: 'mt' }, btn('Ouvrir « Mes ROMs »', () => { m.close(); location.hash = '#/roms'; }, { kind: 'primary' }))));
    }
    // the generation first, then one line per game of it (the file name only tells two copies of a game apart)
    const gens = [...new Set(library.map((r) => Number(r.gen)))].sort();
    const order = Object.keys(GAMES);
    const roms = library.filter((r) => Number(r.gen) === gen())
      .sort((a, b) => order.indexOf(a.gameId) - order.indexOf(b.gameId) || String(a.lang).localeCompare(String(b.lang)));
    const twin = (r) => roms.some((x) => x !== r && x.gameId === r.gameId && x.lang === r.lang);
    // the end of the file name is what tells two copies apart (« …Enhanced)_apfix.nds »)
    const tail = (file) => (file.length > 32 ? `…${file.slice(-31)}` : file);
    const pick = (r) => { st.romId = r.id; st.rando = null; st.titled = st.titled && canBeTitled(r); draw(); };
    const name = h('input', { class: 'input', placeholder: `${user?.name || 'Ma'} salle`, value: st.name, oninput: (e) => { st.name = e.target.value; } });
    return h('div', { class: 'stack l' },
      modePicker(),
      h('div', { class: 'stack' },
        gens.length > 1 ? field('Génération', seg(gens.map((g) => [g, GEN_SHORT[g]]), gen(),
          (g) => pick(library.find((r) => Number(r.gen) === g)))) : null,
        h('div', { class: 'pick-list' }, roms.map((r) => h('button', { type: 'button', class: ['pick', st.romId === r.id && 'selected'], onclick: () => pick(r) },
          h('span', { class: 'pick-dot' }),
          h('span', { class: 'grow' }, h('b', null, gameName(r.gameId)), twin(r) ? h('small', { title: r.file }, tail(r.file)) : null),
          h('span', { class: 'chip' }, LANG[r.lang] || r.lang))))),
      rom() ? h('p', { class: 'tiny faint' }, icon('info'), ' ', support(gen(), mode, rom().gameId)) : null,
      h('div', { class: 'grid2' },
        field('Nom de la salle', name),
        field('Joueurs', seg(playerChoices(mode), st.maxPlayers, (v) => { st.maxPlayers = v; if (v < 2) st.visibility = 'private'; draw(); }))),
      h('div', { class: ['rule-row', (st.maxPlayers < 2 || privateOnly) && 'soon'] }, h('div', { class: 'grow' }, h('b', null, 'Salle publique'),
        h('small', null, privateOnly ? 'Une salle d’un mode importé reste privée tant que le mode n’est pas publié dans la galerie : vos invités (ou ceux qui ont le code) entrent.'
          : st.maxPlayers < 2 ? 'Une salle solo ne peut pas être publique : personne ne pourrait la rejoindre.'
          : 'Elle apparaît dans « Salles publiques » : n’importe quel joueur du serveur peut la trouver et la rejoindre tant que l’aventure n’est pas lancée. Sinon, seuls vos invités (ou ceux qui ont le code) entrent.')),
      switchEl(st.visibility === 'public' && st.maxPlayers >= 2 && !privateOnly, (v) => { st.visibility = v ? 'public' : 'private'; }, { disabled: st.maxPlayers < 2 || privateOnly })),
      h('div', { class: ['rule-row', !canBeTitled(rom()) && 'soon'] }, h('div', { class: 'grow' }, h('b', null, 'Partie à titres'),
        h('small', null, custom ? 'Une partie à titres se joue avec un mode officiel.'
          : !canBeTitled(rom()) ? 'Cette copie du jeu n’est pas reconnue pour une partie à titres.'
          : 'Le jeu original, sans aucune modification : pas de randomisation, de sauvegardes d’état ni d’échanges. Chaque joueur doit avoir une copie reconnue et une version à jour de Cable Club.')),
      switchEl(st.titled, (v) => { st.titled = v; if (v) Object.assign(st.rules, TITLED_RULES); }, { disabled: !canBeTitled(rom()) })));
  }

  /** An official mode, and a copy of the game the server recognizes. */
  function canBeTitled(r) {
    return !custom && !!r && isKnownRom(r.gameId, r.lang, r.crc);
  }

  async function create(button) {
    const r = rom();
    button.disabled = true;
    try {
      const room = await srv.post('/rooms', {
        name: st.name.trim() || `${user?.name || 'Ma'} salle`,
        game: { gameId: r.gameId, name: gameName(r.gameId), gen: Number(r.gen), platform: r.platform, romCode: r.romCode, lang: r.lang, crc: r.crc },
        maxPlayers: st.maxPlayers,
        visibility: privateOnly ? 'private' : st.visibility,
        // an imported mode travels as its file (the room keeps its own copy); an official one by its id
        ...(custom ? { modeFile: mode } : { mode: mode.id }),
        rules: st.rules,
        ...(st.titled ? { titled: true, rando: { ...defaultRando(gen()), enabled: false } }
          : { rando: { ...st.rando, seed: st.rando.seed || undefined } }),
      });
      store.rooms.set(room.id, room);
      m.close();
      location.hash = `#/salle/${room.id}`; // the room page prepares the leader's ROM right away
    } catch (e) {
      errorToast(e);
      button.disabled = false;
    }
  }

  draw();
}

