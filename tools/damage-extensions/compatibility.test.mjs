import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import test from 'node:test';
import vm from 'node:vm';
import {build} from 'esbuild';
import {createRequire} from 'node:module';
import {assertCompatibleRevision, assertCompatibleSource, extendChampions, extendField, replaceExactlyOnce, damageExtensionsPlugin} from './index.mjs';

const source = await readFile(new URL('../../external/smogon-damage-calc/calc/dist/mechanics/champions.js', import.meta.url), 'utf8');
const field = await readFile(new URL('../../external/smogon-damage-calc/calc/dist/field.js', import.meta.url), 'utf8');
const requireCalc = createRequire(new URL('../../external/smogon-damage-calc/calc/dist/mechanics/champions.js', import.meta.url));
const {Pokemon, Move, Field, Generations} = requireCalc('../index.js');

test('Mold Breaker bypasses restored holder effects but not field or partner sources', () => {
  const context = {exports: {}, require: requireCalc};
  vm.runInNewContext(extendChampions(source), context);
  const gen = Generations.get(0);
  function damage(ability, defenderSpecies, defenderAbility, moveName, fields, item) {
    const defenderGen = defenderSpecies === 'Cherrim' ? Generations.get(9) : gen;
    const result = context.exports.calculateChampions(gen,
      new Pokemon(gen, 'Pikachu', {level: 50, ability}),
      new Pokemon(defenderGen, defenderSpecies, {level: 50, ability: defenderAbility, item}),
      new Move(gen, moveName), new Field(fields));
    return [Math.min(...result.damage), Math.max(...result.damage)];
  }
  assert.deepEqual(damage('Static', 'Torkoal', 'Aura Break', 'Dazzling Gleam', {isFairyAura: true}), [9, 11]);
  assert.deepEqual(damage('Mold Breaker', 'Torkoal', 'Aura Break', 'Dazzling Gleam', {isFairyAura: true}), [16, 19]);
  assert.deepEqual(damage('Mold Breaker', 'Torkoal', 'Illuminate', 'Dazzling Gleam', {isFairyAura: true, isAuraBreak: true}), [9, 11]);
  assert.deepEqual(damage('Static', 'Cherrim', 'Flower Gift', 'Thunderbolt', {weather: 'Sun'}), [12, 15]);
  assert.deepEqual(damage('Mold Breaker', 'Cherrim', 'Flower Gift', 'Thunderbolt', {weather: 'Sun'}), [18, 22]);
  assert.deepEqual(damage('Mold Breaker', 'Cherrim', 'Illuminate', 'Thunderbolt', {weather: 'Sun', defenderSide: {isFlowerGift: true}}), [12, 15]);
  assert.deepEqual(damage('Mold Breaker', 'Torkoal', 'Aura Break', 'Dazzling Gleam', {isFairyAura: true}, 'Ability Shield'), [9, 11]);
  assert.deepEqual(damage('Mold Breaker', 'Torkoal', 'Aura Break', 'Dazzling Gleam', {isFairyAura: true, isMagicRoom: true}, 'Ability Shield'), [16, 19]);
  assert.deepEqual(damage('Mold Breaker', 'Cherrim', 'Flower Gift', 'Thunderbolt', {weather: 'Sun'}, 'Ability Shield'), [12, 15]);
  assert.deepEqual(damage('Mold Breaker', 'Cherrim', 'Flower Gift', 'Thunderbolt', {weather: 'Sun', isMagicRoom: true}, 'Ability Shield'), [18, 22]);
});

test('a dependency-only upstream revision change also requires an explicit audit', () => {
  assert.throws(() => assertCompatibleRevision('new-upstream-commit'), /incompatible upstream revision/);
});

test('changed upstream source blocks extension instead of silently duplicating native rules', () => {
  assert.throws(() => extendChampions(source + '\n// new upstream revision'), /incompatible upstream champions/);
  assert.throws(() => extendField(field.replace('this.isSteelySpirit', 'this.nativeSteelySpirit')), /incompatible upstream field/);
  assert.throws(() => extendChampions(extendChampions(source)), /incompatible upstream champions/);
});

test('missing and duplicate insertion points produce actionable failures', () => {
  assert.throws(() => replaceExactlyOnce('no hook', 'anchor', 'extension', 'BP hook'), /missing or ambiguous anchor: BP hook/);
  assert.throws(() => replaceExactlyOnce('anchor anchor', 'anchor', 'extension', 'BP hook'), /missing or ambiguous anchor: BP hook/);
});

test('Windows CRLF does not cause a false upgrade conflict', () => {
  assert.equal(assertCompatibleSource('champions', source.replace(/\r?\n/g, '\r\n')), source.replace(/\r\n/g, '\n'));
});

test('partner Unnerve survives upstream Field and Side cloning without leaking to the opposite side', () => {
  const context = {exports: {}};
  vm.runInNewContext(extendField(field), context);
  const original = new context.exports.Field({attackerSide: {isUnnerve: true}});
  const clone = original.clone();
  assert.equal(clone.attackerSide.isUnnerve, true);
  assert.equal(clone.defenderSide.isUnnerve, false);
  clone.swap();
  assert.equal(clone.defenderSide.isUnnerve, true);
  assert.equal(original.attackerSide.isUnnerve, true);
});

test('changed upstream import graph cannot silently skip extension entry points', async () => {
  await assert.rejects(build({stdin: {contents: 'export const value = 1;'}, write: false,
    bundle: true, plugins: [damageExtensionsPlugin()], logLevel: 'silent'}), /entry points changed/);
});
