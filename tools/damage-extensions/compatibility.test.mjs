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
const {calculate, Pokemon, Move, Field, Generations} = requireCalc('../index.js');

function calculator(extended) {
  const mechanics = {exports: {}, require: requireCalc};
  const fields = {exports: {}};
  if (extended) {
    vm.runInNewContext(extendChampions(source), mechanics);
    vm.runInNewContext(extendField(field), fields);
  }
  return {calculate: extended ? mechanics.exports.calculateChampions : calculate,
    Field: extended ? fields.exports.Field : Field};
}
function result(engine, {move = 'Thunderbolt', attacker = {}, defender = {}, fields = {}, overrides} = {}) {
  const gen = Generations.get(0);
  return engine.calculate(gen,
    new Pokemon(gen, 'Pikachu', {level: 50, ability: 'Static', ...attacker}),
    new Pokemon(gen, defender.name || 'Torkoal', {level: 50, ability: 'Illuminate', ...defender}),
    new Move(gen, move, {overrides}), new engine.Field(fields));
}
const range = result => typeof result.damage === 'number' ? [result.damage, result.damage]
  : [Math.min(...result.damage), Math.max(...result.damage)];

for (const extended of [false, true]) {
  const label = extended ? 'extended' : 'native';
  test(`${label}: Champions Toxic Boost doubles poisoned physical BP, not final damage`, () => {
    const engine = calculator(extended);
    const reference = result(engine, {move: 'Iron Tail', overrides: {basePower: 200}});
    assert.deepEqual(range(reference), [18, 21]);
    assert.notDeepEqual(range(reference), range(result(engine, {move: 'Iron Tail'})).map(n => n * 2));
    for (const status of ['psn', 'tox']) {
      const boosted = result(engine, {move: 'Iron Tail', attacker: {ability: 'Toxic Boost', status}});
      assert.deepEqual(range(boosted), range(reference), status);
      assert.equal(boosted.rawDesc.attackerAbility, 'Toxic Boost');
    }
    for (const [move, status] of [['Iron Tail', ''], ['Iron Tail', 'brn'], ['Thunderbolt', 'psn'], ['Thunderbolt', 'tox']]) {
      assert.deepEqual(range(result(engine, {move, attacker: {ability: 'Toxic Boost', status}})),
        range(result(engine, {move, attacker: {ability: 'Static', status}})), `${move}/${status}`);
    }
  });

  test(`${label}: Fire Boost is independent side state, persists across ability changes, and describes its source`, () => {
    const engine = calculator(extended);
    const reference = result(engine, {move: 'Flamethrower', attacker: {boosts: {spa: 1}}});
    assert.deepEqual(range(reference), [20, 24]);
    for (const ability of ['Flash Fire', 'Water Compaction', 'Illuminate']) {
      const boosted = result(engine, {move: 'Flamethrower', attacker: {ability}, fields: {attackerSide: {isFireBoost: true}}});
      assert.deepEqual(range(boosted), range(reference), ability);
      assert.equal(boosted.rawDesc.isFireBoost, true);
      assert.match(boosted.desc(), /Flash Fire boosted/);
    }
    assert.deepEqual(range(result(engine, {move: 'Flamethrower', attacker: {ability: 'Flash Fire', abilityOn: true}})), [13, 16],
      'abilityOn alone no longer represents Flash Fire activation');
    assert.deepEqual(range(result(engine, {move: 'Flamethrower', fields: {defenderSide: {isFireBoost: true}}})), [13, 16]);
    assert.deepEqual(range(result(engine, {fields: {attackerSide: {isFireBoost: true}}})), range(result(engine)), 'non-Fire move');
    const original = new engine.Field({attackerSide: {isFireBoost: true}});
    const clone = original.clone();
    assert.equal(clone.attackerSide.isFireBoost, true);
    assert.equal(clone.defenderSide.isFireBoost, false);
    clone.swap();
    assert.equal(clone.defenderSide.isFireBoost, true);
    assert.equal(original.attackerSide.isFireBoost, true);
  });
}

