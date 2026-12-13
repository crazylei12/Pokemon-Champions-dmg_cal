import assert from 'node:assert/strict';
import {createRequire} from 'node:module';
import {readFile} from 'node:fs/promises';
import path from 'node:path';
import test from 'node:test';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(scriptDir, '..', '..');
const require = createRequire(import.meta.url);

const {Generations} = require(path.join(
  repoRoot,
  'external',
  'smogon-damage-calc',
  'calc',
  'dist',
  'data'
));
const {getModifiedStat} = require(path.join(
  repoRoot,
  'external',
  'smogon-damage-calc',
  'calc',
  'dist',
  'mechanics',
  'util'
));

async function loadFixture() {
  return JSON.parse(await readFile(
    path.join(repoRoot, 'test', 'fixtures', 'saved-team.synthetic.json'),
    'utf8'
  ));
}

async function loadEngine() {
  const source = await readFile(
    path.join(repoRoot, 'android-app', 'app', 'src', 'main', 'assets', 'damage-engine.js'),
    'utf8'
  );
  const context = {window: {}, console};
  vm.runInNewContext(source, context, {filename: 'damage-engine.js'});
  return context.window.PokemonChampionsDamageEngine;
}

function exactDefenderProfile(build) {
  return {
    profileId: 'exact-defender',
    profileName: 'Synthetic exact defender',
    source: 'MANUAL_CURRENT',
    isSelected: true,
    includedInEnvelope: true,
    level: build.level,
    actualStats: build.actualStats,
    statPoints: build.statPoints,
    ability: build.ability,
    item: build.item,
  };
}

function ownOutputRequest(attacker, defender, moveId) {
  return {
    requestId: 'android-own-output-regression',
    calculationDirection: 'OWN_TO_OPPONENT',
    attackerSide: 'OWN',
    attacker,
    defenderSide: 'OPPONENT',
    defenderIdentity: {species: defender.species},
    defenderProfileSet: {
      defenderSpecies: defender.species,
      selectedProfileId: 'exact-defender',
      profiles: [exactDefenderProfile(defender)],
    },
    moveSelection: {mode: 'ONE_MOVE', moveId},
    battle: {battleType: 'SINGLE', weather: 'NONE', terrain: 'NONE'},
    calculationMode: 'EXACT',
  };
}

function opponentOutputRequest(attacker, defender, moveId, includePool = true) {
  const profile = {
    profileId: 'exact-attacker',
    profileName: 'Synthetic exact attacker',
    source: 'MANUAL_CURRENT',
    isSelected: true,
    level: attacker.level,
    actualStats: attacker.actualStats,
    statPoints: attacker.statPoints,
    ability: attacker.ability,
    item: attacker.item,
    moves: attacker.moves,
  };
  const request = {
    requestId: 'android-opponent-output-regression',
    calculationDirection: 'OPPONENT_TO_OWN',
    attackerSide: 'OPPONENT',
    attackerIdentity: {species: attacker.species},
    attackerProfileSet: {
      attackerSpecies: attacker.species,
      selectedProfileId: profile.profileId,
      profiles: [profile],
    },
    defenderSide: 'OWN',
    defender,
    moveSelection: {
      mode: 'ONE_MOVE',
      moveId,
      source: 'OPPONENT_LEGAL_MOVE_POOL',
      legalMovePoolVersion: 'synthetic-team-v1',
    },
    battle: {battleType: 'SINGLE', weather: 'NONE', terrain: 'NONE'},
    calculationMode: 'EXACT',
  };
  if (includePool) {
    request.attackerLegalMovePool = {
      species: attacker.species,
      rulesetVersion: 'synthetic-team-v1',
      learnableMoves: attacker.moves.map(entry => entry.move),
      source: 'USER_PATCH',
    };
  }
  return request;
}

function selectedDamageRange(engine, request) {
  const response = calculate(engine, request);
  const range = response.result.moveResults[0].selectedProfileRange;
  return [range.minDamage, range.maxDamage];
}

function calculate(engine, request) {
  const response = JSON.parse(engine.calculateDamage(JSON.stringify(request)));
  assert.equal(response.ok, true, JSON.stringify(response));
  return response;
}

