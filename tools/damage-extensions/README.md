# Champions 独立机制扩展

版本与兼容源摘要见 `compatibility.json`。本扩展由 Android 资源构建调用，离线打入 `damage-engine.js`；直接使用未打包的上游计算器仍然是原生行为。

当前兼容版本 1.0.1：2026-12-03 固定至上游 `eb9c8c198f731a7ba12f1a2d0453d23e03b0869f`。与上一固定版 `a47b552` 对照，`calc/` 全目录无变化，仅推荐配置更新；`rules` / `native` 无新增原生覆盖，两个目标源摘要与唯一接入点保持不变。完整行为及兼容门禁测试继续执行，不仅更新 revision 标签。

## 边界

- 仅转换构建进程内存中的 Champions mechanics / Field 模块，不写入上游源码或 dist。
- 补充气场破坏、队友蓄电池/能量点/钢之意志、花之礼、四灾场上条件、队友紧张感。
- 威力、攻击、防御和最终伤害各自在原公式位置处理，沿用上游定点倍率与取整；不对最终伤害简单乘倍率。
- 妖精/暗黑气场、友情防守、钢之意志持有者、庞克摇滚、气球、一般宝石和场地种子保留上游实现。
- 上场来源、阵营、化学变化气体、护具和有效天气继续由现有 Android 派生层/适配层处理；后排不参与。
- 场地种子仍自动加级，输入已包含其效果时需移除已消耗种子。

## 构建与校验

```powershell
npm.cmd run android:assets
npm.cmd test
powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools/android/run-gradle.ps1 :app:testDebugUnitTest --rerun-tasks
```

构建先核对上游实际 Git revision，再要求两个目标模块都被加载，规范化 CRLF 后的 SHA-256 与兼容清单一致，每个接入点恰好出现一次。源变化、重复注入、入口改名或被移除都会报错。`getEngineInfo().mechanicsExtension` 提供实际打包的扩展版本与上游基线。

## 上游升级流程

1. 更新上游固定版本，运行 `android:assets`。兼容性报错是预期的审计入口，而不是删除扩展的理由。
2. 对照 `rules` / `native` 逐项检查新版上游；已原生实现的规则删除对应注入，保留该规则的行为测试，避免双重叠加。
3. 对仍缺失的规则适配接入点，检查倍率位置、取整与克隆行为；审查完整公式变化，不只替换摘要。
4. 更新兼容摘要、上游 revision、扩展版本和内核原生对照测试的固定 revision；更新桥接层的内核版本标签。
5. 运行完整 npm 与 Android 单测，通过后重新生成资源并提交。未通过时保持构建失败，不发布旧资源冒充新版。

可复用升级任务提示：

```text
升级伤害计算内核时保留 tools/damage-extensions 独立扩展。逐项审计 compatibility.json 的 rules/native；对新版原生实现移除重复注入但保留行为断言；对缺失规则适配定点取整位置和唯一接入点。禁止只刷新摘要绕过审计。验证源变更/重复接入/入口消失会阻止构建；运行 npm test 和 Android 单测，检查上游工作树干净，更新扩展版本和 engineInfo 后提交。
```
