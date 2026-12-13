package com.crazylei12.pokemonchampionsassistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import org.json.JSONArray
import java.nio.file.Files

class BattleStateAndReadinessTest {
    private fun effectSources(vararg entries: Pair<Int, String>) = entries.associate { (slot, ability) ->
        slot to ActiveBattlePokemonEffectSource(ability)
    }

    @Test
    fun battlefieldSettingsExposeWeatherAndTerrainChoicesFirstClass() {
        assertEquals(listOf("NONE", "Sun", "Rain", "Sand", "Snow"), BATTLE_WEATHER_VALUES)
        assertEquals(listOf("NONE", "Electric", "Grassy", "Psychic", "Misty"), BATTLE_TERRAIN_VALUES)
    }

    @Test
    fun battleConditionsAreIsolatedByTeamSlot() {
        val boosted = BattlePokemonCondition(
            burned = true,
            stages = BattleStatStages(atk = 2),
        )
        val state = BattleCalculationState().withOwnCondition(slot = 1, condition = boosted)

        assertTrue(state.ownCondition(1).burned)
        assertTrue(state.ownCondition(1).stages.atk == 2)
        assertFalse(state.ownCondition(0).burned)
        assertTrue(state.ownCondition(0).stages == BattleStatStages())
    }

    @Test
    fun fireBoostOnlyConditionsSurvivePersistenceAndRemainSlotLocal() {
        val state = BattleCalculationState(ownSlot = 2, opponentSlot = 4)
            .withOwnCondition(condition = BattlePokemonCondition(fireBoost = true))
            .withOpponentCondition(condition = BattlePokemonCondition(fireBoost = true))
        val saved = state.toJson()
        assertTrue(saved.getJSONObject("ownConditions").getJSONObject("2").getBoolean("fireBoost"))
        assertTrue(saved.getJSONObject("opponentConditions").getJSONObject("4").getBoolean("fireBoost"))

        val restored = BattleCalculationState.fromJson(JSONObject(saved.toString()))
        assertTrue(restored.ownCondition().fireBoost)
        assertTrue(restored.opponentCondition().fireBoost)
        assertEquals(BattlePokemonCondition(), restored.ownCondition(0))
        assertEquals(BattlePokemonCondition(), restored.opponentCondition(0))
        assertTrue(restored.withOwnCondition(condition = BattlePokemonCondition()).ownConditions.isEmpty())
        assertTrue(restored.withOpponentCondition(condition = BattlePokemonCondition()).opponentConditions.isEmpty())
        assertFalse(BattlePokemonCondition.fromJson(JSONObject().put("burned", true)).fireBoost)
        assertFalse(BattlePokemonCondition.fromJson(JSONObject()).poisoned)
    }

    @Test
    fun poisonAndBurnSelectionAreMutuallyExclusiveWithoutClearingFireBoostOrStages() {
        val base = BattlePokemonCondition(fireBoost = true, stages = BattleStatStages(spa = 2))
        val poisoned = base.withBurned(true).withPoisoned(true)
        assertTrue(poisoned.poisoned)
        assertFalse(poisoned.burned)
        assertEquals("psn", poisoned.status)
        val burned = poisoned.withBurned(true)
        assertTrue(burned.burned)
        assertFalse(burned.poisoned)
        assertEquals("brn", burned.status)
        assertEquals(base, burned.withBurned(false))
        assertEquals(base, poisoned.withPoisoned(false))
        assertEquals(poisoned, BattlePokemonCondition.fromJson(JSONObject(poisoned.toJson().toString())))
        val restored = BattleCalculationState.fromJson(BattleCalculationState()
            .withOpponentCondition(condition = BattlePokemonCondition(poisoned = true)).toJson())
        assertTrue(restored.opponentCondition().poisoned)
        val conflicting = BattlePokemonCondition.fromJson(JSONObject().put("burned", true).put("poisoned", true))
        assertFalse(conflicting.burned && conflicting.poisoned)
    }

