import {createRequire} from 'node:module';
import {championsDex, snapshot, officialRoster, clientSpeciesData, clientMoveIds} from './champions-data.mjs';

const require = createRequire(import.meta.url);
export const currentUpdate = require('../src/data/damage/champions-upstream-update.json');
if (currentUpdate.revision !== snapshot.revision) throw new Error('Current named catalog and Showdown snapshot revisions differ.');
if (currentUpdate.verifiedClientMasterDataVersion !== officialRoster.masterDataVersion) throw new Error('Current catalog and verified client versions differ.');
const normalize = name => name.toLowerCase().replace(/[^a-z0-9]/g, '');
const addedSpecies = new Map(currentUpdate.species.map(row => [normalize(row.showdownId), row]));
export const selectableSpeciesNames = [...new Set([...officialRoster.forms.map(row => row.showdownId), ...currentUpdate.species.map(row => row.showdownId)])];

export function selectableSpeciesData(name) {
  if (currentUpdate.clientMappingVerified) return clientSpeciesData(name);
  const added = addedSpecies.get(normalize(name));
  return added ? {...added, defaultAbility: added.abilities[0]} : clientSpeciesData(name);
}

export function selectableMoveIds(name) {
  if (currentUpdate.clientMappingVerified) return [...clientMoveIds(name)].sort();
  const id = normalize(name);
  const added = addedSpecies.get(id);
  const moves = new Set(added ? added.moves : clientMoveIds(name));
  const family = normalize(championsDex.species.get(name).baseSpecies || name);
  for (const key of new Set([id, family])) {
    const delta = currentUpdate.learnsetChanges[key];
    for (const move of delta?.removed || []) moves.delete(move);
    for (const move of delta?.added || []) moves.add(move);
  }
  if (!moves.size) throw new Error(`Missing selectable learnset: ${name}`);
  return [...moves].sort();
}
