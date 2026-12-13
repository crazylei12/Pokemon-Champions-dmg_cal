# OCR 与伤害计算器接口说明

本接口位于 `src/damage`，作用是把 OCR、用户修正、队伍模板合并后的结构化数据传给伤害计算器，并把计算结果整理成 GUI 可直接展示的数据。

## 1. 输入接口

业务层只调用：

```ts
import {createDefaultDamageEngine} from '../src/damage';

const result = createDefaultDamageEngine().calculate(request);
```

`request` 类型是 `DamageRequest`。OCR 不应直接把中文字符串传进来，而是先经过名称映射，变成 `EntityRef`：

```ts
{
  entityType: 'species',
  canonicalId: 'species.pikachu',
  showdownId: 'Pikachu',
  displayName: '皮卡丘',
  originalText: '皮卡丘',
  confidence: 0.94,
  source: 'ocr'
}
```

第一版需要填：

- `calculationDirection`: 计算方向，`OWN_TO_OPPONENT` 表示我方输出，`OPPONENT_TO_OWN` 表示我方承伤。
- `attacker`: 当前攻击方配置。方向为我方输出时是我方完整配置；方向为我方承伤时是由对方身份、对方攻击模板和用户选择的对方招式合成出的攻击方配置。
- `defenderIdentity`: OCR 或用户选择确认的防守方身份，至少要有物种/形态。方向为我方承伤时，防守方可以是我方完整配置。
- `defenderProfileSet`: 防守方候选配置列表，例如无耐久、常规耐久、极限耐久、用户现场编辑配置。方向为我方输出时主要用于对方防守假设。
- `attackerProfileSet`: 可选。方向为我方承伤时，用于描述对方攻击候选配置，例如无攻击投入、常规攻击、极限物攻、极限特攻、用户现场编辑配置。
- `moveSelection`: 计算一个招式还是攻击方全部招式。方向为我方承伤时，主结果应使用用户从对方合法招式池中选择的一个招式。
- `battle`: 单打/双打、天气、场地、墙、守住、帮助、隐形岩、会心，以及妖精气场/暗黑气场等全场条件。
- `calculationMode`: 精确计算、模板计算、模板对比或包络输出。

范围伤害根据招式自身的目标类型与 `battle.battleType` 自动计算，不再接收全局 `battle.isSpreadMove` 或逐招式 `isSpreadMoveOverride` 强制覆盖。旧 JSON 即使残留这些字段也会被忽略；旧对局状态中的 `spread` 字段在读取后不再保存。单体招式在双打中不因此减伤，范围招式仍由内核自动应用双打修正。当前不根据实际存活目标数量豁免范围减伤，也未新增目标数量设置。

当前代码里的字段名仍然是 `attacker` / `defender`，业务层不能再假设 `attacker` 一定是我方。后续类型扩展时建议显式加入 `calculationDirection`、`attackerSide`、`defenderSide`，让 GUI 能清楚标记结果方向。

我方承伤方向还需要额外的招式来源信息：

```ts
moveSelection: {
  mode: 'ONE_MOVE',
  moveId: 'move.waterfall',
  source: 'OPPONENT_LEGAL_MOVE_POOL',
  legalMovePoolVersion: 'champions-2026-06-30'
}
```

约束：

- `moveId` 必须来自数据模块中该对方宝可梦在当前规则集下的合法招式池。
- 我方保存队伍中的招式属于用户已确认的当前实际配置，应直接作为 `OWN_BUILD` 使用；即使静态 Champions 招式池暂未收录，也不能在进入伤害计算前将它删除。
- 如果用户临时手动添加数据库缺失的招式，接口可以接收，但必须带 `MANUAL_OVERRIDE` 来源并输出 warning。
- 伤害引擎不负责猜测对方本回合真实点击了哪个招式，只计算用户明确选择的对方招式。

Android 对战层会从 HUD 当前上场位置自动汇总特性：任一方的妖精气场或暗黑气场分别写入 `battle.isFairyAura` / `battle.isDarkAura`；防守方同侧的另一只宝可梦拥有友情防守时，写入 `battle.defenderSideConditions.friendGuard`。单打不会生成友情防守队友修正，后排宝可梦也不会参与这些判断。

Pokemon Champions 的最终面板能力值使用 `actualStats` 字段。OCR 导入我方保存队伍时，应优先填这个字段：

```ts
{hp: 189, atk: 141, def: 90, spa: 63, spd: 84, spe: 167}
```

