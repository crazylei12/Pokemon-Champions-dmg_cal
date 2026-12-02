import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
import {readFileSync} from 'node:fs';
import {createRequire} from 'node:module';
import {fileURLToPath} from 'node:url';
import test from 'node:test';
import vm from 'node:vm';
const require = createRequire(import.meta.url);
const root = new URL('../../', import.meta.url);
const calcDir = new URL('external/smogon-damage-calc/', root);
const {calculate, Pokemon, Move, Field, Generations} = require(fileURLToPath(new URL('calc/dist', calcDir)));
const revision = 'a47b552c30c132c692c57e848691ffebaf17639b';
test('damage kernel is pinned to the selected latest upstream without mechanism patches', () => {
  assert.equal(execFileSync('git', ['rev-parse', 'HEAD'], {cwd: calcDir, encoding: 'utf8'}).trim(), revision);
  assert.equal(execFileSync('git', ['status', '--porcelain'], {cwd: calcDir, encoding: 'utf8'}).trim(), '');
  const build = readFileSync(new URL('tools/android/build-damage-engine.mjs', root), 'utf8');
  assert.doesNotMatch(build, /smogonChampionsFieldAbilityPatchPlugin|smogon-champions-field-ability-patch/);
});
const context = {window: {}, console};
vm.runInNewContext(readFileSync(new URL('android-app/app/src/main/assets/damage-engine.js', root), 'utf8'), context);
const ref = (entityType, showdownId) => ({entityType, canonicalId: entityType + '.' + showdownId.toLowerCase().replace(/[^a-z0-9]/g, ''), showdownId});
for (const [name, moveName, attackerAbility, defenderAbility, field] of [
  ['ordinary damage', 'Thunderbolt', 'Static', 'Illuminate', {}],
  ['Punk Rock attack', 'Hyper Voice', 'Punk Rock', 'Illuminate', {}],
  ['Punk Rock defense', 'Hyper Voice', 'Static', 'Punk Rock', {}],
  ['Steely Spirit holder', 'Iron Tail', 'Steely Spirit', 'Illuminate', {}],
  ['ally Battery', 'Thunderbolt', 'Static', 'Illuminate', {attackerSide: {isBattery: true}}],
  ['ally Power Spot', 'Thunderbolt', 'Static', 'Illuminate', {attackerSide: {isPowerSpot: true}}],
  ['Ruin field', 'Thunderbolt', 'Static', 'Illuminate', {isBeadsOfRuin: true}],
  ['Aura Break field', 'Dazzling Gleam', 'Static', 'Illuminate', {isFairyAura: true, isAuraBreak: true}],
  ['ally Steely Spirit', 'Iron Tail', 'Static', 'Illuminate', {attackerSide: {isSteelySpirit: true}}],
  ['ally Flower Gift', 'Iron Tail', 'Static', 'Illuminate', {weather: 'Sun', attackerSide: {isFlowerGift: true}}],
  ['ally Unnerve', 'Thunderbolt', 'Static', 'Illuminate', {defenderItem: 'Wacan Berry', attackerSide: {isUnnerve: true}}],
  ['Grass Pelt', 'Iron Tail', 'Static', 'Grass Pelt', {terrain: 'Grassy'}],
  ['Stakeout active', 'Thunderbolt', 'Stakeout', 'Illuminate', {abilityOn: true}],
  ['Air Balloon', 'Dig', 'Static', 'Illuminate', {defenderItem: 'Air Balloon'}],
  ['Normal Gem', 'Hyper Voice', 'Static', 'Illuminate', {attackerItem: 'Normal Gem'}],
  ['seed supplied stage stacking', 'Thunderbolt', 'Static', 'Illuminate', {terrain: 'Psychic', seed: true, defenderBoosts: {spd: 1}}],
  ['terrain seed', 'Thunderbolt', 'Static', 'Illuminate', {terrain: 'Psychic', seed: true}],
]) test('bundled kernel matches unpatched upstream: ' + name, () => {
  const gen = Generations.get(0);
  const defenderItem = field.seed ? 'Psychic Seed' : field.defenderItem;
  const expected = calculate(gen, new Pokemon(gen, 'Pikachu', {level: 50, ability: attackerAbility, abilityOn: field.abilityOn, item: field.attackerItem}),
    new Pokemon(gen, 'Torkoal', {level: 50, ability: defenderAbility, item: defenderItem, boosts: field.defenderBoosts}), new Move(gen, moveName), new Field(field)).range();
  const response = JSON.parse(context.window.PokemonChampionsDamageEngine.calculateDamage(JSON.stringify({
    requestId: name, calculationDirection: 'OWN_TO_OPPONENT',
    attacker: {species: ref('species', 'Pikachu'), level: 50, ability: ref('ability', attackerAbility), abilityOn: field.abilityOn, item: field.attackerItem ? ref('item', field.attackerItem) : undefined, moves: [{move: ref('move', moveName)}]},
    defenderIdentity: {species: ref('species', 'Torkoal')},
    defenderProfileSet: {selectedProfileId: 'exact', profiles: [{profileId: 'exact', profileName: 'Exact', source: 'MANUAL_CURRENT', isSelected: true, includedInEnvelope: true, level: 50, ability: ref('ability', defenderAbility), statStages: field.defenderBoosts, item: defenderItem ? ref('item', defenderItem) : undefined}]},
    moveSelection: {mode: 'ONE_MOVE', moveId: ref('move', moveName).canonicalId},
    battle: {battleType: 'SINGLE', weather: field.weather || 'NONE', terrain: field.terrain || 'NONE', isFairyAura: field.isFairyAura, isAuraBreak: field.isAuraBreak,
      ruinAbilities: {beadsOfRuin: field.isBeadsOfRuin}, attackerSideConditions: {battery: field.attackerSide?.isBattery, powerSpot: field.attackerSide?.isPowerSpot, steelySpirit: field.attackerSide?.isSteelySpirit, flowerGift: field.attackerSide?.isFlowerGift, unnerve: field.attackerSide?.isUnnerve}}, calculationMode: 'EXACT',
  })));
  assert.equal(response.ok, true, JSON.stringify(response));
  const actual = response.result.moveResults[0].selectedProfileRange;
  assert.deepEqual([actual.minDamage, actual.maxDamage], expected);
});
