#!/usr/bin/env python3
"""Generate Android string resources from the desktop app's i18n.py (9 translations + English).

Usage: python3 tools/gen_strings.py   (run from the project root)
Strings whose value is an English key present in i18n.T are translated; the rest are English-only.
"""
import os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
import i18n

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
FOLDER = {"de": "values-de", "ja": "values-ja", "fr": "values-fr", "es": "values-es", "it": "values-it",
          "ko": "values-ko", "ru": "values-ru", "pl": "values-pl", "zh": "values-zh-rCN"}

# resource name -> English text. Texts that exist in i18n.T are translated automatically.
S = {
 "nav_folders": "Folders", "nav_artists": "Artists", "nav_albums": "Albums", "nav_genres": "Genres",
 "nav_playlists": "Playlists", "nav_favorites": "Favorites", "nav_recent": "Recently Added",
 "now_playing": "Now Playing", "queue": "Queue", "settings": "Settings",
 "search_hint": "Search albums, artists, tracks…", "library": "Library", "stop": "Stop",
 "sleep_timer": "Sleep timer", "queue_all": "Queue all", "clear": "Clear", "save_dots": "Save…",
 "from_queue": "From queue", "nothing_playing": "Nothing playing", "language": "Language",
 "rescan": "Rescan library (changes only)", "off": "Off", "n_min": "{n} min",
 "end_of_track": "End of this track", "resume_last": "Resume last session on launch",
 "loading": "Loading…", "scanning": "Scanning…",
 "no_playlists": "No playlists yet — add tracks to the queue and press Save…",
 "no_favorites": "No favorites yet — press ♡ in the player", "no_results": "No results",
 "nothing_here": "Nothing here", "unknown_artist": "Unknown Artist", "unknown_genre": "Unknown Genre",
 "add_to_queue": "Add to queue", "play_next": "Play next", "delete_playlist": "Delete playlist",
 "play_now": "Play now", "move_to_top": "Move to top", "remove": "Remove",
 "tracks_added": "Tracks added to the queue: {n}", "queue_empty": "The queue is empty",
 "saved_playlist": "Saved playlist “{name}”", "save_playlist": "Save playlist",
 "playlist_name": "Playlist name:", "items_n": "Items: {n}",
 # English-only (new on Android)
 "grant_title": "Allow access to your music",
 "grant_body": "NeonPlayer needs permission to read the audio files on this device to build your library.",
 "grant_button": "Grant access", "play": "Play", "shuffle": "Shuffle", "ui_font_size": "UI font size",
 "system_default": "System default", "cancel": "Cancel", "ok": "OK", "various_artists": "Various Artists",
 "no_music": "No music found on this device", "tracks_n": "{n} tracks", "folders_n": "{n} folders",
 "lyrics": "Lyrics", "no_lyrics": "No lyrics found for this track", "import_lrc": "Import .lrc file…",
 "lyrics_folder": "Lyrics folder (.lrc files)…", "crossfade": "Crossfade", "off_gapless": "Off (gapless)",
 "n_s": "{n} s", "replaygain": "ReplayGain", "rg_track": "Track gain", "rg_album": "Album gain",
 "equalizer": "Equalizer", "eq_enabled": "Enabled", "eq_presets": "Presets", "reset": "Reset", "vol": "VOL",
 "eq_unavailable": "The system equalizer is not available on this device",
 "visualizer": "Visualizer (full screen)", "back": "Back",
 "shortcut_shuffle_all": "Shuffle all", "shortcut_shuffle_favs": "Shuffle favorites", "shortcut_resume": "Resume",
 "widget_idle": "NeonPlayer - tap to play", "widget_now_playing": "NeonPlayer - now playing",
 "widget_shuffle": "NeonPlayer - shuffle", "widget_recent": "NeonPlayer - recent albums",
 "widget_now_playing_desc": "Cover, title and playback controls",
 "widget_shuffle_desc": "One-tap shuffle of your library or favorites",
 "widget_recent_desc": "Latest albums - tap one to play it",
 "tab_cover": "Cover",
}

def fmt(s, lang):
    if lang in i18n.ELLIPSIS_FIX:
        s = s.replace("…", "...")
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    s = s.replace("{n}", "%1$d").replace("{name}", "%1$s")
    return s

def write(path, items, lang):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n')
        if lang == "en":
            f.write('    <string name="app_name" translatable="false">NeonPlayer</string>\n')
        for name, text in items:
            f.write(f'    <string name="{name}">{fmt(text, lang)}</string>\n')
        f.write("</resources>\n")

write(os.path.join(RES, "values", "strings.xml"), list(S.items()), "en")
for code, folder in FOLDER.items():
    items = [(n, i18n.TR[code][t]) for n, t in S.items() if t in i18n.TR[code]]
    # 'tracks_n' / 'folders_n' are not in i18n; English fallback applies
    write(os.path.join(RES, folder, "strings.xml"), items, code)
print("generated", len(S), "strings x", 1 + len(FOLDER), "locales")
