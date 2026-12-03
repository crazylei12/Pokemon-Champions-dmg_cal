# 2026-12-02 Champions 1.3.0 上游资源同步

## 设备接入后的 v20 核对结果（当前状态）

2026-12-03 的后续资源来源锁、推荐配置与图标维护见 [后续记录](game_resource_update_2026-12-03_zh.md)；本文保留 12 月 2 日同步过程与设备验收结果。

手机 `6465e08` 的游戏为 1.3.0（4101）。已取得并核对 Master Data v20 的 personal、waza、waza_learn、tokusei、item、seikaku、type、text_join；原始表只保留在仓库外，八表 SHA-256 记录在 `tools/team-code-resolver/data/champions-master-data.v20.provenance.json`。

- 已新增独立 v20 版本化目录和数字映射，保留 v18 文件及其既有编号含义：428 个形态、522 个当前开放招式、228 个特性编号、178 个道具、25 个性格、18 种对战属性。招式映射含历史兼容项，共 536 个编号。
- 已核对三种超级米立龙的属性、种族值、特性及形态编号；`978:3/4/5` 分别对应三种 Mega，特性 320 为 Special Order，道具 2649 为 Tatsugirinite，2567 为 Heatranite。
- 运行时合法招式池现以 v20 的精确形态学习表为准，不再把临时 Showdown 增量叠入。相对旧 v18 客户端学习表，47 个形态共增加 48 条关系、无删除；与上一阶段临时补充后的可选池一致。
- `clientMappingVerified=true`、`verifiedClientMD=20`、`pendingMasterDataVersion=null`。命名补充表保留为历史审计，不再代表待确认映射。
- 客户端 PP 单独导出为 `gamePP`，保留计算库 `basePP`；命中率 101 归一为必中，动态威力哨兵值保留为来源字段，不覆盖计算库的动态招式算法。
- 数据和客户端映射校验已完成；这不表示新事件机制已经在伤害内核实现，下面“计算边界”仍有效。

### 验证与设备边界

`npm.cmd test` 通过 66 项引擎/目录测试与 10 项队伍码测试；Android 单元测试 165 项，0 失败、0 错误、0 跳过。独立代码审查核对了八表哈希、全部形态参数/学习表及旧编号兼容性。

构建了 arm64-v8a、x86_64 两个独立 ABI 调试包。手机仅安装隔离验收包 `com.crazylei12.pokemonchampionsassistant.debug.v20qa`（1.1.14-debug/19）；原正式包 1.1.11/16 及旧 debug 包保留。未发布正式 APK。

在隔离包正常入口查询公开码 `A4RBRNN9YE`，官方返回 11200；本次在线查询、服务器返回六成员及保存重读验收未通过。未改变认证参数或绕过认证。PS 界面输入受到中文输入法转换影响，未保存该文本，不将它计作设备保存验收。新版队伍预览 ROI、共享图形态识别和新机制实战仍待后续验证。

下文记录设备接入前的第一阶段结果；其中“v20 待确认/不安装”仅描述当时状态，以上本节取代这些当前状态结论。

## 第一阶段：来源与版本边界

仅更新 Android 标准版 `main`，不安装、不发布 APK。Showdown 固定提交为 `fa76963dc18f29769c412915476caec2864aff5a`；`@pkmn/dex`、`@pkmn/mods` 同步为 `0.11.0`。独立 damage-calc 上游 HEAD 仍为 `a47b552c30c132c692c57e848691ffebaf17639b`，子模块源码与机制实现保持未修改。

官方接口以 `clV=1.3.0` 返回成功，并报告 Master Data `v20`。用户明确暂缓设备步骤；此次没有取得经过客户端交叉校验的新原始表。因此保留原 v18 来源哈希、客户端目录和队伍码数字映射，新增 `champions-upstream-update.json` 仅作为**命名实体补充**。该表明确记录 `clientMappingVerified=false`、`pendingMasterDataVersion=20`，不把 Showdown 编号冒充已验证客户端数字 ID。旧队伍码保护保持原样，新编号仍会要求更新数据后再保存。

## 已同步的命名实体

- 新增 32 个上游合法物种/形态条目。数量包括米立龙颜色、Mega 及 `Greninja-Bond` 模拟器身份，不等同官方新增物种数。
- 三种超级米立龙：龙/水，种族值 68/65/90/135/125/92，特性 `Special Order`；中文目录采用当前 52poke「特级」，保留「特上」等检索别名，客户端 OCR 名称待设备复核。
- 超级席多蓝恩：火/钢，种族值 91/120/106/175/141/67，默认特性改为遇水凝固。
- 新开放 12 项道具：胆怯球、突击背心、讲究头带、讲究眼镜、火焰宝珠、剧毒宝珠、模仿香草、弱点保险，以及席多蓝恩、米立龙、拉帝兄妹进化石。
- 新开放 10 个招式：纹理、纹理２、捏碎、描绘、巨龙威能、洁净光芒、熔岩风暴、薄雾球、上菜、雷电囚笼。
- 学习关系按新旧 Showdown 明确差异增补，同时保留客户端精确形态基线；流星突刺已存在的客户端关系不重复统计为缺失。
- 运行时合法招式池版本同时包含客户端学习表哈希和固定 Showdown 提交，避免新旧增量共用同一版本标记。
- 更新刺耳声、金属音、钢翼、冰息及岩崩命中率和上游招式标签。岩崩畏缩概率由最新 Showdown 元数据记录，助手不模拟随机畏缩过程。

