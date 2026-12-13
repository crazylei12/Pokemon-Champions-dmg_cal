// Project-owned extension. Never writes to the vendored calculator.
import {readFile} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';

export const compatibility = JSON.parse(await readFile(new URL('./compatibility.json', import.meta.url), 'utf8'));
const normalize = source => source.replace(/\r\n/g, '\n');
export function assertCompatibleRevision(revision) {
  if (revision !== compatibility.upstreamRevision) {
    throw new Error(`Damage extension ${compatibility.version}: incompatible upstream revision ${revision}. Audit rules/native and update compatibility.json before building.`);
  }
}
export function replaceExactlyOnce(source, before, after, label) {
  const first = source.indexOf(before);
  if (first < 0 || source.indexOf(before, first + before.length) >= 0) {
    throw new Error(`Damage extension ${compatibility.version}: missing or ambiguous anchor: ${label}. Audit upstream before updating compatibility.json.`);
  }
  return source.slice(0, first) + after + source.slice(first + before.length);
}
export function assertCompatibleSource(kind, input) {
  const source = normalize(input);
  const actual = createHash('sha256').update(source).digest('hex');
  if (actual !== compatibility.sources[kind]) {
    throw new Error(`Damage extension ${compatibility.version}: incompatible upstream ${kind} (${actual}). Audit native support and rounding, then update compatibility.json and regression cases; do not bypass this check.`);
  }
  return source;
}
export function extendChampions(input) {
  let source = assertCompatibleSource('champions', input);
  // Native Champions omits these abilities because their mechanics are absent.
  // Only the defending holder is ignored; field/partner effects remain active.
  source = replaceExactlyOnce(source,
    "var defenderAbilityIgnored = defender.hasAbility('Aura Guard',",
    "var defenderAbilityIgnored = defender.hasAbility('Aura Break', 'Flower Gift', 'Aura Guard',",
    'Mold Breaker bypasses restored holder abilities');
  source = replaceExactlyOnce(source,
    '    if (defenderAbilityIgnored && attackerIgnoresAbility) {',
    `    if (defender.hasAbility('Aura Break', 'Flower Gift') && defender.hasItem('Ability Shield')) {
        defenderAbilityIgnored = false;
    }
    if (defenderAbilityIgnored && attackerIgnoresAbility) {`,
    'Ability Shield protects restored holder abilities');
  source = replaceExactlyOnce(
    source,
    `    var aura = "".concat(move.type, " Aura");
    var isAttackerAura = attacker.hasAbility(aura);
    var isDefenderAura = defender.hasAbility(aura);
    var isFieldFairyAura = field.isFairyAura && move.type === 'Fairy';
    var isFieldDarkAura = field.isDarkAura && move.type === 'Dark';
    var auraActive = isAttackerAura || isDefenderAura || isFieldFairyAura || isFieldDarkAura;
    if (auraActive) {
        bpMods.push(5448);
        if (isAttackerAura)
            desc.attackerAbility = attacker.ability;
        if (isDefenderAura)
            desc.defenderAbility = defender.ability;
    }`,
    `    var aura = "".concat(move.type, " Aura");
    var isAttackerAura = attacker.hasAbility(aura);
    var isDefenderAura = defender.hasAbility(aura);
    var isUserAuraBreak = attacker.hasAbility('Aura Break') || defender.hasAbility('Aura Break');
    var isFieldFairyAura = field.isFairyAura && move.type === 'Fairy';
    var isFieldDarkAura = field.isDarkAura && move.type === 'Dark';
    var auraActive = isAttackerAura || isDefenderAura || isFieldFairyAura || isFieldDarkAura;
    var auraBreak = field.isAuraBreak || isUserAuraBreak;
    if (auraActive) {
        bpMods.push(auraBreak ? 3072 : 5448);
        if (isAttackerAura)
            desc.attackerAbility = attacker.ability;
        if (isDefenderAura)
            desc.defenderAbility = defender.ability;
    }`,
    'Aura Break',
  );
  source = replaceExactlyOnce(
    source,
    "    if (attacker.hasAbility('Rivalry') && ![attacker.gender, defender.gender].includes('N')) {",
    `    if (field.attackerSide.isBattery && move.category === 'Special') {
        bpMods.push(5325);
        desc.isBattery = true;
    }
    if (field.attackerSide.isPowerSpot) {
        bpMods.push(5325);
        desc.isPowerSpot = true;
    }
    if (attacker.hasAbility('Rivalry') && ![attacker.gender, defender.gender].includes('N')) {`,
    'Battery and Power Spot ally boosts',
  );
  source = replaceExactlyOnce(
    source,
    `    else if ((attacker.hasAbility('Solar Power') &&
        field.hasWeather('Sun') &&
        move.category === 'Special')) {`,
    `    else if ((attacker.hasAbility('Solar Power') &&
        field.hasWeather('Sun') &&
        move.category === 'Special') ||
        (attacker.named('Cherrim') && attacker.hasAbility('Flower Gift') &&
            field.hasWeather('Sun', 'Harsh Sunshine') && move.category === 'Physical')) {`,
    'Flower Gift self attack boost',
  );
  // Flash Fire's persistent state is independent of the holder's current ability.
  // Remove the native mutually exclusive branch before adding it once after that chain.
  source = replaceExactlyOnce(source,
    `    else if (field.attackerSide.isFireBoost && move.hasType('Fire')) {
        atMods.push(6144);
        desc.isFireBoost = true;
    }
`, '', 'remove mutually exclusive native Fire Boost');
  source = replaceExactlyOnce(
    source,
    "    if ((defender.hasAbility('Thick Fat') && move.hasType('Fire', 'Ice')) ||",
    `    if (field.attackerSide.isFireBoost && move.hasType('Fire')) {
        atMods.push(6144);
        desc.isFireBoost = true;
    }
    if ((defender.hasAbility('Thick Fat') && move.hasType('Fire', 'Ice')) ||`,
    'independent Fire Boost attack modifier');
  source = replaceExactlyOnce(
    source,
    "    if ((defender.hasAbility('Thick Fat') && move.hasType('Fire', 'Ice')) ||",
    `    if (field.attackerSide.isFlowerGift && !attacker.hasAbility('Flower Gift') &&
        field.hasWeather('Sun', 'Harsh Sunshine') && move.category === 'Physical') {
        atMods.push(6144);
        desc.weather = field.weather;
        desc.isFlowerGiftAttacker = true;
    }
    if (field.attackerSide.isSteelySpirit && move.hasType('Steel')) {
        atMods.push(6144);
        desc.isSteelySpiritAttacker = true;
    }
    var isTabletsOfRuinActive = (defender.hasAbility('Tablets of Ruin') || field.isTabletsOfRuin) &&
        !attacker.hasAbility('Tablets of Ruin');
    var isVesselOfRuinActive = (defender.hasAbility('Vessel of Ruin') || field.isVesselOfRuin) &&
        !attacker.hasAbility('Vessel of Ruin');
    if ((isTabletsOfRuinActive && move.category === 'Physical') ||
        (isVesselOfRuinActive && move.category === 'Special')) {
        if (defender.hasAbility('Tablets of Ruin', 'Vessel of Ruin')) {
            desc.defenderAbility = defender.ability;
        }
        else {
            desc[move.category === 'Special' ? 'isVesselOfRuin' : 'isTabletsOfRuin'] = true;
        }
        atMods.push(3072);
    }
    if ((defender.hasAbility('Thick Fat') && move.hasType('Fire', 'Ice')) ||`,
    'Flower Gift, Steely Spirit, and offensive Ruin modifiers',
  );
  source = replaceExactlyOnce(
    source,
    "        !attacker.hasAbility('Unnerve')) {",
    "        !attacker.hasAbility('Unnerve') && !field.attackerSide.isUnnerve) {",
    'partner Unnerve suppresses resist berries',
  );
  source = replaceExactlyOnce(source,
    "    else if (defender.hasAbility('Grass Pelt') &&",
    `    else if ((defender.named('Cherrim') && defender.hasAbility('Flower Gift') ||
        field.defenderSide.isFlowerGift) && field.hasWeather('Sun', 'Harsh Sunshine') && !hitsPhysical) {
        dfMods.push(6144);
        desc.weather = field.weather;
        desc.isFlowerGiftDefender = true;
    }
    else if (defender.hasAbility('Grass Pelt') &&`,
    'Flower Gift special defense');
  source = replaceExactlyOnce(source, '    return dfMods;',
    `    var sword = (attacker.hasAbility('Sword of Ruin') || field.isSwordOfRuin) && !defender.hasAbility('Sword of Ruin');
    var beads = (attacker.hasAbility('Beads of Ruin') || field.isBeadsOfRuin) && !defender.hasAbility('Beads of Ruin');
    if ((sword && hitsPhysical) || (beads && !hitsPhysical)) {
        dfMods.push(3072);
        desc[hitsPhysical ? 'isSwordOfRuin' : 'isBeadsOfRuin'] = true;
    }
    return dfMods;`, 'Ruin defense');
  return source;
}
export function extendField(input) {
  return replaceExactlyOnce(assertCompatibleSource('field', input),
    '        this.isSteelySpirit = !!side.isSteelySpirit;',
    '        this.isSteelySpirit = !!side.isSteelySpirit;\n        this.isUnnerve = !!side.isUnnerve;',
    'Side.isUnnerve clone persistence');
}
export function damageExtensionsPlugin() {
  const targets = new Map([
    [fileURLToPath(new URL('../../external/smogon-damage-calc/calc/dist/mechanics/champions.js', import.meta.url)).toLowerCase(), extendChampions],
    [fileURLToPath(new URL('../../external/smogon-damage-calc/calc/dist/field.js', import.meta.url)).toLowerCase(), extendField],
  ]);
  const seen = new Set();
  return {name: 'champions-independent-mechanics', setup(build) {
    build.onStart(() => {
      seen.clear();
      assertCompatibleRevision(execFileSync('git', ['rev-parse', 'HEAD'], {
        cwd: new URL('../../external/smogon-damage-calc/', import.meta.url), encoding: 'utf8',
      }).trim());
    });
    build.onLoad({filter: /(?:champions|field)\.js$/}, async args => {
      const transform = targets.get(args.path.toLowerCase());
      if (!transform) return undefined;
      const contents = transform(await readFile(args.path, 'utf8'));
      seen.add(args.path.toLowerCase());
      return {contents, loader: 'js'};
    });
    build.onEnd(result => {
      if (result.errors.length === 0 && seen.size !== targets.size) {
        return {errors: [{text: `Damage extension entry points changed: expected ${targets.size}, loaded ${seen.size}. Audit upstream imports.`}]};
      }
    });
  }};
}