test('independent Fire Boost stacks once with Solar Power in sun and other active ability modifiers', () => {
  const engine = calculator(true);
  for (const options of [
    {ability: 'Solar Power', fields: {weather: 'Sun'}},
    {ability: 'Fire Mane', fields: {}},
    {ability: 'Blaze', curHP: 1, fields: {}},
    {ability: 'Slow Start', abilityOn: true, fields: {}},
  ]) {
    const {fields, ...attacker} = options;
    const base = {move: 'Flamethrower', attacker, fields};
    // An independent +1 SpA stage supplies the same 6144 attack modifier.
    const reference = result(engine, {...base, attacker: {...attacker, boosts: {spa: 1}}});
    const boosted = result(engine, {...base, fields: {...fields, attackerSide: {isFireBoost: true}}});
    assert.deepEqual(Array.from(boosted.damage), Array.from(reference.damage), options.ability);
    assert.equal(boosted.rawDesc.isFireBoost, true);
    assert.equal(boosted.rawDesc.attackerAbility, options.ability);
    assert.match(boosted.desc(), /Flash Fire boosted/);
    assert.deepEqual(range(result(engine, base)), range(result(calculator(false), base)), 'state off preserves native ability');
    assert.deepEqual(range(result(engine, {...base, fields: {...fields, defenderSide: {isFireBoost: true}}})),
      range(result(engine, base)), 'wrong side does not boost');
  }
});

test('all retained extension rules preserve audited ranges and side/category controls', () => {
  const engine = calculator(true);
  for (const [name, options, expected] of [
    ['aura-break', {move: 'Dazzling Gleam', fields: {isFairyAura: true, isAuraBreak: true}}, [9, 11]],
    ['ally-battery', {fields: {attackerSide: {isBattery: true}}}, [52, 63]],
    ['ally-power-spot', {fields: {attackerSide: {isPowerSpot: true}}}, [52, 63]],
    ['ally-steely-spirit', {move: 'Iron Tail', fields: {attackerSide: {isSteelySpirit: true}}}, [13, 16]],
    ['flower-gift-attack', {move: 'Iron Tail', fields: {weather: 'Sun', attackerSide: {isFlowerGift: true}}}, [13, 16]],
    ['flower-gift-defense', {fields: {weather: 'Sun', defenderSide: {isFlowerGift: true}}}, [27, 33]],
    ['tablets-of-ruin', {move: 'Iron Tail', fields: {isTabletsOfRuin: true}}, [7, 8]],
    ['sword-of-ruin', {move: 'Iron Tail', fields: {isSwordOfRuin: true}}, [12, 14]],
    ['vessel-of-ruin', {fields: {isVesselOfRuin: true}}, [30, 36]],
    ['beads-of-ruin', {fields: {isBeadsOfRuin: true}}, [54, 64]],
    ['partner-unnerve', {move: 'Flamethrower', defender: {name: 'Venusaur', item: 'Occa Berry'}, fields: {attackerSide: {isUnnerve: true}}}, [42, 50]],
    ['resist-berry-control', {move: 'Flamethrower', defender: {name: 'Venusaur', item: 'Occa Berry'}}, [21, 25]],
  ]) {
    assert.deepEqual(range(result(engine, options)), expected, name);
    assert.deepEqual(range(result(engine, options)), expected, `${name}: repeat without mutation`);
  }
  for (const condition of ['isBattery', 'isPowerSpot', 'isSteelySpirit', 'isFlowerGift']) {
    assert.deepEqual(range(result(engine, {fields: {defenderSide: {[condition]: true}}})), range(result(engine)), `${condition}: wrong side/category`);
  }
  assert.deepEqual(range(result(engine, {move: 'Iron Tail', fields: {attackerSide: {isBattery: true}}})), [9, 11]);
  assert.deepEqual(range(result(engine, {move: 'Iron Tail', fields: {attackerSide: {isFlowerGift: true}}})), [9, 11], 'no sun');
});

test('retained native rules are not injected twice and basic singles/doubles stay distinct', () => {
  const native = calculator(false);
  const extended = calculator(true);
  for (const options of [
    {}, {move: 'Dazzling Gleam', fields: {isFairyAura: true}}, {move: 'Dark Pulse', fields: {isDarkAura: true}},
    {fields: {defenderSide: {isFriendGuard: true}}},
    {move: 'Iron Tail', attacker: {ability: 'Steely Spirit'}},
    {move: 'Hyper Voice', attacker: {ability: 'Punk Rock'}}, {move: 'Hyper Voice', defender: {ability: 'Punk Rock'}},
    {move: 'Dig', defender: {item: 'Air Balloon'}}, {move: 'Hyper Voice', attacker: {item: 'Normal Gem'}},
    {fields: {terrain: 'Psychic'}, defender: {item: 'Psychic Seed', boosts: {spd: 1}}},
    {move: 'Dazzling Gleam', fields: {gameType: 'Doubles'}},
  ]) assert.deepEqual(range(result(extended, options)), range(result(native, options)), JSON.stringify(options));
  assert.deepEqual(range(result(extended, {move: 'Dazzling Gleam'})), [12, 14]);
  assert.deepEqual(range(result(extended, {move: 'Dazzling Gleam', fields: {gameType: 'Doubles'}})), [9, 11]);
});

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
