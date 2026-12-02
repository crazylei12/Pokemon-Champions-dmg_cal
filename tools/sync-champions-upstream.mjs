// Named metadata only. This generator never writes client numeric ID maps.
import fs from 'node:fs';
import vm from 'node:vm';
import {execFileSync} from 'node:child_process';
import {createRequire} from 'node:module';
import {transformSync} from 'esbuild';

const require = createRequire(import.meta.url);
const snapshot = require('../src/data/damage/champions-showdown-snapshot.json');
const client = require('../src/data/damage/champions-roster.v20.json');
const checkout = process.argv[2];
if (!checkout) throw new Error('Pass the reviewed Showdown checkout.');
const baselineRevision = '3ab832905b012da47c355009e141b1660fa36808';
const git = (...args) => execFileSync('git', args, {cwd: checkout, encoding: 'utf8', maxBuffer: 30e6});
if (git('rev-parse', 'HEAD').trim() !== snapshot.revision || git('status', '--porcelain').trim()) throw new Error('Snapshot/source mismatch or dirty source.');
const read = (revision, file, key) => {
  const context = {module: {exports: {}}};
  vm.runInNewContext(transformSync(git('show', `${revision}:data/${file}.ts`), {loader: 'ts', format: 'cjs'}).code, context);
  return JSON.parse(JSON.stringify(context.module.exports[key]));
};
const before = read(baselineRevision, 'mods/champions/formats-data', 'FormatsData');
const oldLearnsets = read(baselineRevision, 'mods/champions/learnsets', 'Learnsets');
const newLearnsets = read(snapshot.revision, 'mods/champions/learnsets', 'Learnsets');
const dex = snapshot.mod.Pokedex;
const previouslyLegal = new Set(Object.keys(before).filter(id => !before[id].isNonstandard && before[id].tier !== 'Illegal'));
const newIds = snapshot.legalSpecies.filter(id => !previouslyLegal.has(id));
const resolveLearnset = (id, seen = new Set()) => {
  if (seen.has(id)) throw new Error(`Cyclic upstream learnset: ${id}`);
  seen.add(id);
  if (newLearnsets[id]?.learnset) return Object.keys(newLearnsets[id].learnset);
  const parent = dex[id]?.baseSpecies?.toLowerCase().replace(/[^a-z0-9]/g, '');
  if (!parent || parent === id) throw new Error(`Missing upstream learnset: ${id}`);
  return resolveLearnset(parent, seen);
};
const species = newIds.map(id => {
  const row = dex[id];
  return {showdownId: row.name, types: row.types, baseStats: row.baseStats, weightkg: row.weightkg,
    abilities: [...new Set(Object.values(row.abilities))], moves: resolveLearnset(id).sort()};
});
const learnsetChanges = {};
for (const id of snapshot.legalSpecies) {
  if (!previouslyLegal.has(id) || !newLearnsets[id]?.learnset) continue;
  const old = Object.keys(oldLearnsets[id]?.learnset || {});
  const current = Object.keys(newLearnsets[id].learnset);
  const added = current.filter(move => !old.includes(move)).sort();
  const removed = old.filter(move => !current.includes(move)).sort();
  if (added.length || removed.length) learnsetChanges[id] = {added, removed};
}
const output = {schemaVersion: 1, source: snapshot.source, revision: snapshot.revision,
  dataDate: snapshot.dataDate, baselineRevision, verifiedClientMasterDataVersion: client.masterDataVersion,
  pendingMasterDataVersion: null, clientMappingVerified: true,
  policy: 'Reviewed upstream change audit; current selection and numeric identity use the verified v20 client catalogs without provisional learnset deltas.',
  species, learnsetChanges};
for (const [key, file] of [['items', 'items'], ['moves', 'moves']]) {
  const tableKey = key === 'items' ? 'Items' : 'Moves';
  const base = read(snapshot.revision, file, tableKey);
  const oldMod = read(baselineRevision, `mods/champions/${file}`, tableKey);
  const newMod = read(snapshot.revision, `mods/champions/${file}`, tableKey);
  const verifiedNames = key === 'items' ? new Set(require('../src/data/damage/champions-items.v18.json').entries.map(row => row.showdownId)) : null;
  output[key] = Object.keys(base).filter(id => (verifiedNames ? !verifiedNames.has(base[id].name) : oldMod[id]?.isNonstandard) &&
    !(Object.hasOwn(newMod[id] || {}, 'isNonstandard') ? newMod[id].isNonstandard : base[id].isNonstandard))
    .map(id => base[id].name).sort();
}
fs.writeFileSync(new URL('../src/data/damage/champions-upstream-update.json', import.meta.url), `${JSON.stringify(output, null, 2)}\n`);
console.log(`Synchronized ${species.length} named forms and ${Object.keys(learnsetChanges).length} learnset deltas; client numeric maps unchanged.`);