如果后续来源能稳定提供 Stat Points，也可以作为可选字段传入 `statPoints`，键名推荐用：

```ts
{hp: 1, atk: 0, def: 0, spa: 32, spd: 0, spe: 32}
```

兼容外部预设时也可以传旧缩写：

```ts
{hp: 1, sa: 32, sp: 32}
```

适配层会把 `statPoints` 转换成 Smogon Champions 模式需要的 `evs` 输入；如果传入 `actualStats`，则会转换成一次性的能力值覆盖来计算。

## 2. 输出接口

返回值类型是 `DamageCalculationResult`，GUI 主要读取：

- `calculationDirection`: 当前结果方向，用于显示“我方输出”或“我方承伤”。
- `attackerSummary`: 当前攻击方摘要。
- `defenderIdentity`: 当前防守方身份。
- `selectedDefenderProfile`: 当前选中的防守模板。
- `selectedAttackerProfile`: 可选，当前选中的对方攻击模板。
- `moveResults`: 每个招式的展示结果。
- `warnings`: 输入缺失、未应用自定义条件、未知物种、未知招式或非法敌方招式等提示。

每个 `MoveDamageResult` 包含：

- `moveName`: GUI 展示的招式名。
- `moveSource`: 招式来源，例如我方配置、对方合法招式池、预设配置或临时手动覆盖。
- `selectedProfileRange`: 当前选中模板下的伤害范围。
- `profileRanges`: 每个防守模板的伤害明细。
- `envelopeRange`: 所有纳入包络模板的总最小/最大范围。
- `koSummary`: OHKO、2HKO 等击杀结论。
- `assumptions`: 本次结果基于哪些假设。

GUI 最常用字段：

```ts
moveResult.moveName
moveResult.moveSource
moveResult.selectedProfileRange.minPercent
moveResult.selectedProfileRange.maxPercent
moveResult.koSummary.text
moveResult.assumptions
```

`selectedProfileRange.description` 保留了底层计算器的完整英文描述，可用于调试或高级详情页；正式 GUI 可以优先使用百分比字段自行排版。

## 3. 当前边界

- 这层只接受已经确认或已经归一化的实体 ID，不负责 OCR 识别本身。
- 这层只验证和计算“用户选择的对方招式”是否能被数据模块和计算核心识别，不负责判断对方是否真的会使用该招式。
- `customFlags` 会原样保留在请求中，但当前适配器不会应用，会返回 `CUSTOM_FLAGS_NOT_APPLIED` warning。
- `actualStats` 会被转换成一次性的 base-stat override，用于让底层计算器接近指定实际能力值；OCR 保存队伍时优先使用 `actualStats`，`statPoints` 只作为可选校验/导入字段。
- 防守方没有配置时，适配器会生成一个空的 `MANUAL_CURRENT` 模板，保证 GUI 能得到明确 warning 而不是直接崩溃。
- 如果方向为我方承伤但没有选择对方招式，接口应返回明确输入错误或 warning，GUI 不能展示一个没有招式前提的承伤结果。

## 4. 2026-12-02 内核升级

- 标准版使用 @smogon/calc 0.12.0，上游固定提交 a47b552c30c132c692c57e848691ffebaf17639b（2026-11-29）。
- 删除 tools/android/smogon-champions-field-ability-patch.mjs 及构建插件。Champions 伤害公式与 Field/Side 模型直接使用上游实现，不再注入本地机制补丁。
- 保留 DamageEngineFacade、中文 ID、实际能力值和 Android JSON 接口；保留 prepare-champions-calc.mjs 的客户端 v18 物种/招式/道具/特性目录兼容层。此次不是客户端名单或 Showdown 快照升级。
- 行为以本次固定的上游为准：场地种子在对应场地自动增加一级能力等级，并与输入 statStages 叠加。若输入已计入种子效果，应移除已消耗的种子，避免再次触发。
- 删除的机制补丁包括队友 Battery/Power Spot/Steely Spirit/Flower Gift、气场破坏、灾祸场地及队友紧张感修正；这些条件的接口字段仍兼容旧请求，但当前上游 Champions 内核不应用相应额外修正。钢之意志持有者等上游已经实现的效果继续生效。
- 适配层原有天气压制、化学变化气体、重定向及队友优先度保护等请求转换仍保留；不把它们视为本次上游新增功能。
- Showdown 2026-12-02 的 1.3.0 数据和 Special Order 等更新属于另一个仓库；本次固定的独立计算器仍使用旧的超级席多蓝恩/超级米立龙特性定义，且本地 v18 可选名单尚未包含它们。
- 验证：npm test 包含 damage-kernel-regression.test.mjs，直接比较打包引擎与未注入机制补丁的上游计算结果。更新上游时同步调整该测试的固定提交与第三方声明，不恢复已删除的补丁。

