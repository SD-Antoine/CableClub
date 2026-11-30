package cableclub.server;

import cableclub.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where the room's ROM of a player stands (point 9 of the follow-up of the audit of 2026-11-10): what their
 * application told the server about the copy it made locally (never the ROM itself). Typed reading of the map stored
 * in the room's file, kept as it was read and written back as it is: the stored rooms never change because of this
 * type.
 */
final class MemberRom {

    private final Map<String, Object> raw;

    MemberRom(Map<String, Object> raw) {
        this.raw = raw == null ? new LinkedHashMap<>() : raw;
    }

    /** No ROM yet. */
    static MemberRom missing() {
        return new MemberRom(new LinkedHashMap<>(Map.of("status", "missing")));
    }

    /** What the application reports (the keys in this order, as the rooms have always been stored). */
    static MemberRom of(String status, String crc, String sourceCrc, String lang, String gameId, String error, String client,
            long at) {
        return new MemberRom(Json.map("status", status, "crc", crc, "sourceCrc", sourceCrc, "lang", lang, "gameId", gameId,
                "error", error, "client", client, "at", at));
    }

    /** "missing", "making", "ready", "error"… */
    String status() {
        return Json.str(raw, "status");
    }

    boolean ready() {
        return "ready".equals(status());
    }

    /** The CRC of the room's ROM made by the player's application (the same for everyone unless one ROM per player). */
    String crc() {
        return Json.str(raw, "crc");
    }

    /** The CRC of the player's own copy, the room's ROM was made from it (equal to {@link #crc} when unchanged). */
    String sourceCrc() {
        return Json.str(raw, "sourceCrc");
    }

    /** The language of the player's copy ("fr", "en"…). */
    String lang() {
        return Json.str(raw, "lang");
    }

    /** The version of the application that made the ROM (from 0.12; null before). */
    String client() {
        return Json.str(raw, "client");
    }

    /** The map stored in the room's file. */
    Map<String, Object> toJson() {
        return raw;
    }
}