function withOnlyMove(build, showdownId) {
  const copy = structuredClone(build);
  const canonical = showdownId.toLowerCase().replaceAll(/[^a-z0-9]+/g, '');
  copy.moves = [{
    move: {
      canonicalId: `move.${canonical}`,
      showdownId,
      displayName: showdownId,
    },
    source: 'OWN_BUILD',
  }];
  return copy;
}

function ability(showdownId) {
  return {
    canonicalId: `ability.${showdownId.toLowerCase().replaceAll(/[^a-z0-9]+/g, '')}`,
    showdownId,
    displayName: showdownId,
  };
}

function item(showdownId) {
  return {
    canonicalId: `item.${showdownId.toLowerCase().replaceAll(/[^a-z0-9]+/g, '')}`,
    showdownId,
    displayName: showdownId,
  };
}

for (const direction of ['OWN_TO_OPPONENT', 'OPPONENT_TO_OWN']) {
  for (const battleType of ['SINGLE', 'DOUBLE']) {
    test(`spread targets come from move data in ${battleType} ${direction}, ignoring retired overrides`, async () => {
      const engine = await loadEngine();
      const team = await loadFixture();
      for (const [name, expected] of [
        ['Dragon Claw', [39, 46]],
        ['Rock Slide', battleType === 'DOUBLE' ? [54, 64] : [72, 86]],
        ['Protect', [0, 0]],
      ]) {
        for (const [battleFlag, moveFlag] of [undefined, false, true].flatMap(
          battleFlag => [undefined, false, true].map(moveFlag => [battleFlag, moveFlag])
        )) {
          const attacker = withOnlyMove(team.pokemon[0], name);
          // Old bridge clients may still send the deleted fields. Neither may
          // turn a single-target move into a spread move (or vice versa).
          attacker.moves[0].isSpreadMoveOverride = moveFlag;
          const moveId = attacker.moves[0].move.canonicalId;
          const request = direction === 'OWN_TO_OPPONENT'
            ? ownOutputRequest(attacker, team.pokemon[1], moveId)
            : opponentOutputRequest(attacker, team.pokemon[1], moveId);
          request.battle.battleType = battleType;
          request.battle.isSpreadMove = battleFlag;
          assert.deepEqual(selectedDamageRange(engine, request), expected,
            `${name}, retired battle=${battleFlag}, move=${moveFlag}`);
        }
      }
    });
  }
}

test('damage follows DOUBLE to SINGLE to DOUBLE on the same request without stale spread state', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  for (const [name, expectedCycle] of [
    ['Dragon Claw', [[39, 46], [39, 46], [39, 46]]],
    ['Rock Slide', [[54, 64], [72, 86], [54, 64]]],
  ]) {
    const attacker = withOnlyMove(team.pokemon[0], name);
    const id = attacker.moves[0].move.canonicalId;
    for (const request of [
      ownOutputRequest(attacker, team.pokemon[1], id),
      opponentOutputRequest(attacker, team.pokemon[1], id),
    ]) {
      // Keep the same request and engine instance throughout the round trip.
      const actual = ['DOUBLE', 'SINGLE', 'DOUBLE'].map(battleType => {
        request.battle.battleType = battleType;
        return selectedDamageRange(engine, request);
      });
      assert.deepEqual(actual, expectedCycle, `${name} ${request.calculationDirection}`);
    }
  }
});

test('Fire Boost is independent of the current ability and preserves legacy Flash Fire activation', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = withOnlyMove(team.pokemon[0], 'Flamethrower');
  attacker.ability = ability('Flash Fire');
  attacker.abilityOn = false;
  const defender = structuredClone(team.pokemon[1]);
  defender.ability = ability('Illuminate');
  const request = ownOutputRequest(attacker, defender, 'move.flamethrower');
  const normal = selectedDamageRange(engine, request);
  request.attacker.abilityOn = true;
  const boosted = selectedDamageRange(engine, request);
  assert.ok(boosted[0] > normal[0]);
  for (const direction of ['OWN_TO_OPPONENT', 'OPPONENT_TO_OWN']) {
    const current = direction === 'OWN_TO_OPPONENT'
      ? request
      : opponentOutputRequest(attacker, defender, 'move.flamethrower');
    const build = direction === 'OWN_TO_OPPONENT' ? current.attacker : current.attackerProfileSet.profiles[0];
    build.ability = ability('Illuminate');
    build.abilityOn = true;
    assert.deepEqual(selectedDamageRange(engine, current), normal, 'unrelated abilityOn cannot activate Fire Boost');
    current.battle.attackerSideConditions = {fireBoost: true};
    assert.deepEqual(selectedDamageRange(engine, current), boosted, `${direction}: retained boost after ability change`);
    current.battle.attackerSideConditions.fireBoost = false;
    assert.deepEqual(selectedDamageRange(engine, current), normal, 'explicitly cleared boost must not remain');
  }
});