随后完成的 1.3.0 命名资源同步已补入新版物种/特性身份和学习关系，仍保持内核未修改。客户端数字映射及新机制的验证边界见 [2026-12-02 同步记录](game_resource_update_2026-12-02_zh.md)。

## 5. 2026-12-03 独立机制扩展恢复

第 4 节是 12 月 2 日升级时的历史状态；其中“队友补丁未应用”的说明由本节取代。

- Android 构建接入项目独立维护的 `tools/damage-extensions`，扩展版本 1.0.0。上游子模块与生成 dist 均保持原样，仅构建内存中的模块被转换并打入离线资源。
- 恢复气场破坏、队友蓄电池/能量点/钢之意志、花之礼、四灾场上修正、队友紧张感。全场来源、当前方向和特性压制继续使用既有 Android 请求转换。
- 妖精/暗黑气场、友情防守及上游已实现的持有者效果不重复注入。气球、一般宝石、庞克摇滚和场地种子保持上游行为；种子仍自动触发并叠加输入等级。
- 完整源摘要、唯一接入点和双模块加载校验阻止扩展在升级时静默失效或重复注入；升级后需要显式审计、适配和更新兼容清单，并非保证任意新版零适配。
- `getEngineInfo().mechanicsExtension` 显示实际打包的扩展版本和上游 revision。直接运行未打包的上游计算器不带扩展。
- 维护与升级步骤见 [独立扩展说明](../tools/damage-extensions/README.md)。

## 6. 2026-12-03 资源跟进（历史来源锁）

- 独立计算器固定为 `eb9c8c198f731a7ba12f1a2d0453d23e03b0869f`，Showdown 元数据快照固定为 `3d2b7c4d040a68d4c7790ba594699fa02ccbf070`；当前客户端目录仍为已核验的游戏 1.3.0 / Master Data v20。
- 此次独立计算器提交只更新推荐配置；`calc/` 全目录相对上一固定版没有差异。扩展 `rules` / `native` 逐项沿用，两个目标模块的规范化 SHA-256 不变，仅将扩展兼容版本更新为 1.0.1 并核验新 Git revision。
- 第 4、5 节保留历史过程；当前使用独立机制扩展，不是“没有机制扩展”的构建。毒暴走、引火跨 Mega 的独立状态及坚毅穿替身仍未由此次资源更新实现；Showdown 事件函数不进入元数据快照。
- 当时引擎标签为 `pokemon-champions-smogon-0.12.0-eb9c8c1+champions-20261203`。资源同步与实机验收分开记录，见 [12 月 3 日维护记录](game_resource_update_2026-12-03_zh.md)。

## 7. 2026-12-13 当前来源锁与状态接口

- damage-calc 固定为 `99d995322262893cbf841b7e11b05c273ea2c807`，Showdown 为 `24c80eefdadc02bbcac1d3a3e69c9f89dad244f7`，`@pkmn/dex` / `@pkmn/mods` 为 0.11.2；独立机制扩展为 1.0.2。引擎标签为 `pokemon-champions-smogon-0.12.0-99d9953+champions-20261213`。
- `battle.attackerSideConditions.fireBoost` 显式映射上游 `Side.isFireBoost`，与当前特性独立，供已触发引火且随后 Mega 改变特性的状态使用。显式 false 清除强化；未提供字段时仅兼容旧 Flash Fire + abilityOn，不把其他特性的 abilityOn 当作引火。
- 毒暴走由上游根据 status=psn/tox 自动应用物理招式 2 倍威力修正。对局 UI 的“中毒/剧毒”写入 psn，足以表达该倍率；不据此模拟剧毒回合递增伤害。
- 引水现在免疫水招式；Special Order 自动给输入特攻等级增加一级并封顶 +6。调用方若已在现场等级中计入入场效果，应避免重复输入；此规则与上游自动场地种子叠加行为一样需明确区分。
- 保留七项独立 rules，审计并更新源码摘要和 Slow Start 引入后的注入锚点。源码保持未修改；客户端 v20 目录未变。完整同步与验证结果见 [12 月 13 日维护记录](game_resource_update_2026-12-13_zh.md)。
