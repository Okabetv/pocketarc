# Retrodex website

Static site, no build step: open it with any web server (`python3 -m http.server` in this folder).

- `strings.js`: every text, in Italian, English, Spanish and French, plus news and questions.
- `app.js`: pages and navigation. Download links are in `LINKS`; `null` means "not available yet".
- `sprites.js`, `world.js`: original pixel art and animated scenes.
- `preview.js`: the yellow preview bar. Remove its script tag in `index.html` before going online.

Fonts (Jersey 15, Silkscreen, Inter) are under the SIL Open Font License.

## At every new app version

Add the version at the top of `NEWS` in `strings.js` (three or four short lines, in all four languages),
remove `soon` from the one just released, and update `VERSION` in `app.js`.