test('retained Fire Boost stacks with Solar Power after Mega evolution in sunlight', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = withOnlyMove(team.pokemon[0], 'Flamethrower');
  attacker.species = {entityType: 'species', canonicalId: 'species.houndoommega', showdownId: 'Houndoom-Mega'};
  delete attacker.actualStats;
  delete attacker.item;
  attacker.ability = ability('Solar Power');
  const defender = structuredClone(team.pokemon[1]);
  defender.ability = ability('Illuminate');
  const request = ownOutputRequest(attacker, defender, 'move.flamethrower');
  request.battle.weather = 'Sun';
  const normal = selectedDamageRange(engine, request);
  request.battle.attackerSideConditions = {fireBoost: true};
  const boosted = selectedDamageRange(engine, request);
  assert.ok(boosted[0] > normal[0] && boosted[1] > normal[1], `${normal} -> ${boosted}`);
  request.battle.attackerSideConditions.fireBoost = false;
  assert.deepEqual(selectedDamageRange(engine, request), normal);
});

test('generated Android asset exposes engine metadata', async () => {
  const engine = await loadEngine();
  assert.ok(engine);
  const info = JSON.parse(engine.getEngineInfo());
  assert.equal(
    info.version,
    'pokemon-champions-smogon-0.12.0-99d9953+champions-20261213'
  );
  assert.equal(info.generation, 'Champions');
  assert.equal(info.offline, true);
  assert.equal(info.mechanicsExtension.version, '1.0.2');
  assert.equal(info.mechanicsExtension.upstreamRevision, '99d995322262893cbf841b7e11b05c273ea2c807');
});

test('Champions stat drops use modern stat-stage rounding', () => {
  assert.equal(getModifiedStat(151, -1, Generations.get(0)), 100);
});

test('synthetic complete builds calculate fixed own-output damage', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const response = JSON.parse(engine.calculateDamage(
    JSON.stringify(ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough'))
  ));

  assert.equal(response.ok, true);
  assert.equal(response.result.calculationDirection, 'OWN_TO_OPPONENT');
  assert.equal(response.result.moveResults.length, 1);
  assert.equal(response.result.moveResults[0].moveId, 'move.playrough');
  assert.deepEqual(
    [
      response.result.moveResults[0].selectedProfileRange.minPercent,
      response.result.moveResults[0].selectedProfileRange.maxPercent,
    ],
    [19.9, 23.6]
  );
});

test('active field auras boost matching moves used by another Pokemon', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const fairyRequest = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  fairyRequest.battle.battleType = 'DOUBLE';
  const steelRequest = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.ironhead');
  steelRequest.battle.battleType = 'DOUBLE';
  const darkRequest = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.suckerpunch');
  darkRequest.battle.battleType = 'DOUBLE';

  assert.deepEqual(selectedDamageRange(engine, fairyRequest), [32, 38]);
  fairyRequest.battle.isFairyAura = true;
  assert.deepEqual(selectedDamageRange(engine, fairyRequest), [42, 51]);
  fairyRequest.battle.isAuraBreak = true;
  assert.deepEqual(selectedDamageRange(engine, fairyRequest), [24, 28]);

  assert.deepEqual(selectedDamageRange(engine, steelRequest), [29, 34]);
  steelRequest.battle.isFairyAura = true;
  assert.deepEqual(selectedDamageRange(engine, steelRequest), [29, 34]);

  assert.deepEqual(selectedDamageRange(engine, darkRequest), [68, 80]);
  darkRequest.battle.isDarkAura = true;
  assert.deepEqual(selectedDamageRange(engine, darkRequest), [90, 106]);
});

