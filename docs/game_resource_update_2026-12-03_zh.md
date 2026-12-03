# 2026-12-03 资源与维护文档跟进

## 本次范围

完成上次检查清单第 3、4 项：多边兽Ｚ Champions 普通/闪光头像、图标 catalog 与识别特征；上游快照、推荐配置、来源声明和过期维护说明。仅 Android 标准版 `main`；不发版、不构建或安装 APK。毒暴走、引火跨 Mega 与坚毅穿替身不属于此次实现；线上队伍码及新版 UI/识别实机验收仍保留待办。

## 来源锁与配置

- Showdown：`fa76963dc18f29769c412915476caec2864aff5a` → `3d2b7c4d040a68d4c7790ba594699fa02ccbf070`，`@pkmn/dex` / `@pkmn/mods` 仍为 0.11.0。重建 snapshot 与命名审计补充表，纳入形态学习表继承整理和引火 condition 元数据变化。
- damage-calc：`a47b552c30c132c692c57e848691ffebaf17639b` → `eb9c8c198f731a7ba12f1a2d0453d23e03b0869f`。该提交仅修改七份推荐配置文件；`git diff a47b552 eb9c8c1 -- calc` 为空。Champions 推荐配置 428 → 449 条、配置覆盖物种/形态分组 157 → 166；选择实体仍为 391。
- 客户端目录与数字映射保持已核验 v20 不变：428 形态、522 个开放招式、536 个兼容招式编号、228 个特性编号、178 个道具、25 个性格、18 种对战属性。新推荐配置仍由客户端精确学习表及特性池校验，非法源招式保留排除记录，不扩大合法池。
- Showdown 的完整对战脚本、ladder 配置不是本地元数据消费者，不复制其事件执行函数。快照版本更新不等于本地实现 Fire Boost 状态。

## 独立机制扩展兼容审计

扩展版本 1.0.0 → 1.0.1，兼容 Git revision 改为上述新 damage-calc 提交。先检查整个 `calc/` 无差异，再逐项核对兼容清单：

| 类别 | 规则 | 本次处置 |
|---|---|---|
| rules | aura-break、ally-battery、ally-power-spot、ally-steely-spirit、flower-gift、ruin-field、partner-unnerve | 上游未新增实现；全部保留原注入，接入点与倍率/取整位置不变 |
| native | fairy-dark-aura、friend-guard、holder-steely-spirit、punk-rock、air-balloon、normal-gem、automatic-terrain-seeds | 原生实现未变；不重复注入 |

目标模块规范化 SHA-256 保持不变：

- champions：`d93f27bf742c55e8feb8faca967402329eedd810bbc8681f49e111499658f3bb`
- field：`d267150d310cbafd63c4356c5aebfe179540f92a4e5ce6de0af07e590cd186bc`

保留 revision、源摘要、唯一接入点和双模块加载门禁，执行兼容性及原生对照/行为测试。子模块源码保持干净；引擎标签为 `pokemon-champions-smogon-0.12.0-eb9c8c1+champions-20261203`。

## 图标与特征

- 多边兽Ｚ普通图改为 `wiki52poke-champions-sprites`，闪光图改为 `wiki52poke-champions-shiny-sprites`。新下载文件与上游指纹核验：普通 SHA-1 `289f584bf65fe83723bac8ba26280b8a43e93c54`；闪光 SHA-1 `ee09a7fcce1fcc902bed69c6046796c07b4949ac`。
- catalog 同步上游 Mega 图像文件重命名后的 URL；没有把 URL 变化宣称为图像内容或形态辨识能力变化。
- 391 个实体均有 Champions 普通/闪光模板：`fallbackUsed=0`、`unmapped=0`、`shinyMissing=0`、`userTemplateRequired=0`。
- 重建 782 条 catalog 特征，逐字节保留 366 条历史标注特征；总计 1148。新增回归验证多边兽Ｚ两条编译特征都使用 Champions 来源，不仅验证 catalog 字段。
- 私人原始截图仍不在工作树；当前真实截图准确率未重评估，元数据 `verification=null`。三种超级米立龙共享模板、真实新版 ROI 和混淆形态仍需实机样本。PNG 缓存按项目约定忽略，不提交。

## 文档修订

维护入口和队伍码契约统一为当前游戏 1.3.0 / Master Data v20，示例指向 v20 文件；保留旧 v18 来源和兼容文件。12 月 2 日全表获取待办改为已完成，并保留线上导入、中文显示/OCR、新版识别与新机制待验收项；9 月审计文档明确历史口径。更新第三方来源声明、引擎接口当前来源锁及独立扩展说明。

## 验证

- 更新前原 6 项十二月测试通过；新快照、图标、449 配置断言在旧资源上失败，再随资源更新通过。
- Python 新图标特征回归在旧二进制上出现预期 1 项失败（其余 2 项通过）；新二进制 3 项全通过。
- `npm.cmd test`：71 项引擎/数据/兼容性测试、10 项队伍码离线测试全通过，含 TypeScript、应用版本、目录与第三方声明检查。
- `python tools/android/test_catalog_features.py`：3 项全通过。
- `powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools/android/run-gradle.ps1 :app:testDebugUnitTest --rerun-tasks`：172 项，0 失败/错误/跳过。
- `git diff --check` 通过；未改客户端 v20 数字目录、来源哈希或认证参数。以上离线验证不替代线上及实机验收。

## 后续更新提示

```text
以当前main来源锁为基线维护Android标准版。更新Showdown元数据和damage-calc推荐配置时保留客户端v20精确目录；先审计calc源码、rules/native、摘要与接入点再调整独立扩展兼容清单。刷新catalog后重建目录特征并逐字节保留历史标注特征；原截图缺失时不声称识别准确率通过。执行npm test、Python特征测试、Android单测和diff检查，分开记录未完成的机制、线上导入及设备识别验收。
```

## 来源

- [Showdown 固定版本](https://github.com/smogon/pokemon-showdown/commit/3d2b7c4d040a68d4c7790ba594699fa02ccbf070)
- [damage-calc 配置更新](https://github.com/smogon/damage-calc/commit/eb9c8c198f731a7ba12f1a2d0453d23e03b0869f)
- [多边兽Ｚ普通图](https://wiki.52poke.com/wiki/File:Champions_0474_Sprite.png)、[闪光图](https://wiki.52poke.com/wiki/File:Champions_0474_s_Sprite.png)