    @Test
    fun battleRequestsUseOnlyTheCurrentAttackersFireBoostAndKeepStatusDirection() {
        for (battleType in listOf("SINGLE", "DOUBLE")) {
            for (direction in listOf("OWN_TO_OPPONENT", "OPPONENT_TO_OWN")) {
                for (ownBoost in listOf(false, true)) {
                    for (opponentBoost in listOf(false, true)) {
                        for (ownPoisoned in listOf(false, true)) {
                            val ownCondition = BattlePokemonCondition(fireBoost = ownBoost)
                                .withBurned(!ownPoisoned).withPoisoned(ownPoisoned)
                            val opponentCondition = BattlePokemonCondition(fireBoost = opponentBoost)
                                .withBurned(ownPoisoned).withPoisoned(!ownPoisoned)
                            val state = BattleCalculationState(
                                direction = direction, battleType = battleType, ownSlot = 1, opponentSlot = 2,
                            ).withOwnCondition(condition = ownCondition)
                                .withOpponentCondition(condition = opponentCondition)
                            val request = battleRequest(state)
                            val ownAttacks = direction == "OWN_TO_OPPONENT"
                            val ownBuild = request.getJSONObject(if (ownAttacks) "attacker" else "defender")
                            val opponentProfile = request.getJSONObject(if (ownAttacks) "defenderProfileSet" else "attackerProfileSet")
                                .getJSONArray("profiles").getJSONObject(0)
                            assertEquals(if (ownPoisoned) "psn" else "brn", ownBuild.getString("status"))
                            assertEquals(if (ownPoisoned) "brn" else "psn", opponentProfile.getString("status"))
                            val battle = request.getJSONObject("battle")
                            assertEquals(battleType, battle.getString("battleType"))
                            assertEquals(if (ownAttacks) ownBoost else opponentBoost,
                                battle.getJSONObject("attackerSideConditions").getBoolean("fireBoost"))
                            assertFalse(battle.getJSONObject("defenderSideConditions").has("fireBoost"))
                            assertFalse(ownBuild.has("abilityOn"))
                            assertFalse(opponentProfile.has("abilityOn"))
                        }
                    }
                }
            }
        }
        val noStatus = battleRequest(BattleCalculationState())
        assertFalse(noStatus.getJSONObject("attacker").has("status"))
        assertFalse(noStatus.getJSONObject("defenderProfileSet").getJSONArray("profiles").getJSONObject(0).has("status"))
    }

    @Test
    fun fireBoostSurvivesMegaAndAbilityChangesWithoutBecomingPlusMinusAbilityOn() {
        val mega = EntityValue("species.houndoommega", "Houndoom-Mega", "超级黑鲁加", "species")
        val changedAbility = EntityValue("ability.solarpower", "Solar Power", "太阳之力", "ability")
        val changedPreset = battlePreset().copy(ability = changedAbility)
        val state = BattleCalculationState(
            ownFormOverrides = mapOf(0 to mega), opponentFormOverrides = mapOf(0 to mega),
            opponentManualOverrides = mapOf(0 to OpponentManualOverride("test", StatFields(), null,
                EntityValue("ability.flashfire", "Flash Fire", "引火", "ability"))),
        ).withOwnCondition(condition = BattlePokemonCondition(fireBoost = true))
            .withOpponentCondition(condition = BattlePokemonCondition(fireBoost = true))
        val changed = retainOpponentFormConfiguration(state, 0, listOf(changedPreset), true) { manual, profileId ->
            adaptSharedOpponentManualOverride(manual, profileId, listOf(changedAbility), changedAbility)
        }
        val restored = BattleCalculationState.fromJson(JSONObject(changed.toJson().toString()))
        assertEquals("Solar Power", restored.opponentManualOverrides[0]?.ability?.showdownId)
        assertTrue(restored.ownCondition().fireBoost)
        assertTrue(restored.opponentCondition().fireBoost)
        for (direction in listOf("OWN_TO_OPPONENT", "OPPONENT_TO_OWN")) {
            val request = battleRequest(restored.copy(direction = direction),
                own = pokemon(listOf(move("Flamethrower"))).copy(species = mega, ability = changedAbility),
                opponent = mega, preset = changedPreset)
            assertTrue(request.getJSONObject("battle").getJSONObject("attackerSideConditions").getBoolean("fireBoost"))
            val ownBuild = request.getJSONObject(if (direction == "OWN_TO_OPPONENT") "attacker" else "defender")
            assertEquals("Houndoom-Mega", ownBuild.getJSONObject("species").getString("showdownId"))
            assertEquals("Solar Power", ownBuild.getJSONObject("ability").getString("showdownId"))
            assertFalse(ownBuild.has("abilityOn"))
        }
        val plus = battleRequest(BattleCalculationState().withOwnCondition(condition = BattlePokemonCondition(fireBoost = true)),
            attackingPlusMinus = true)
        assertTrue(plus.getJSONObject("attacker").getBoolean("abilityOn"))
        assertTrue(plus.getJSONObject("battle").getJSONObject("attackerSideConditions").getBoolean("fireBoost"))
    }