test('defending-side Friend Guard reduces damage from an opposing Pokemon', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const request = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  request.battle.battleType = 'DOUBLE';

  assert.deepEqual(selectedDamageRange(engine, request), [32, 38]);
  request.battle.defenderSideConditions = {friendGuard: true};
  assert.deepEqual(selectedDamageRange(engine, request), [24, 28]);
});

test('Battery, Power Spot, Steely Spirit, and Flower Gift apply from the active ally', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const physical = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  physical.battle.battleType = 'DOUBLE';

  physical.battle.attackerSideConditions = {battery: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [32, 38]);
  physical.battle.attackerSideConditions = {powerSpot: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [42, 49]);
  physical.battle.attackerSideConditions = {flowerGift: true};
  physical.battle.weather = 'Sun';
  assert.deepEqual(selectedDamageRange(engine, physical), [48, 57]);

  const special = ownOutputRequest(team.pokemon[1], team.pokemon[0], 'move.flashcannon');
  special.battle.battleType = 'DOUBLE';
  special.battle.attackerSideConditions = {battery: true};
  assert.deepEqual(selectedDamageRange(engine, special), [99, 117]);
  special.battle.attackerSideConditions = {powerSpot: true};
  assert.deepEqual(selectedDamageRange(engine, special), [99, 117]);
  special.battle.attackerSideConditions = {steelySpirit: true};
  assert.deepEqual(selectedDamageRange(engine, special), [114, 135]);

  const steelySpiritHolder = structuredClone(team.pokemon[1]);
  steelySpiritHolder.ability = ability('Steely Spirit');
  const holderAttack = ownOutputRequest(steelySpiritHolder, team.pokemon[0], 'move.flashcannon');
  assert.deepEqual(selectedDamageRange(engine, holderAttack), [114, 135]);

  special.battle.attackerSideConditions = {};
  special.battle.defenderSideConditions = {flowerGift: true};
  special.battle.weather = 'Sun';
  assert.deepEqual(selectedDamageRange(engine, special), [51, 61]);
});

test('all four Ruin abilities modify the correct active combat stat', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const physical = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  physical.battle.battleType = 'DOUBLE';
  physical.battle.ruinAbilities = {tabletsOfRuin: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [24, 28]);
  physical.battle.ruinAbilities = {swordOfRuin: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [42, 51]);

  const special = ownOutputRequest(team.pokemon[1], team.pokemon[0], 'move.flashcannon');
  special.battle.battleType = 'DOUBLE';
  special.battle.ruinAbilities = {vesselOfRuin: true};
  assert.deepEqual(selectedDamageRange(engine, special), [57, 68]);
  special.battle.ruinAbilities = {beadsOfRuin: true};
  assert.deepEqual(selectedDamageRange(engine, special), [101, 119]);

  const immuneAttacker = structuredClone(team.pokemon[0]);
  immuneAttacker.ability = ability('Tablets of Ruin');
  const immuneRequest = ownOutputRequest(immuneAttacker, team.pokemon[1], 'move.playrough');
  immuneRequest.battle.ruinAbilities = {tabletsOfRuin: true};
  assert.deepEqual(selectedDamageRange(engine, immuneRequest), [32, 38]);
});

