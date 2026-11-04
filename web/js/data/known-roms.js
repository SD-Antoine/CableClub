// The official copies of the games, by checksum: known-roms.json next to this file, the same file the server reads.
// Loaded once when the interface starts (loadKnownRoms in app.js).

let GAMES = {};

export async function loadKnownRoms() {
  try {
    const res = await fetch(new URL('./known-roms.json', import.meta.url));
    if (res.ok) GAMES = (await res.json()).games || {};
  } catch {
    // unreadable: no copy is offered for a partie à titres (the server decides anyway)
  }
}

/** Whether this file is an official copy of the game in this language: it may play a partie à titres. */
export function isKnownRom(gameId, lang, crc) {
  const crcs = GAMES[gameId]?.[lang];
  return !!crc && !!crcs && crcs.some((c) => c.toUpperCase() === String(crc).toUpperCase());
}