    @Test
    fun readinessRequiresStatsAbilityAndAtLeastOneMove() {
        val ready = pokemon(moves = listOf(move("Protect")))

        assertTrue(ready.isDamageReady())
        assertTrue(ready.moveSlotReminder()?.contains("空技能槽") == true)
        assertFalse(ready.copy(ability = null).isDamageReady())
        assertFalse(ready.copy(moves = emptyList()).isDamageReady())
        assertFalse(ready.copy(actualStats = StatFields()).isDamageReady())
    }

    @Test
    fun legacyGlobalConditionMigratesOnlyToThePreviouslySelectedSlot() {
        val legacy = JSONObject()
            .put("ownSlot", 2)
            .put("opponentSlot", 4)
            .put("ownBurned", true)
            .put("ownStages", JSONObject().put("spa", 2))
            .put("opponentStages", JSONObject().put("def", -1))

        val migrated = BattleCalculationState.fromJson(legacy)

        assertTrue(migrated.ownCondition(2).burned)
        assertEquals(2, migrated.ownCondition(2).stages.spa)
        assertEquals(-1, migrated.opponentCondition(4).stages.def)
        assertEquals(BattlePokemonCondition(), migrated.ownCondition(0))
        val persisted = migrated.toJson()
        assertTrue(persisted.has("ownConditions"))
        assertFalse(persisted.has("ownBurned"))
    }

    @Test
    fun opponentItemOverrideDistinguishesInheritExplicitNoneAndObservedItem() {
        val item = EntityValue("item.choice-band", "Choice Band", "讲究头带", "item")
        val explicitNone = OpponentManualOverride("base", StatFields(), null, null, true, null)
        val observed = explicitNone.copy(item = item)

        assertTrue(explicitNone.toJson().getBoolean("itemOverrideEnabled"))
        assertFalse(explicitNone.toJson().has("item"))
        assertEquals("Choice Band", OpponentManualOverride.fromJson(observed.toJson()).item?.showdownId)
        assertFalse(OpponentManualOverride.fromJson(JSONObject().put("baseProfileId", "base")).itemOverrideEnabled)
    }

    @Test
    fun directHudSelectionAndModeRoundTripWhileOldSessionsMigrateVisibility() {
        val state = BattleCalculationState(
            directHud = BattleDirectHudState(
                ownSlots = listOf(2, 5),
                opponentSlots = listOf(1, 4),
                mode = BattleDirectHudMode.HIDDEN,
            ),
        )

        assertEquals(state.directHud, BattleCalculationState.fromJson(state.toJson()).directHud)
        assertEquals(BattleDirectHudState(), BattleCalculationState.fromJson(JSONObject()).directHud)
        assertEquals(
            BattleDirectHudMode.CALCULATION,
            BattleDirectHudState.fromJson(JSONObject().put("visible", true)).mode,
        )
        assertEquals(
            BattleDirectHudMode.HIDDEN,
            BattleDirectHudState.fromJson(JSONObject().put("visible", false)).mode,
        )
    }