test('Champions redirection changes the target and preserves Lightning Rod immunity', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = withOnlyMove(team.pokemon[0], 'Thunderbolt');
  const defender = structuredClone(team.pokemon[1]);
  const request = ownOutputRequest(attacker, defender, 'move.thunderbolt');
  request.battle.battleType = 'DOUBLE';

  assert.deepEqual(selectedDamageRange(engine, request), [26, 31]);
  request.battle.isElectricMoveRedirected = true;
  const redirected = calculate(engine, request);
  assert.deepEqual(
    [
      redirected.result.moveResults[0].selectedProfileRange.minDamage,
      redirected.result.moveResults[0].selectedProfileRange.maxDamage,
    ],
    [0, 0]
  );
  assert.ok(redirected.result.warnings.some(warning =>
    warning.code === 'MOVE_REDIRECTED_BY_ACTIVE_ABILITY'
  ));

  defender.ability = ability('Lightning Rod');
  const directTarget = ownOutputRequest(attacker, defender, 'move.thunderbolt');
  directTarget.battle.battleType = 'DOUBLE';
  assert.deepEqual(selectedDamageRange(engine, directTarget), [0, 0]);

  const waterAttacker = withOnlyMove(team.pokemon[0], 'Water Pulse');
  const water = ownOutputRequest(waterAttacker, team.pokemon[1], 'move.waterpulse');
  water.battle.battleType = 'DOUBLE';
  assert.deepEqual(selectedDamageRange(engine, water), [34, 42]);
  water.battle.isWaterMoveRedirected = true;
  assert.deepEqual(selectedDamageRange(engine, water), [0, 0]);

  const stormDrainTarget = structuredClone(team.pokemon[1]);
  stormDrainTarget.ability = ability('Storm Drain');
  const directWaterTarget = ownOutputRequest(waterAttacker, stormDrainTarget, 'move.waterpulse');
  directWaterTarget.battle.battleType = 'DOUBLE';
  assert.deepEqual(selectedDamageRange(engine, directWaterTarget), [0, 0]);

  const weatherBallAttacker = withOnlyMove(team.pokemon[0], 'Weather Ball');
  const weatherBall = ownOutputRequest(weatherBallAttacker, team.pokemon[1], 'move.weatherball');
  weatherBall.battle.battleType = 'DOUBLE';
  weatherBall.battle.weather = 'Rain';
  weatherBall.battle.isWaterMoveRedirected = true;
  assert.deepEqual(selectedDamageRange(engine, weatherBall), [0, 0]);
});

test('active Damp and priority protection stop the affected damaging move', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const priority = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.suckerpunch');
  priority.battle.battleType = 'DOUBLE';
  priority.battle.defenderSideConditions = {priorityProtection: true};
  assert.deepEqual(selectedDamageRange(engine, priority), [0, 0]);

  const galeWingsAttacker = withOnlyMove(team.pokemon[0], 'Brave Bird');
  galeWingsAttacker.ability = ability('Gale Wings');
  const galeWings = ownOutputRequest(galeWingsAttacker, team.pokemon[1], 'move.bravebird');
  galeWings.battle.defenderSideConditions = {priorityProtection: true};
  assert.deepEqual(selectedDamageRange(engine, galeWings), [0, 0]);

  const grassyGlideAttacker = withOnlyMove(team.pokemon[0], 'Grassy Glide');
  const grassyGlide = ownOutputRequest(grassyGlideAttacker, team.pokemon[1], 'move.grassyglide');
  grassyGlide.battle.terrain = 'Grassy';
  grassyGlide.battle.defenderSideConditions = {priorityProtection: true};
  assert.deepEqual(selectedDamageRange(engine, grassyGlide), [0, 0]);

  const explosionAttacker = withOnlyMove(team.pokemon[0], 'Explosion');
  const explosion = ownOutputRequest(explosionAttacker, team.pokemon[1], 'move.explosion');
  explosion.battle.isDamp = true;
  assert.deepEqual(selectedDamageRange(engine, explosion), [0, 0]);
});

test('weather and gas adapters retain partner Unnerve suppression', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = structuredClone(team.pokemon[1]);
  const defender = structuredClone(team.pokemon[0]);

  const weather = ownOutputRequest(attacker, defender, 'move.armorcannon');
  weather.battle.weather = 'Sun';
  assert.deepEqual(selectedDamageRange(engine, weather), [512, 606]);
  weather.battle.isWeatherSuppressed = true;
  assert.deepEqual(selectedDamageRange(engine, weather), [342, 404]);

  defender.item = item('Occa Berry');
  const berry = ownOutputRequest(attacker, defender, 'move.armorcannon');
  assert.deepEqual(selectedDamageRange(engine, berry), [171, 202]);
  berry.battle.attackerSideConditions = {unnerve: true};
  assert.deepEqual(selectedDamageRange(engine, berry), [342, 404]);

  const knockOffAttacker = withOnlyMove(team.pokemon[0], 'Knock Off');
  const knockOff = ownOutputRequest(knockOffAttacker, defender, 'move.knockoff');
  const heldBerryRange = selectedDamageRange(engine, knockOff);
  knockOff.battle.attackerSideConditions = {unnerve: true};
  assert.deepEqual(selectedDamageRange(engine, knockOff), heldBerryRange);

  defender.item = undefined;
  defender.ability = ability('Flash Fire');
  const gas = ownOutputRequest(attacker, defender, 'move.armorcannon');
  assert.deepEqual(selectedDamageRange(engine, gas), [0, 0]);
  gas.battle.isNeutralizingGas = true;
  assert.deepEqual(selectedDamageRange(engine, gas), [342, 404]);
  defender.item = item('Ability Shield');
  const shielded = ownOutputRequest(attacker, defender, 'move.armorcannon');
  shielded.battle.isNeutralizingGas = true;
  assert.deepEqual(selectedDamageRange(engine, shielded), [0, 0]);
});

