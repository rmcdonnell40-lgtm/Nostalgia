# Nostalgia — V25 organised source project

This is a structural refactor of `Nostalgia_v25_Rainy_Glass_Day_Night.html`, not a feature update. All 13 room themes and the Standard Player are retained. Artwork files are extracted without recompression or resizing.

## Run

Extract the whole ZIP, keeping the folder structure intact. Open `index.html` in a desktop browser, or serve the folder through a static web server (recommended for consistent browser behavior and deployment):

```sh
python3 -m http.server 8000
```

Open `http://localhost:8000` in a browser. On GitHub Pages, publish the contents of this folder with `index.html` at the publishing root. Do not upload only `index.html`. Radio, IPTV and podcast services still require internet access and may have provider restrictions.

## Layout

- `index.html` — interface markup, inline SVG geometry and masks.
- `assets/themes/<theme>/background.*` — room artwork, also used as the theme thumbnail. Additional image textures, overlays and masks live alongside their theme.
- `assets/manifest.json` — inventory of the 26 extracted images, with dimensions, format, size and SHA-256 checksum at extraction.
- `css/` — existing stylesheets, in original cascade order. Most room positioning rules remain in `base-and-room-themes.css`.
- `js/player.js` — media playback, controls, radio, IPTV and podcasts, including the existing bundled player code.
- `js/themes.js` — artwork paths, theme state, theme switching and effect toggles.
- `js/room-aspect.js` — room scaling behavior.
- `js/effects/` — existing separate effect scripts, including Rainy Glass, cabin fire, steam and dynamic lighting. Some simpler effects are still implemented in CSS and `themes.js`.
- `tools/build_single_file.py` — rebuild a portable standalone HTML version from the source project, for phones or sharing.

## Adding or updating a room

1. Put artwork and any associated textures in `assets/themes/<theme-slug>/`.
2. Update the relevant references in `js/themes.js` and add the theme card to `index.html` if it is new.
3. Add or edit the screen geometry and effects in CSS and the relevant JavaScript files.
4. When adding a new image, register its root-relative path and MIME type in `assets/manifest.json`; refresh its size, dimensions and checksum when replacing it. Paths in JavaScript and HTML are relative to the document; in external CSS, use `../assets/themes/...`.
5. Test the room with a video and audio/podcast playback, all aspect modes, and theme switching. Keep the source project as the working baseline.

## Build the portable edition

```sh
python3 tools/build_single_file.py
```

The output is `dist/Nostalgia.html`. No third-party build packages are required. On the initial refactor this script produced a byte-identical copy of the supplied V25 HTML.

## Validation

All 26 extracted images were decoded and checked, each JavaScript file passed Node syntax checking, and the portable build matched the original V25 byte for byte. Interactive browser testing was blocked by the execution environment's navigation policy. The split version still needs a device/browser smoke test before release.