    @Test
    fun battleTypeSwitchControlsDoubleOnlyDamageModifiers() {
        val double = BattleCalculationState(
            battleType = "SINGLE",
            helpingHand = true,
        ).withBattleTypeDefaults("DOUBLE")
        val single = double.copy(helpingHand = true).withBattleTypeDefaults("SINGLE")

        assertEquals("DOUBLE", double.battleType)
        assertTrue(double.helpingHand)
        assertEquals("SINGLE", single.battleType)
        assertFalse(single.helpingHand)
    }

    @Test
    fun retiredSpreadSettingIsDroppedWhenLegacySessionsAreSaved() {
        for (legacyFlag in listOf(false, true)) {
            val legacy = JSONObject()
                .put("battleType", "DOUBLE")
                .put("spread", legacyFlag)
                .put("helpingHand", true)
            val migrated = BattleCalculationState.fromJson(legacy)
            assertEquals("DOUBLE", migrated.battleType)
            assertTrue(migrated.helpingHand)
            assertFalse(migrated.toJson().has("spread"))
            assertFalse(migrated.withBattleTypeDefaults("DOUBLE").toJson().has("spread"))
        }
    }

    @Test
    fun battleFormatRoundTripKeepsMoveRequestsFreeOfRetiredOverrides() {
        val attacker = PokemonEditorState.from(pokemon(listOf(move("Dragon Claw"), move("Rock Slide"))).copy(
            species = EntityValue("species.mawile", "Mawile", "大嘴娃", "species"),
            actualStats = StatFields("157", "150", "105", "75", "77", "63"),
            ability = EntityValue("ability.intimidate", "Intimidate", "威吓", "ability"),
        ))
        val defender = PokemonEditorState.from(pokemon(listOf(move("Protect"))).copy(
            species = EntityValue("species.armarouge", "Armarouge", "红莲铠骑", "species"),
            actualStats = StatFields("161", "72", "120", "194", "100", "127"),
            ability = EntityValue("ability.flashfire", "Flash Fire", "引火", "ability"),
        ))
        var state = BattleCalculationState.fromJson(JSONObject()
            .put("battleType", "DOUBLE").put("spread", true))
        val requests = JSONArray()
        for (battleType in listOf("DOUBLE", "SINGLE", "DOUBLE")) {
            state = BattleCalculationState.fromJson(state.withBattleTypeDefaults(battleType).toJson())
            assertFalse(state.toJson().has("spread"))
            for (direction in listOf("OWN_TO_OPPONENT", "OPPONENT_TO_OWN")) {
                for (moveName in listOf("Dragon Claw", "Rock Slide")) {
                    val request = JSONObject(buildDamageRequest(
                        direction = direction,
                        own = if (direction == "OWN_TO_OPPONENT") attacker else defender,
                        opponent = if (direction == "OWN_TO_OPPONENT") defender else attacker,
                        selectedMove = moveName,
                        battleType = state.battleType,
                        weather = state.weather,
                        terrain = state.terrain,
                        ownReflect = false,
                        ownLightScreen = false,
                        opponentReflect = false,
                        opponentLightScreen = false,
                        critical = false,
                    ))
                    assertEquals(battleType, request.getJSONObject("battle").getString("battleType"))
                    assertFalse(request.getJSONObject("battle").has("isSpreadMove"))
                    assertEquals(moveName, request.getJSONObject("moveSelection").getString("moveId"))
                    requests.put(request)
                }
            }
        }
        // This output also allows replaying the real native requests against
        // the packaged JavaScript engine during end-to-end verification.
        println("FORMAT_ROUND_TRIP_REQUESTS=$requests")
    }

