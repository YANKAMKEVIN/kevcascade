import { mkdirSync, writeFileSync } from 'node:fs';
import { buildFixtures, serialize } from './fixtures';

const dir = new URL('../spec/', import.meta.url);
mkdirSync(dir, { recursive: true });
for (const [name, data] of Object.entries(buildFixtures())) {
  writeFileSync(new URL(`${name}.json`, dir), serialize(data));
  process.stdout.write(`natif/spec/${name}.json\n`);
}