## 计算边界

此次同步的是物种、特性身份、招式、道具及可选池，不把 Showdown 对战模拟器的事件函数移植为本地伤害内核补丁。

- `Special Order` 登场后的强化通过当前能力等级输入；计算不会在已有 `spa=+1` 上再自动叠加一次。
- 引火跨 Mega 保留、坚毅穿替身、毒暴走在新规则下的 2 倍等事件/机制更新，不能因为名称或目录已更新就声称独立计算器已经实现。特别是当前 damage-calc 的毒暴走仍沿用其上游倍率；这项与客户端和内核升级一并待复核。
- 原有当前状态、天气压制、化学变化气体及重定向转换保持不变。不恢复之前删除的队友场地机制补丁。

## 图标与识别

目录扩展到 391 个选择实体。更新 PokeAPI 已调整的目录位置，使用树 SHA 逐级获取完整索引，拒绝截断树；不再使用无效的 `master:path` 树请求。支持新的 WebP 兜底资源。52poke 媒体请求携带站内 Referer，避免公开图像的正常下载被拒绝。

补齐新形态普通/闪光图标，并纠正 Mega Z 被旧后缀推断误用普通形态的问题。当前 52poke 的三种超级米立龙使用同一张公开 Mega 菜单图；这里只证明实体有模板，不声称能从该共享图辨别姿势。多边兽Ｚ暂用 PokeAPI Scarlet/Violet 兜底图，需新版队伍预览样本验证。

按既有 `refresh-catalog-features.py` 流程重建 catalog 特征并逐字节保留 366 条私人标注特征。原始私人截图不在本工作树，当前准确率结论清空；覆盖率、结构测试或私人特征保留均不替代新版实际识别验收。

## 重建入口

```powershell
node tools/generate-champions-snapshot.mjs <固定提交且干净的Showdown检出>
node tools/sync-champions-upstream.mjs <同一个Showdown检出>
node tools/android/prepare-champions-calc.mjs
node tools/localization/sync-zh-hans.mjs
node tools/pokemon-icons/sync-pokemon-icons.mjs --download
python tools/android/refresh-catalog-features.py
npm.cmd test
python tools/android/test_catalog_features.py
powershell -NoProfile -ExecutionPolicy Bypass -File tools/android/run-gradle.ps1 :app:testDebugUnitTest
```

补充表以其 `baselineRevision` 为增量起点，保留旧客户端的精确形态差异。以后取得 v20 客户端完整表时，应重新生成和审计版本化客户端表，消除已被客户端证实的补充项，而不是把 v20 内容写进 v18 文件。

## 第一阶段原待办及当前剩余验收

1. **全表核对已完成**：v20 的 personal、waza、waza_learn、tokusei、item、seikaku、type、text_join 八表、来源哈希及数字 ID 已核对；不再列为待获取数据。Special Order 的游戏内中文显示/OCR仍需独立验收。
2. 用有效旧码、新实体码完成实际协议、六成员解析、保存及重新读取验收。
3. 核查新版队伍预览 UI/ROI，采集新实体与共享图形态的普通/闪光样本并重新评估识别。
4. 对上述新机制逐项验证；按单独发版请求构建和安装正式 APK。此前隔离 QA 调试包已构建并安装，不代表正式发布或上述设备验收通过。

## 本地验证结果

- `npm.cmd test`：66 项引擎/目录/图标回归及8项队伍码回归通过，另包含类型、版本和第三方声明检查。
- vendored TypeScript `tsc.cmd -p tsconfig.json --noEmit`：通过。
- `python tools/android/test_catalog_features.py`：2项通过；782条目录特征覆盖391实体的普通/闪光，另保留366条私人记录。
- Android `:app:testDebugUnitTest --rerun-tasks`：164项，0失败、0错误、0跳过。编译仅有原代码的弃用警告。
- 快照生成器在独立副本执行 BASELINE/MODIFIED/ROLLBACK，回滚后恢复原文件哈希和原字段输出，实际工作树保留更新版本。
- 独立只读代码审查对照固定上游：新增32形态学习表及招式/道具可用性、招式参数未发现差异；未发现客户端映射污染。

## 来源

- [Showdown 1.3.0 数据](https://github.com/smogon/pokemon-showdown/commit/273d6e76726565894ff34b7f5f494515ad525878)
- [Showdown 特性更新](https://github.com/smogon/pokemon-showdown/commit/a3f2e8ad35c0eba853663ab22cb4ea76b814322e)
- [官方平衡公告](https://champions-news.pokemon-home.com/en/page/877.html)
- [特级名称参考](https://wiki.52poke.com/wiki/%E7%89%B9%E7%BA%A7%EF%BC%88%E7%89%B9%E6%80%A7%EF%BC%89)
