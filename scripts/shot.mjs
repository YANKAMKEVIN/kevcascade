// Convertit /tmp/lab/*.svg en planche PNG pour contrôle visuel.
import { chromium } from 'playwright';
import { readdirSync, readFileSync } from 'node:fs';
const ids = process.argv.slice(2);
const files = readdirSync('/tmp/lab').filter(f => f.endsWith('.svg') && (ids.length===0 || ids.includes(f.replace('.svg',''))));
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 260 * Math.min(files.length,6), height: 460 * Math.ceil(files.length/6) } });
const html = `<body style="margin:0;display:flex;flex-wrap:wrap;background:#000">${files.map(f=>`<div style="width:260px;color:#fff;font:12px sans-serif">${f}<div style="width:250px">${readFileSync('/tmp/lab/'+f,'utf8').replace(/width="\d+" height="\d+"/,'width="250" height="400"')}</div></div>`).join('')}</body>`;
await p.setContent(html); await p.screenshot({ path: '/tmp/lab/sheet.png', fullPage: true }); await b.close();
