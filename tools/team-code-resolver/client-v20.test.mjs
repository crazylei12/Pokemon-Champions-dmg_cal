import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import {entityMapMetadata, resolveSpecies, resolveAbility, resolveItem} from './entity-map.mjs';

test('verified v20 mappings cover new game identities without changing legacy meanings', () => {
  assert.equal(entityMapMetadata.masterDataVersion, 20);
  assert.equal(entityMapMetadata.speciesForms, 428);
  assert.equal(resolveSpecies(658, 1), 'Greninja-Bond');
  for (const [form, name] of [[0, 'Tatsugiri'], [1, 'Tatsugiri-Droopy'], [2, 'Tatsugiri-Stretchy'],
    [3, 'Tatsugiri-Curly-Mega'], [4, 'Tatsugiri-Droopy-Mega'], [5, 'Tatsugiri-Stretchy-Mega']]) {
    assert.equal(resolveSpecies(978, form), name);
  }
  assert.equal(resolveAbility(320), 'Special Order');
  assert.equal(resolveItem(640), 'Assault Vest');
  assert.equal(resolveItem(2567), 'Heatranite');
  assert.equal(resolveItem(2649), 'Tatsugirinite');
});

test('v20 selection uses the exact client learnsets instead of provisional upstream additions', async () => {
  const {officialMoves, clientMoveIds} = await import('../champions-data.mjs');
  const {selectableMoveIds, currentUpdate} = await import('../champions-current-data.mjs');
  assert.equal(officialMoves.masterDataVersion, 20);
  assert.equal(officialMoves.entries.length, 522);
  assert.equal(officialMoves.forms.length, 428);
  assert.equal(officialMoves.entries.find(row => row.number === 85).clientPP, 16);
  assert.equal(currentUpdate.clientMappingVerified, true);
  assert.equal(currentUpdate.pendingMasterDataVersion, null);
  for (const row of officialMoves.forms) assert.deepEqual(selectableMoveIds(row.showdownId).sort(), clientMoveIds(row.showdownId).sort());
  const previous = JSON.parse(fs.readFileSync(new URL('./data/champions-entity-map.v18.json', import.meta.url)));
  const current = JSON.parse(fs.readFileSync(new URL('./data/champions-entity-map.v20.json', import.meta.url)));
  for (const kind of ['species', 'moves', 'abilities', 'items']) {
    for (const [id, name] of Object.entries(previous[kind])) assert.equal(current[kind][id], name, `${kind}:${id}`);
  }
});