test('all-move calculation keeps status moves as zero direct damage', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const request = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  request.moveSelection = {mode: 'ALL_ATTACKER_MOVES'};
  const response = JSON.parse(engine.calculateDamage(JSON.stringify(request)));

  assert.equal(response.ok, true);
  assert.equal(response.result.moveResults.length, 4);
  const protect = response.result.moveResults.find(move => move.moveId === 'move.protect');
  assert.ok(protect);
  assert.deepEqual(
    [protect.selectedProfileRange.minPercent, protect.selectedProfileRange.maxPercent],
    [0, 0]
  );
  assert.equal(protect.koSummary.text, 'No direct damage.');
});

test('type immunity returns zero direct damage without a KO assertion', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = structuredClone(team.pokemon[0]);
  const defender = structuredClone(team.pokemon[1]);
  attacker.moves = [{
    move: {
      canonicalId: 'move.shadowclaw',
      showdownId: 'Shadow Claw',
      displayName: 'Shadow Claw',
    },
    source: 'OWN_BUILD',
  }];
  defender.species = {
    canonicalId: 'species.maushold',
    showdownId: 'Maushold',
    displayName: 'Maushold',
  };
  const response = JSON.parse(engine.calculateDamage(
    JSON.stringify(ownOutputRequest(attacker, defender, 'move.shadowclaw'))
  ));

  assert.equal(response.ok, true, JSON.stringify(response));
  assert.deepEqual(
    [
      response.result.moveResults[0].selectedProfileRange.minDamage,
      response.result.moveResults[0].selectedProfileRange.maxDamage,
    ],
    [0, 0]
  );
  assert.equal(response.result.moveResults[0].koSummary.text, 'No direct damage.');
});

test('synthetic complete builds calculate fixed opponent-to-own damage', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const response = JSON.parse(engine.calculateDamage(
    JSON.stringify(opponentOutputRequest(team.pokemon[1], team.pokemon[0], 'move.flashcannon'))
  ));

  assert.equal(response.ok, true);
  assert.equal(response.result.calculationDirection, 'OPPONENT_TO_OWN');
  assert.equal(response.result.moveResults.length, 1);
  assert.equal(response.result.moveResults[0].moveId, 'move.flashcannon');
  assert.deepEqual(
    [
      response.result.moveResults[0].selectedProfileRange.minPercent,
      response.result.moveResults[0].selectedProfileRange.maxPercent,
    ],
    [48.4, 57.3]
  );
});

test('opponent calculations preserve legal-move warnings', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const missingPool = JSON.parse(engine.calculateDamage(
    JSON.stringify(opponentOutputRequest(team.pokemon[1], team.pokemon[0], 'move.flashcannon', false))
  ));
  assert.ok(missingPool.result.warnings.some(warning => warning.code === 'LEGAL_MOVE_POOL_MISSING'));

  const missingMoveRequest = opponentOutputRequest(
    team.pokemon[1],
    team.pokemon[0],
    'move.flashcannon'
  );
  missingMoveRequest.moveSelection = {mode: 'ONE_MOVE'};
  const missingMove = JSON.parse(engine.calculateDamage(JSON.stringify(missingMoveRequest)));
  assert.ok(missingMove.result.warnings.some(warning => warning.code === 'NO_OPPONENT_MOVE_SELECTED'));
});