    @Test
    fun activeAuraAbilitiesApplyGloballyAcrossBothSides() {
        val effects = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Intimidate", 1 to "Fairy Aura"),
            activeOpponentPokemon = effectSources(0 to "Dark Aura", 1 to "Pressure"),
        )

        assertTrue(effects.fairyAura)
        assertTrue(effects.darkAura)
    }

    @Test
    fun friendGuardProtectsOnlyTheActiveDefendersPartnerInDoubles() {
        val partnerProtection = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = emptyMap(),
            activeOpponentPokemon = effectSources(0 to "Pressure", 1 to "Friend Guard"),
        )
        val selfDoesNotProtect = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = emptyMap(),
            activeOpponentPokemon = effectSources(0 to "Friend Guard", 1 to "Pressure"),
        )
        val ownPartnerProtection = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OPPONENT_TO_OWN",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Pressure", 1 to "Friend Guard"),
            activeOpponentPokemon = emptyMap(),
        )
        val singlesHasNoPartner = resolveActiveBattleAbilityEffects(
            battleType = "SINGLE",
            calculationDirection = "OPPONENT_TO_OWN",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(1 to "Friend Guard"),
            activeOpponentPokemon = emptyMap(),
        )

        assertTrue(partnerProtection.defendingFriendGuard)
        assertFalse(selfDoesNotProtect.defendingFriendGuard)
        assertTrue(ownPartnerProtection.defendingFriendGuard)
        assertFalse(singlesHasNoPartner.defendingFriendGuard)
    }

    @Test
    fun auraBreakFieldKeepsOtherSourcesSeparateFromSelectedDefender() {
        for (direction in listOf("OWN_TO_OPPONENT", "OPPONENT_TO_OWN")) {
            fun effects(own: Map<Int, ActiveBattlePokemonEffectSource>, opponent: Map<Int, ActiveBattlePokemonEffectSource>) =
                resolveActiveBattleAbilityEffects("DOUBLE", direction, 0, 0, own, opponent)
            val holder = effectSources(0 to "Aura Break")
            val plain = effectSources(0 to "Mold Breaker")
            val selectedDefender = if (direction == "OWN_TO_OPPONENT") effects(plain, holder) else effects(holder, plain)
            assertFalse(selectedDefender.auraBreak)
            val attackerSource = if (direction == "OWN_TO_OPPONENT") effects(holder, plain) else effects(plain, holder)
            assertTrue(attackerSource.auraBreak)
            val partner = effectSources(0 to "Aura Break", 1 to "Aura Break")
            val partnerSource = if (direction == "OWN_TO_OPPONENT") effects(plain, partner) else effects(partner, plain)
            assertTrue(partnerSource.auraBreak)
        }
    }

    @Test
    fun globalContinuousAbilitiesAreCollectedFromEitherActiveSide() {
        val firstPair = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(
                0 to "Beads of Ruin",
                1 to "Cloud Nine",
            ),
            activeOpponentPokemon = effectSources(
                0 to "Sword of Ruin",
                1 to "Aura Break",
            ),
        )
        val secondPair = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Damp", 1 to "Tablets of Ruin"),
            activeOpponentPokemon = effectSources(0 to "Vessel of Ruin", 1 to "Pressure"),
        )

        assertTrue(firstPair.beadsOfRuin)
        assertTrue(firstPair.swordOfRuin)
        assertTrue(firstPair.auraBreak)
        assertTrue(firstPair.weatherSuppressed)
        assertTrue(secondPair.tabletsOfRuin)
        assertTrue(secondPair.vesselOfRuin)
        assertTrue(secondPair.damp)
    }

    @Test
    fun allyBoostsAndProtectionUseTheCurrentCalculationDirection() {
        val ownOutput = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Pressure", 1 to "Power Spot"),
            activeOpponentPokemon = effectSources(0 to "Pressure", 1 to "Flower Gift"),
        )
        val opponentOutput = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OPPONENT_TO_OWN",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Pressure", 1 to "Power Spot"),
            activeOpponentPokemon = effectSources(0 to "Pressure", 1 to "Flower Gift"),
        )

        assertTrue(ownOutput.attackingPowerSpot)
        assertFalse(ownOutput.attackingFlowerGift)
        assertTrue(ownOutput.defendingFlowerGift)
        assertFalse(opponentOutput.attackingPowerSpot)
        assertTrue(opponentOutput.attackingFlowerGift)
        assertFalse(opponentOutput.defendingFlowerGift)
    }

    @Test
    fun redirectionPriorityAndUnnerveUseOnlyRelevantActiveSlots() {
        val effects = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Unnerve", 1 to "Storm Drain"),
            activeOpponentPokemon = effectSources(0 to "Queenly Majesty", 1 to "Lightning Rod"),
        )
        val lightningRodIsTarget = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Pressure"),
            activeOpponentPokemon = effectSources(0 to "Lightning Rod", 1 to "Pressure"),
        )

        assertTrue(effects.attackingUnnerve)
        assertFalse(effects.defendingUnnerve)
        assertTrue(effects.defendingPriorityProtection)
        assertTrue(effects.electricMoveRedirected)
        assertTrue(effects.waterMoveRedirected)
        assertFalse(lightningRodIsTarget.electricMoveRedirected)
    }

    @Test
    fun neutralizingGasSuppressesFieldAbilitiesUnlessAbilityShieldProtectsTheHolder() {
        val effects = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = mapOf(
                0 to ActiveBattlePokemonEffectSource("Neutralizing Gas"),
                1 to ActiveBattlePokemonEffectSource("Fairy Aura"),
            ),
            activeOpponentPokemon = mapOf(
                0 to ActiveBattlePokemonEffectSource("Pressure"),
                1 to ActiveBattlePokemonEffectSource("Dark Aura", "Ability Shield"),
            ),
        )

        assertTrue(effects.neutralizingGas)
        assertFalse(effects.fairyAura)
        assertTrue(effects.darkAura)
    }

    @Test
    fun championsPlusAndMinusActivateOnlyTheOppositeAbility() {
        val active = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Plus", 1 to "Pressure"),
            activeOpponentPokemon = effectSources(0 to "Minus", 1 to "Pressure"),
        )
        val sameAbility = resolveActiveBattleAbilityEffects(
            battleType = "DOUBLE",
            calculationDirection = "OWN_TO_OPPONENT",
            ownSlot = 0,
            opponentSlot = 0,
            activeOwnPokemon = effectSources(0 to "Plus", 1 to "Plus"),
            activeOpponentPokemon = emptyMap(),
        )

        assertTrue(active.attackingPlusMinus)
        assertFalse(sameAbility.attackingPlusMinus)
    }

    @Test
    fun activeBattleSlotsNeverScanBenchPokemon() {
        val doubles = BattleCalculationState(
            battleType = "DOUBLE",
            ownSlot = 3,
            opponentSlot = 2,
            directHud = BattleDirectHudState(
                ownSlots = listOf(0, 1),
                opponentSlots = listOf(2, 4),
            ),
        )

        assertEquals(listOf(3, 0), activeBattleSlots(doubles, teamSize = 6, ownSide = true))
        assertEquals(listOf(2, 4), activeBattleSlots(doubles, teamSize = 6, ownSide = false))
        assertEquals(
            listOf(3),
            activeBattleSlots(doubles.copy(battleType = "SINGLE"), teamSize = 6, ownSide = true),
        )
    }

    @Test
    fun hudPresetSelectionReplacesTheCurrentManualOverrideAndUsesThePresetMove() {
        val manual = OpponentManualOverride("old", StatFields(), null, null)
        val state = BattleCalculationState(
            direction = "OPPONENT_TO_OWN",
            opponentSlot = 2,
            selectedPresetId = "old",
            selectedMoveId = "Old Move",
            opponentManualOverrides = mapOf(2 to manual, 4 to manual),
        )
        val statusMove = MoveValue(EntityValue("move.protect", "Protect", "守住", "move"), basePower = 0)
        val damageMove = MoveValue(EntityValue("move.thunderbolt", "Thunderbolt", "十万伏特", "move"), basePower = 90)
        val preset = OpponentPreset(
            profileId = "bulky",
            profileName = "常规耐久",
            source = "OPEN_SOURCE_PRESET",
            level = 50,
            statPoints = StatFields(),
            actualStats = StatFields(),
            statAlignment = null,
            ability = null,
            item = null,
            moves = listOf(statusMove, damageMove),
        )

        val changed = applyOpponentPresetSelection(state, preset)

        assertEquals("bulky", changed.selectedPresetId)
        assertEquals("bulky", changed.opponentPresetIds[2])
        assertEquals("Thunderbolt", changed.selectedMoveId)
        assertFalse(changed.opponentManualOverrides.containsKey(2))
        assertTrue(changed.opponentManualOverrides.containsKey(4))
    }

    @Test
    fun opponentPresetSelectionIsRememberedPerPokemonAndSurvivesPersistence() {
        val first = BattleCalculationState(opponentSlot = 0)
            .withOpponentPreset("fast-attacker")
        val second = first.withOpponentSlot(1)
            .withOpponentPreset("bulky-support")

        assertEquals("fast-attacker", second.withOpponentSlot(0).selectedPresetId)
        assertEquals("bulky-support", second.withOpponentSlot(0).withOpponentSlot(1).selectedPresetId)

        val restored = BattleCalculationState.fromJson(second.toJson())
        assertEquals("fast-attacker", restored.withOpponentSlot(0).selectedPresetId)
        assertEquals("bulky-support", restored.withOpponentSlot(1).selectedPresetId)
    }

    @Test
    fun deletingAUserPresetClearsEverySessionReferenceToIt() {
        val deletedOverride = OpponentManualOverride("user.deleted", StatFields(), null, null)
        val retainedOverride = OpponentManualOverride("user.retained", StatFields(), null, null)
        val state = BattleCalculationState(
            opponentSlot = 2,
            selectedPresetId = "user.deleted",
            opponentPresetIds = mapOf(
                0 to "user.deleted",
                2 to "user.deleted",
                4 to "user.retained",
            ),
            opponentManualOverrides = mapOf(
                0 to deletedOverride,
                1 to deletedOverride,
                4 to retainedOverride,
            ),
        )

        val cleaned = removeOpponentPresetReferences(state, "user.deleted")

        assertEquals(null, cleaned.selectedPresetId)
        assertEquals(mapOf(4 to "user.retained"), cleaned.opponentPresetIds)
        assertEquals(setOf(4), cleaned.opponentManualOverrides.keys)
    }

    @Test
    fun legacySelectedPresetMigratesToTheCurrentOpponentPokemon() {
        val restored = BattleCalculationState.fromJson(
            JSONObject()
                .put("opponentSlot", 3)
                .put("selectedPresetId", "legacy-bulky"),
        )

        assertEquals("legacy-bulky", restored.opponentPresetIds[3])
        assertEquals("legacy-bulky", restored.withOpponentSlot(3).selectedPresetId)
    }

    @Test
    fun panelCalculationOnlyChangesCanRefreshWithoutRebuildingControls() {
        val session = BattleSession(
            sessionId = "battle-test",
            createdAt = "now",
            previewCapturedAt = "preview",
            selectedOwnTeamId = "team",
            opponentTeam = emptyList(),
        )
        val calculationOnly = session.copy(calculation = session.calculation.copy(
            selectedMoveId = "Thunderbolt",
            weather = "Rain",
            terrain = "Electric",
        ))

        assertTrue(isBattlePanelCalculationOnlyChange(session, calculationOnly))
        assertFalse(isBattlePanelCalculationOnlyChange(session, calculationOnly.copy(
            calculation = calculationOnly.calculation.copy(ownSlot = 1),
        )))
        assertFalse(isBattlePanelCalculationOnlyChange(session, calculationOnly.copy(
            selectedOwnTeamId = "other-team",
        )))
    }

    @Test
    fun aNewTeamPreviewInvalidatesThePreviousBattleSession() {
        val filesDir = Files.createTempDirectory("team-preview-reset").toFile()
        try {
            val battleDirectory = filesDir.resolve("battle-session").apply { mkdirs() }
            val previousSession = battleDirectory.resolve("current-battle-session.json").apply {
                writeText("old battle state")
            }

            replaceCurrentTeamPreview(filesDir, "new preview")

            assertFalse(previousSession.exists())
            assertEquals("new preview", battleDirectory.resolve("current-team-preview.json").readText())
        } finally {
            filesDir.deleteRecursively()
        }
    }

    @Test
    fun hudLaunchClearsOnlyTransientBattleState() {
        val filesDir = Files.createTempDirectory("hud-launch-reset").toFile()
        try {
            val battleDirectory = filesDir.resolve("battle-session").apply { mkdirs() }
            battleDirectory.resolve("current-battle-session.json").writeText("old battle state")
            battleDirectory.resolve("current-team-preview.json").writeText("old preview")
            val savedTeam = filesDir.resolve("saved-teams/team.json").apply {
                parentFile?.mkdirs()
                writeText("saved team")
            }

            clearTransientBattleState(filesDir)

            assertFalse(battleDirectory.resolve("current-battle-session.json").exists())
            assertFalse(battleDirectory.resolve("current-team-preview.json").exists())
            assertEquals("saved team", savedTeam.readText())
        } finally {
            filesDir.deleteRecursively()
        }
    }

    private fun battlePreset() = OpponentPreset(
        profileId = "test", profileName = "测试", source = "OPEN_SOURCE_PRESET", level = 50,
        statPoints = StatFields(), actualStats = StatFields("100", "100", "100", "100", "100", "100"),
        statAlignment = null, ability = EntityValue("ability.test", "Test Ability", "测试特性", "ability"),
        item = null, moves = listOf(move("Flamethrower")),
    )

    private fun battleRequest(
        state: BattleCalculationState,
        own: PokemonConfig = pokemon(listOf(move("Flamethrower"))),
        opponent: EntityValue = EntityValue("species.test", "Test", "测试", "species"),
        preset: OpponentPreset = battlePreset(),
        attackingPlusMinus: Boolean = false,
    ): JSONObject {
        val effects = resolveActiveBattleAbilityEffects(state.battleType, state.direction, state.ownSlot,
            state.opponentSlot, emptyMap(), emptyMap()).copy(attackingPlusMinus = attackingPlusMinus)
        return JSONObject(assembleBattleDamageRequest(
            state = state, own = own, opponent = opponent,
            ownCondition = state.ownCondition(), opponentCondition = state.opponentCondition(),
            preset = preset, legalMoves = preset.moves, activeAbilityEffects = effects,
            legalMovePoolVersion = "test", legalMovePoolSource = "test", legalMovePoolDataDate = null,
        ))
    }

    private fun pokemon(moves: List<MoveValue>) = PokemonConfig(
        species = EntityValue("species.test", "Test", "测试", "species"),
        level = 50,
        actualStats = StatFields("100", "100", "100", "100", "100", "100"),
        statPoints = StatFields(),
        ability = EntityValue("ability.test", "Test Ability", "测试特性", "ability"),
        item = null,
        moves = moves,
    )

    private fun move(id: String) = MoveValue(EntityValue("move.$id", id, id, "move"))
}
