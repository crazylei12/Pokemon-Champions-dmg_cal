import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import vm from 'node:vm';
import {loadCatalogCoverageInputs, validateCatalogCoverage} from './validate-champions-catalogs.mjs';

const read = file => JSON.parse(fs.readFileSync(new URL(`../../${file}`, import.meta.url), 'utf8'));

test('December data uses the reviewed Showdown revision and updated package baseline', () => {
  const snapshot = read('src/data/damage/champions-showdown-snapshot.json');
  assert.equal(snapshot.dataDate, '2026-12-10');
  assert.equal(snapshot.basePackages, '0.11.2');
  assert.equal(snapshot.revision, '24c80eefdadc02bbcac1d3a3e69c9f89dad244f7');
});

test('December refresh replaces both Porygon-Z fallback images with Champions sprites', () => {
  const catalog = read('src/data/pokemon-icons/catalog.pokeapi-composite.json');
  const coverage = read('src/data/pokemon-icons/coverage.pokeapi-composite.json');
  const row = catalog.entries.find(x => x.showdownId === 'Porygon-Z');
  assert.equal(row.icon.sourceId, 'wiki52poke-champions-sprites');
  assert.match(row.icon.remoteUrl, /Champions_0474_Sprite\.png$/);
  assert.equal(row.iconVariants[0].sourceId, 'wiki52poke-champions-shiny-sprites');
  assert.match(row.iconVariants[0].remoteUrl, /Champions_0474_s_Sprite\.png$/);
  assert.match(row.icon.localPath, /wiki52poke-champions-sprites\/Champions_0474_Sprite\.png$/);
  assert.match(row.iconVariants[0].localPath, /wiki52poke-champions-shiny-sprites\/Champions_0474_s_Sprite\.png$/);
  assert.equal(coverage.fallbackUsed.some(x => x.showdownId === 'Porygon-Z'), false);
});

test('December refresh exports the reviewed upstream recommendation set', () => {
  const presets = read('src/data/damage/champions-presets.json');
  assert.equal(presets.profileCount, 453);
  assert.equal(presets.upstreamUpdate.revision, '24c80eefdadc02bbcac1d3a3e69c9f89dad244f7');
  assert.equal(presets.learnsetClientCatalog.masterDataVersion, 20);
  assert.equal(presets.learnsetClientCatalog.forms, 428);
});

test('new identities use verified v20 client numeric mappings', async () => {
  const {selectableSpeciesData, selectableMoveIds, currentUpdate} = await import('../champions-current-data.mjs');
  assert.equal(currentUpdate.pendingMasterDataVersion, null);
  assert.equal(currentUpdate.clientMappingVerified, true);
  assert.equal(currentUpdate.items.length, 12);
  assert.equal(currentUpdate.moves.length, 10);
  for (const name of ['Tatsugiri-Curly-Mega', 'Tatsugiri-Droopy-Mega', 'Tatsugiri-Stretchy-Mega']) {
    const data = selectableSpeciesData(name);
    assert.deepEqual(data.baseStats, {hp: 68, atk: 65, def: 90, spa: 135, spd: 125, spe: 92});
    assert.deepEqual(data.abilities, ['Special Order']);
    assert.ok(selectableMoveIds(name).includes('muddywater'));
  }
  assert.deepEqual(selectableSpeciesData('Heatran-Mega').abilities, ['Water Compaction']);
  assert.ok(selectableMoveIds('Emboar').includes('slackoff'));
  assert.ok(selectableMoveIds('Hydreigon').includes('roost'));
  assert.ok(selectableMoveIds('Umbreon').includes('wonderroom'));
  const numeric = read('tools/team-code-resolver/data/champions-entity-map.v20.json');
  assert.equal(numeric.masterDataVersion, 20);
  assert.equal(numeric.abilities[320], 'Special Order');
  assert.equal(numeric.species['978:0'], 'Tatsugiri');
  const {championsDex} = await import('../champions-data.mjs');
  for (const name of ['Assault Vest', 'Choice Band', 'Choice Specs', 'Flame Orb', 'Toxic Orb', 'Mirror Herb', 'Weakness Policy', 'Adrenaline Orb', 'Heatranite', 'Tatsugirinite', 'Latiasite', 'Latiosite']) {
    assert.equal(championsDex.items.get(name).isNonstandard, null, name);
  }
  for (const name of ['Conversion', 'Conversion 2', 'Crush Grip', 'Doodle', 'Dragon Energy', 'Luster Purge', 'Magma Storm', 'Mist Ball', 'Order Up', 'Thunder Cage']) {
    assert.equal(championsDex.moves.get(name).isNonstandard, null, name);
  }
});

