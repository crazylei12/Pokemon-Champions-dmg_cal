import {createDefaultDamageEngine} from './index';
import type {DamageRequest} from './types';

export const ANDROID_DAMAGE_ENGINE_VERSION =
  'pokemon-champions-smogon-0.12.0-eb9c8c1+champions-20261203';

// Set by the Android bundler only when the extension is actually installed.
declare const __CHAMPIONS_MECHANICS_EXTENSION__: {version: string; upstreamRevision: string};

export function calculateDamage(requestJson: string): string {
  try {
    const request = JSON.parse(requestJson) as DamageRequest;
    return JSON.stringify({ok: true, result: createDefaultDamageEngine().calculate(request)});
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    return JSON.stringify({
      ok: false,
      error: {
        name: error instanceof Error ? error.name : 'Error',
        message,
      },
    });
  }
}

export function getEngineInfo(): string {
  return JSON.stringify({
    name: 'Pokemon Champions Damage Engine',
    version: ANDROID_DAMAGE_ENGINE_VERSION,
    generation: 'Champions',
    offline: true,
    mechanicsExtension: typeof __CHAMPIONS_MECHANICS_EXTENSION__ === 'undefined'
      ? null : __CHAMPIONS_MECHANICS_EXTENSION__,
  });
}

declare global {
  interface Window {
    PokemonChampionsDamageEngine?: {
      calculateDamage: typeof calculateDamage;
      getEngineInfo: typeof getEngineInfo;
    };
  }
}

if (typeof window !== 'undefined') {
  window.PokemonChampionsDamageEngine = {calculateDamage, getEngineInfo};
}