// These controls catch applying a field modifier to the wrong side/category,
// stale sun after suppression, and double application on repeated requests.
test('extension ally controls respect side, type, effective sun and independent stacking', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const physical = ownOutputRequest(team.pokemon[0], team.pokemon[1], 'move.playrough');
  physical.battle.battleType = 'DOUBLE';
  for (const condition of ['battery', 'powerSpot', 'steelySpirit', 'flowerGift']) {
    physical.battle.defenderSideConditions = {[condition]: true};
    assert.deepEqual(selectedDamageRange(engine, physical), [32, 38], condition + ' wrong side');
  }
  physical.battle.defenderSideConditions = {};
  physical.battle.attackerSideConditions = {steelySpirit: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [32, 38]);
  physical.battle.attackerSideConditions = {flowerGift: true};
  assert.deepEqual(selectedDamageRange(engine, physical), [32, 38], 'no sun');
  physical.battle.weather = 'Sun';
  physical.battle.isWeatherSuppressed = true;
  assert.deepEqual(selectedDamageRange(engine, physical), [32, 38], 'suppressed sun');
  physical.battle.isWeatherSuppressed = false;
  assert.deepEqual(selectedDamageRange(engine, physical), [48, 57]);
  const special = ownOutputRequest(team.pokemon[1], team.pokemon[0], 'move.flashcannon');
  const baseline = selectedDamageRange(engine, special);
  special.battle.attackerSideConditions = {flowerGift: true};
  special.battle.weather = 'Sun';
  assert.deepEqual(selectedDamageRange(engine, special), baseline, 'Flower Gift does not boost special attack');
  special.battle.attackerSideConditions = {battery: true, powerSpot: true};
  const stacked = selectedDamageRange(engine, special);
  assert.ok(stacked[0] > 99 && stacked[1] > 117, 'both independent BP modifiers apply');
  assert.deepEqual(selectedDamageRange(engine, special), stacked, 'no mutation or cumulative boosts');
});

test('Ruin holder exemptions and nonmatching categories do not change damage', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  for (const [condition, holder, physical, affectedSide] of [
    ['tabletsOfRuin', 'Tablets of Ruin', true, 'attacker'],
    ['swordOfRuin', 'Sword of Ruin', true, 'defender'],
    ['vesselOfRuin', 'Vessel of Ruin', false, 'attacker'],
    ['beadsOfRuin', 'Beads of Ruin', false, 'defender'],
  ]) {
    const attacker = structuredClone(team.pokemon[physical ? 0 : 1]);
    const defender = structuredClone(team.pokemon[physical ? 1 : 0]);
    (affectedSide === 'attacker' ? attacker : defender).ability = ability(holder);
    const request = ownOutputRequest(attacker, defender, physical ? 'move.playrough' : 'move.flashcannon');
    const baseline = selectedDamageRange(engine, request);
    request.battle.ruinAbilities = {[condition]: true};
    assert.deepEqual(selectedDamageRange(engine, request), baseline, condition + ' matching holder immune');
    const other = ownOutputRequest(team.pokemon[physical ? 1 : 0], team.pokemon[physical ? 0 : 1], physical ? 'move.flashcannon' : 'move.playrough');
    const otherBase = selectedDamageRange(engine, other);
    other.battle.ruinAbilities = {[condition]: true};
    assert.deepEqual(selectedDamageRange(engine, other), otherBase, condition + ' wrong category');
  }
});

test('partner Unnerve leaves held-item effects and Magic Room intact', async () => {
  const engine = await loadEngine();
  const team = await loadFixture();
  const attacker = structuredClone(team.pokemon[1]);
  const defender = structuredClone(team.pokemon[0]);
  defender.item = item('Occa Berry');
  const request = ownOutputRequest(attacker, defender, 'move.armorcannon');
  request.battle.attackerSideConditions = {unnerve: true};
  assert.deepEqual(selectedDamageRange(engine, request), [342, 404]);
  request.battle.isMagicRoom = true;
  assert.deepEqual(selectedDamageRange(engine, request), [342, 404]);
  request.battle.attackerSideConditions = {};
  assert.deepEqual(selectedDamageRange(engine, request), [342, 404]);
  delete request.battle.isMagicRoom;
  assert.deepEqual(selectedDamageRange(engine, request), [171, 202], 'no persistent berry mutation');
});
