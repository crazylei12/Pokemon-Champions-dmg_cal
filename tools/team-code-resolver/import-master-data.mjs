import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { championsDex as Dex } from "../champions-data.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../..");
const input = process.argv[2];
if (!input) throw new Error("Usage: node import-master-data.mjs <decrypted-master-data-directory>");
const read = name => JSON.parse(fs.readFileSync(path.join(input, name), "utf8"));
const meta = read("MdListMeta");
if (meta.ver !== 20) throw new Error("This importer has been verified against Master Data v20 only");
const provenancePath = path.join(root, "tools/team-code-resolver/data/champions-master-data.v20.provenance.json");
const verified = JSON.parse(fs.readFileSync(provenancePath, "utf8"));
for (const [name, expected] of Object.entries(verified.sha256)) {
  const actual = crypto.createHash("sha256").update(fs.readFileSync(path.join(input, name))).digest("hex");
  if (actual !== expected) throw new Error(`Unreviewed v20 client source: ${name}`);
}
const forms = JSON.parse(fs.readFileSync(path.join(root, "tools/team-code-resolver/data/champions-species-forms.v20.json")));
const localization = JSON.parse(fs.readFileSync(path.join(root, "src/data/localization/zh-Hans.json")));
function numeric(kind, table, dex) {
  const rows = read(`${table}.json`);
  const official = new Set(rows.map(row => Number(row.id)));
  const result = {};
  for (const entry of localization.filter(entry => entry.entityType === kind)) {
    const entity = dex.get(entry.showdownId);
    if (kind === "move" && entity.id === "nomove") continue;
    if (!entity.exists || !official.has(entity.num)) throw new Error(`Missing official ${kind}: ${entry.showdownId}`);
    if (result[entity.num] && result[entity.num] !== entry.showdownId) throw new Error(`Duplicate ${kind} ID ${entity.num}`);
    result[entity.num] = entry.showdownId;
  }
  if (kind === "move") {
    const missing = rows.filter(row => row.available === '1' && !result[Number(row.id)]);
    if (missing.length) throw new Error(`Client moves missing from application catalog: ${missing.map(row => row.id).join(', ')}`);
  }
  const assigned = kind === 'ability' ? new Set(read('personal.json').flatMap(row => [row.toku0, row.toku1, row.toku2]).map(Number)) : null;
  const required = kind === 'item' ? rows : kind === 'ability' ? rows.filter(row => assigned.has(Number(row.id))) : [];
  const missing = required.filter(row => !result[Number(row.id)]);
  if (missing.length) throw new Error(`Client ${kind} missing from application catalog: ${missing.map(row => row.id).join(', ')}`);
  return result;
}
const previous = JSON.parse(fs.readFileSync(path.join(root, "tools/team-code-resolver/data/champions-entity-map.v18.json")));
const corrections = JSON.parse(fs.readFileSync(path.join(root, "tools/team-code-resolver/data/champions-form-corrections.v20.json")));
const asset = {
  schemaVersion: 1, masterDataVersion: 20,
  species: Object.fromEntries(forms.entries.map(row => [`${row.pokemonNumber}:${row.formNumber}`, row.speciesId])),
  moves: numeric("move", "waza", Dex.moves),
  abilities: numeric("ability", "tokusei", Dex.abilities),
  items: numeric("item", "item", Dex.items),
  natures: previous.natures,
};
const natureFields = {atk: 'atk', def: 'def', agi: 'spe', spatk: 'spa', spdef: 'spd'};
for (const row of read('seikaku.json')) {
  const nature = Dex.natures.get(asset.natures[Number(row.id)]);
  if (!nature.exists) throw new Error(`Unknown client nature ${row.id}`);
  for (const [field, stat] of Object.entries(natureFields)) {
    const modifier = nature.plus === nature.minus ? 0 : nature.plus === stat ? 1 : nature.minus === stat ? -1 : 0;
    if (modifier !== Number(row[field])) throw new Error(`Client nature modifier mismatch: ${row.id} ${field}`);
  }
}
const typeIds = read('type.json').map(row => Number(row.id)).sort((a, b) => a - b);
if (typeIds.length !== 18 || typeIds.some((id, index) => id !== index)) throw new Error('Unexpected client battle type IDs');
for (const kind of ["species", "moves", "abilities", "items"]) {
  for (const [number, name] of Object.entries(previous[kind])) {
    const correction = kind === 'species' && corrections.entries[number];
    if (asset[kind][number] !== name && !(correction?.before === name && correction.after === asset[kind][number])) {
      throw new Error(`Unexpected existing ${kind} mapping change: ${number}`);
    }
  }
}
const hashes = Object.fromEntries(["MdListMeta", "personal.json", "waza.json", "tokusei.json", "item.json", "waza_learn.json", "seikaku.json", "type.json"].map(name =>
  [name, crypto.createHash("sha256").update(fs.readFileSync(path.join(input, name))).digest("hex")],
));
const out = path.join(root, "tools/team-code-resolver/data");
fs.writeFileSync(path.join(out, "champions-entity-map.v20.json"), `${JSON.stringify(asset)}\n`);
fs.writeFileSync(path.join(out, "champions-master-data.v20.provenance.json"), `${JSON.stringify({
  masterDataVersion: 20, clientVersion: "1.3.0", clientVersionCode: 4101, capturedOn: "2026-12-02", sha256: hashes,
  coverage: {
    ...Object.fromEntries(["species", "moves", "abilities", "items"].map(kind => [kind, Object.keys(asset[kind]).length])),
    availableMoves: read('waza.json').filter(row => row.available === '1').length,
    learnsetForms: read('waza_learn.json').length,
    assignedAbilities: new Set(read('personal.json').flatMap(row => [row.toku0, row.toku1, row.toku2]).map(Number)).size,
    natures: read('seikaku.json').length, battleTypes: read('type.json').length,
  },
  scope: "All official form rows and available moves; compatible historical numeric IDs retained. Unknown IDs are rejected.",
  onlineLookupVerified: false,
}, null, 2)}\n`);
console.log("Imported v20", Object.fromEntries(["species", "moves", "abilities", "items"].map(kind => [kind, Object.keys(asset[kind]).length])));
