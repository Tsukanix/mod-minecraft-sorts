// Rend les images de référence : node tools/architecture/rendre.mjs [scène ...] [--sortie dossier]
// Demande Playwright avec Chromium. Les PNG doublés (deux fois la taille finale) sont ensuite réduits par finir.py.
import { createRequire } from 'node:module';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
const { chromium } = createRequire(import.meta.url)('playwright');
const here = dirname(fileURLToPath(import.meta.url)), args = process.argv.slice(2), k = args.indexOf('--sortie');
const out = k >= 0 ? args.splice(k, 2)[1] : '/tmp/architecture'; mkdirSync(out, { recursive: true });
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--js-flags=--max-old-space-size=8000'] });
const page = await browser.newPage(); page.on('console', m => m.text().includes('GL Driver') || console.log(m.text())); page.on('pageerror', e => { console.error(e); process.exitCode = 1; });
await page.exposeFunction('save', (name, data) => writeFileSync(join(out, name + '.png'), Buffer.from(data.split(',')[1], 'base64')));
await page.setContent('<body></body>');
for (const f of ['moteur.js', 'batir.js', 'scenes.js']) await page.addScriptTag({ path: join(here, f) });
const names = args.length ? args : await page.evaluate(() => Object.keys(SCENES));
for (const n of names) { const t = Date.now(); const r = await page.evaluate(async n => {
	const { w, shots } = SCENES[n](); if (!window.cv) window.cv = init(...(window.SIZE || [2880, 1620])); return shoot(w, shots, i => save(shots.length > 1 ? n + '-' + (i + 1) : n, cv.toDataURL('image/png'))); }, n);
	console.log(n, JSON.stringify(r), Date.now() - t + ' ms'); }
await browser.close();