test('December entities reach packaged selection, Chinese labels and engine definitions', async () => {
  const {currentUpdate} = await import('../champions-current-data.mjs');
  const presets = read('src/data/damage/champions-presets.json');
  const labels = read('src/data/localization/zh-Hans.json');
  for (const row of currentUpdate.species) {
    const form = presets.speciesForms.find(x => x.species.showdownId === row.showdownId);
    assert.ok(form, row.showdownId);
    assert.deepEqual(form.baseStats, row.baseStats);
    assert.deepEqual(form.abilities.map(x => x.showdownId), row.abilities);
    assert.ok(labels.some(x => x.entityType === 'species' && x.showdownId === row.showdownId));
  }
  assert.equal(presets.moveMetadata.rockslide.accuracy, 95);
  assert.equal(presets.moveMetadata.steelwing.accuracy, 100);
  assert.equal(presets.upstreamUpdate.clientMappingVerified, true);
});

test('Mega Z catalog entries do not silently reuse ordinary-form sprites', () => {
  const catalog = read('src/data/pokemon-icons/catalog.pokeapi-composite.json');
  for (const name of ['Absol-Mega-Z', 'Lucario-Mega-Z', 'Garchomp-Mega-Z']) {
    const row = catalog.entries.find(x => x.showdownId === name);
    assert.match(row.icon.remotePath, /MZ_Sprite\.png$/);
    assert.match(row.iconVariants[0].remotePath, /MZ_s_Sprite\.png$/);
  }
});

test('upstream coverage rejects incorrect new stats and unverified client claims', () => {
  const input = loadCatalogCoverageInputs();
  const changed = structuredClone(input.currentUpdate);
  changed.species.find(x => x.showdownId === 'Heatran-Mega').baseStats.spa = 1;
  assert.throws(() => validateCatalogCoverage({...input, currentUpdate: changed}), /Wrong upstream stats: Heatran-Mega/);
  assert.throws(() => validateCatalogCoverage({...input, currentUpdate: {...input.currentUpdate, clientMappingVerified: false}}), /Unverified upstream data mislabeled/);
});

test('packaged new species calculate and Special Order stacks one entry boost on supplied stages', async () => {
  const {currentUpdate} = await import('../champions-current-data.mjs');
  const context = {window: {}, console};
  vm.runInNewContext(fs.readFileSync(new URL('../../android-app/app/src/main/assets/damage-engine.js', import.meta.url), 'utf8'), context);
  const ref = (entityType, showdownId) => ({entityType, showdownId, canonicalId: `${entityType}.${showdownId.toLowerCase().replace(/[^a-z0-9]/g, '')}`});
  const calculate = (name, ability, stage = 0) => {
    const response = JSON.parse(context.window.PokemonChampionsDamageEngine.calculateDamage(JSON.stringify({
      attacker: {species: ref('species', name), ability: ref('ability', ability), level: 50, statStages: {spa: stage}, moves: [{move: ref('move', 'Dragon Pulse'), source: 'OWN_BUILD'}]},
      defenderIdentity: {species: ref('species', 'Snorlax')},
      defenderProfileSet: {selectedProfileId: 'exact', profiles: [{profileId: 'exact', profileName: 'Exact', source: 'MANUAL_CURRENT', isSelected: true, includedInEnvelope: true, level: 50}]},
      calculationDirection: 'OWN_TO_OPPONENT', moveSelection: {mode: 'ONE_MOVE', moveId: 'move.dragonpulse'},
      battle: {battleType: 'SINGLE', weather: 'NONE', terrain: 'NONE'}, calculationMode: 'EXACT',
    })));
    assert.equal(response.ok, true, `${name}: ${JSON.stringify(response)}`);
    return response.result.moveResults[0].selectedProfileRange.maxDamage;
  };
  for (const row of currentUpdate.species) assert.ok(calculate(row.showdownId, row.abilities[0]) > 0);
  const boosted = calculate('Tatsugiri-Curly-Mega', 'Special Order', 1);
  assert.ok(boosted > calculate('Tatsugiri-Curly-Mega', 'Special Order', 0));
  assert.equal(boosted, calculate('Tatsugiri-Curly-Mega', 'Illuminate', 2));
  assert.equal(calculate('Tatsugiri-Curly-Mega', 'Special Order', 6), calculate('Tatsugiri-Curly-Mega', 'Illuminate', 6));
});
