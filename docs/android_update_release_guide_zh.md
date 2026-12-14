# Android 版本、检查更新与发布渠道

日期：2026-12-14

维护约定：此后只维护 Android 标准版（`main`）；鸿蒙版和录屏/回放版均停止维护，不再要求同步修改、测试、构建或发布。旧分支和发布包保留为历史存档。此约定取代旧的多平台、双分支发布要求。

## 1.1.20 标准版发布记录

- 已发布 [v1.1.20](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.20)（版本码 25），优化队伍截图文字识别和选人图标识别。
- 仅提供 Android 13+ 的 [ARM64 APK](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/download/v1.1.20/Pokemon-Champions-Assistant-v1.1.20-arm64.apk)。文件大小、SHA-256、签名和验证范围见 [1.1.20 发布说明](release_1.1.20_public_zh.md)。

## 1.1.19 标准版发布记录（历史）

- 正式版本 **1.1.19 (24)**，仅 Android 标准版 / Android 13+ / ARM64，已完成本轮构建与包级校验。源码以 `v1.1.19` 标签为准。
- 自 1.1.17 后，公开队伍码改由固定 HTTPS 代理查询，业务请求体仅含十位公开码；官方会话由服务端维护，客户端不再打包或读取官方会话种子，不官方直查、不自动重试或回退。
- 1.1.19 仅接受 HTTP 状态匹配的白名单业务错误码：`404 + TEAM_NOT_FOUND` 明确不存在，`502 + UPSTREAM_PROTOCOL_ERROR` 为本次结果无法识别，`503 + SESSION_UNAVAILABLE / SERVICE_BUSY` 分别为维护/繁忙。未知或畸形错误体保守提示，不显示服务器 message、requestId 或原始正文，也不阻断后续手动查询。
- 代理可接触用户提交的公开码及连接信息，不接收截图、本地队伍库或计算数据；不承诺永久在线。旧版私有会话文件可能仍在，但当前查询不读取，停用不等于安全擦除或凭据撤销。
- 公开摘要见 [1.1.19 公开发布说明](release_1.1.19_public_zh.md)。不将私有诊断记录中的设备标识、用户队伍码、内部运维信息或授权值复制到公开发布内容。

| 本轮发布项目 | 当前记录 |
| --- | --- |
| 源码标签 | `v1.1.19` |
| 标准 APK | `Pokemon-Champions-Assistant-v1.1.19-arm64.apk` |
| 大小（字节） | 72,353,561 |
| APK SHA-256 | `35c07bbc32401f47a22e7d1650543aca5a7b8cac6dced5ed6985ea97b20bf202` |
| 生产证书 SHA-256 | `671b45190a9dac81a2747355cb9f10703503f1302eaf3e59582a282dd827eef8` |
| 构建与校验 | 正式 ARM64 构建、自动化测试、lintRelease、APK checker 及依赖审计通过；详情见公开发布说明 |
| 实机边界 | 本轮未进行设备重装或真实队伍码查询，不以历史记录代替本轮验收 |
| GitHub Release | 发布入口见下方链接；公开下载及资产摘要以 GitHub 页面为准 |

首次构建因未加载代理访问授权而失败；加载既有私有输入后通过，未改用空值或跳过授权检查。完整测试结果与边界见 [1.1.19 公开发布说明](release_1.1.19_public_zh.md)。

发布页：[v1.1.19](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.19)；下载：[ARM64 APK](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/download/v1.1.19/Pokemon-Champions-Assistant-v1.1.19-arm64.apk)。

## 历史归档说明

下列旧版本发布、构建和验收记录仅说明当时状态，不代表本轮构建或验收通过。旧版共享会话种子、官方直连、登录和重试说明不适用于当前代理客户端；旧录屏版与 HarmonyOS 记录不代表恢复维护。

## 1.1.17 标准版发布记录（历史）

- 版本 1.1.17 (22)，接入上游计算公式、Showdown 与 @pkmn 0.11.2，推荐配置 453 条；客户端 v20 目录不变。
- 新增对局引火独立增益与中毒条件，验证单双打切换时单体/范围伤害与双方方向；构建、手机验收及产物哈希见 [1.1.17 发布说明](release_1.1.17_zh.md)。
- GitHub 正式 Release 仅提供 ARM64 APK，标签 `v1.1.17`；大小 72,352,841 字节，SHA-256 `C4B6B659B8DB7720ACFBF3D24E19DD4D8AA06F3DE103171EBE3D6995E814486A`。

## 1.1.16 标准版构建历史

- 版本 1.1.16 (21)，正式启用已授权分发的专用查询会话、响应 sid 轮换与私有状态持久化。
- ARM64 正式签名包从 1.1.15 覆盖升级；真实 release 连续直查和 UI 预览通过，未保存或覆盖队伍，未执行完整对战验收。
- 71 项引擎/目录、10 项协议、debug/release 各 187 项 JVM 测试、release lint 与包校验通过；生产依赖审计 0 vulnerabilities。
- 本地产物 `Pokemon-Champions-Assistant-v1.1.16-arm64.apk`，72,334,578 字节，SHA-256 `2D602E51B89D9F39BDC9E98BA4309F801EDDD36EF0500C683CC37A16F01A673F`。
- 本次只做本地提交与 main 合并，不推送、打 tag、上传或创建 GitHub Release。共享会话长期、多安装并发可用性未验证。详见 [1.1.16 发布说明](release_1.1.16_zh.md)。

## 1.1.15 标准版发布记录

- 版本 1.1.15 (20)，同步 v20 目录、独立机制扩展、识别资源与冷启动更新提示。
- 仅上传 ARM64 APK；线上队伍码、识别实机和新机制待验收事项见 [1.1.15 发布说明](release_1.1.15_zh.md)。

## 1.1.14 标准版发布记录

- 版本 1.1.14 (19)，修复双打单体招式误减伤，移除全局范围修正开关、保存状态与请求覆盖字段；AOE 继续自动判断。
- 同一配置覆盖“双打 → 单打 → 双打”往返与两个计算方向；旧对局残留开关不会继续影响伤害。
- 仅上传 `Pokemon-Champions-Assistant-v1.1.14-arm64.apk`，x86_64 仅保留本地。生产签名与包名不变；本次未执行正式 APK 手机安装或完整对战验收。
- 40 项引擎 / 目录、8 项协议、164 项 JVM 测试通过；Release lint 为 0 errors、53 warnings、5 hints。两份签名单 ABI APK 的打包引擎均通过 12 个原生往返请求重放。
- ARM64 大小 72,012,414 字节，SHA-256 `C98A6FA8A3501893DC827C2C9A9B34A07FB558DDED927E4F4C50A52DB7165E01`。
- 完整构建、测试和下载校验见 [1.1.14 发布说明](release_1.1.14_zh.md)。

## 1.1.13 标准版发布记录

- 版本 1.1.13 (18)，恢复当前官方客户端协议下的公开队伍码查询，增加客户端版本核验与重试，并将 sharp 升级至 0.35.5。
- 35 项引擎/目录、8 项协议、162 项 JVM 测试、Release lint、生产签名与包校验通过；生产依赖审计 0 vulnerabilities。
- 仅上传 `Pokemon-Champions-Assistant-v1.1.13-arm64.apk`，72,028,822 字节，SHA-256 `61F683CBFA90BBDB747311FAC990391BF9EFB57CE68554E06C23EAE0D95389FD`；x86_64 仅保留本地。
- MuMu Android 15 已验证取令牌、登录、查询和六成员解码完整链路；正式 APK 未执行安装或完整对战验收。
- 特别感谢 [Pedro Soares（silph-scope.com）](https://silph-scope.com/) 提供相关问题的解决方法与协议参数线索。

## 1.1.12 标准版发布记录

- 版本 1.1.12 (17)，新增 PS 文本导入导出并修正招式、形态、特性目录及计算联动。
- 35 项引擎/目录、8 项协议、158 项 JVM 测试、Release lint、生产签名与包校验通过；生产依赖审计 0 vulnerabilities。
- 仅上传 `Pokemon-Champions-Assistant-v1.1.12-arm64.apk`，72,012,438 字节。
- SHA-256：`632C43749FD7F8887680F170085F88F5385FD29D4CD5B2D2884A37978DEE96AC`。
- 本次未安装正式包或执行完整对战验收；功能基线的调试包手机记录与正式包校验分开说明。
- 完整说明见 [1.1.12 发布说明](release_1.1.12_zh.md)。x86_64 仅保留本地。

## 1.1.11 标准版发布记录

- 版本 1.1.11 (16)，恢复公开队伍码查询，加入手机实机截图和 Google Play 使用条件。
- 仅上传 `Pokemon-Champions-Assistant-v1.1.11-arm64.apk`，71,939,950 字节。
- SHA-256：`9F189976508DF543DD517B6CF6C3CAE8328A2CAFE58BC35BCE2129D1D88B7DE6`。
- 27 项引擎/资源、7 项协议、148 项 JVM 测试、Release lint、签名及包校验通过；生产依赖审计 0 vulnerabilities。
- 正式 1.1.11 包已完成手机覆盖安装、哈希与冷启动验证，手机截图展示队伍码解析成功；未执行完整对战验收。
- 完整说明见 [1.1.11 发布说明](release_1.1.11_zh.md)，源码以同名标签为准。

## 1.1.10 标准版发布记录

- 版本 1.1.10 (15)，仅上传 `Pokemon-Champions-Assistant-v1.1.10-arm64.apk`。
- 大小：71,857,312 字节；SHA-256：`F01901A57E1914AF0F40182728E0795398D1AA8D35B6CBEFBA929CE29092EEF4`。
- 27 项引擎/资源、7 项协议、146 项 JVM 测试、release lint 及签名、包级检查通过，生产依赖审计 0 vulnerabilities。
- 仅标准版参与维护；x86_64 为本地模拟器产物，不上传。未执行真机升级或完整对战验收。
- 完整说明见 [1.1.10 发布说明](release_1.1.10_zh.md)，源码以同名版本标签为准。

## 1.1.9 标准版发布记录

- 本次只发布 `Pokemon-Champions-Assistant-v1.1.9-arm64.apk`，版本 `1.1.9 (14)`。
- 构建提交：`da71d9f09007c82ec77c86dd5b99b908f6c7bdeb`。
- 大小：`71,856,560` 字节；SHA-256：`98CD53660BBC4F806F1C584D7A65B692DBC367D0DBBBB587E8C0FD2408906C4E`。
- 生产证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`。
- 23 项引擎/资源、7 项队伍码离线、145 项 JVM 测试，以及 release lint、签名和包级检查通过；生产依赖审计 0 vulnerabilities。
- 游戏 1.2.0 在线队伍码登录仍返回 1001。本次未执行正式 APK 真机覆盖升级或完整对战验收。
- 完整变化与验证边界见 [1.1.9 发布说明](release_1.1.9_zh.md)。下文旧版本记录作为历史保留。

## 1. 当前实现

Android App 从 `package.json` 读取统一版本：

- `version`：用户可见的语义化版本，例如 `1.0.0`。
- `androidVersionCode`：Android 安装系统使用的正整数，每次发布必须严格递增。

当前正式版本为 `1.1.20 (25)`，本轮构建与包级校验已完成；后续只维护和发布 Android 标准版，正式 Release 提供 ARM64 APK。录屏版与 HarmonyOS 已停止维护，仅保留历史版本。App 设置页会显示这两个值。每次冷启动 App 会在后台检查一次更新，设置页也可主动点击“检查更新”；两种方式均访问下面的发布源：

```text
https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases
```

这里的地址只是 App 的更新来源。它不会修改、替换或新增当前本地仓库的 Git 远端。

## 2. 更新频道

### 稳定版

- 默认频道。
- 查询 GitHub 的 latest release。
- 只接收已发布、非 Draft、非 Pre-release 的正式版本。

### 预览版

- 用户可在设置页手动切换，选择会保存在 App 本机。
- 读取最近的 Releases，同时接受正式版本和标记为 Pre-release 的版本。
- 按语义化版本比较并选择最高版本；Draft 和无法解析的标签不会进入更新候选。

两个频道均在每次冷启动时后台检查一次，也支持手动检查。Activity 重建、切换页面和返回前台不重复启动检查。App 不保存 GitHub Token，更新检查不上传截图、队伍、对局状态或伤害计算输入；独立的用户主动队伍码查询会向固定 HTTPS 代理发送公开码，不上传本地队伍库；用户系统启用 Android 加密云备份时，系统服务可按备份规则同步所选 JSON 数据，这不经过 App 的 GitHub 更新通道。GitHub 公共 REST API 的未认证请求有频率限制，因此不做定时轮询；启动检查遇到网络错误或频率限制时静默结束，用户仍可在设置页手动重试。

## 3. 用户更新流程

冷启动后台检查 → 有新版时首页顶部显示横幅 → 点击弹窗查看完整可滚动的更新说明 → “立即更新”打开浏览器下载标准版 APK（无 APK 时打开对应发布页）。安装由系统确认；“稍后”或返回关闭弹窗后横幅保留。无更新或启动检查失败不弹窗。切换更新频道会清除旧横幅，旧请求结果不会重新显示；手动检查结果可刷新首页提示。

```text
设置 -> 选择更新频道 -> 检查更新
  -> 没有 Release：显示尚未发布
  -> 已是最新版：显示当前版本
  -> 有新版本：显示标签、标题、版本说明和下载入口
```

项目支持两个严格分离的单 ABI 目标：`arm64-v8a` 用于真机和正式 Release，`x86_64` 仅用于 Android Studio 模拟器。正式 Release 只上传 ARM64 APK；不构建 32 位 ARM、x86 或 universal APK。只发布手机版时应使用 ARM64 专用命令，避免额外编译模拟器包。

历史 Release 曾同时提供标准版和录屏版，通过 `config/android-release-variant.txt` 写入构建身份。v1.1.9 只提供标准 APK，更新页面只能提供实际存在的资产。旧录屏版用户安装本包将切换为标准功能集。本包沿用应用 ID 和生产签名，版本码递增；包级验证不等于真机覆盖升级验收。每个实际发布的 APK 均需记录源码、大小、SHA-256、ABI 和签名校验结果。

下载交给系统浏览器，安装交给 Android 系统确认。App 不静默下载、不静默安装；如果 Release 没有 APK，用户仍可打开 Release 页面查看文件和说明。

## 4. 准备新版本

以从 `1.1.19 (24)` 升级到 `1.1.20 (25)` 为例，已更新版本号的工作区跳过 `version:set`：

```powershell
npm.cmd run version:set -- 1.1.20 25
npm.cmd run check
```

`version:set` 会同步修改 `package.json` 和 `package-lock.json`，并拒绝不递增的 `androidVersionCode`。正式构建还需从外部环境提供代理访问授权配置，不得在命令示例、日志、源码或公开文档中填写其值。此应用访问门槛可撤销，但 APK 内凭据可被提取，不能视为强身份认证；代理仍需限流并隔离官方会话。客户端必须验证专用 CA 与服务端身份，不得关闭 TLS 校验、跟随重定向或降级 HTTP。随后至少执行：

```powershell
npm.cmd test
npm.cmd run android:assemble-release-arm64
```

手机版专用命令只生成：

```text
android-app/app/build/outputs/apk/release/app-arm64-v8a-release.apk
```

`android:assemble-release-arm64` 会先运行许可证检查、生成离线资源、执行 Android 单元测试和 release lint，再只构建并验证 ARM64 APK 的版本、生产签名、单一 ABI、队伍识别核心特征包、打包许可证及代理专用 CA、禁明文、proxy-only 与禁 seed 边界。确实需要同时验证本地模拟器产物时，维护者仍可运行 `android:assemble-release`；开发调试可运行 `android:assemble`，默认生成分别用于真机与模拟器的两个 debug APK。

构建完成后应使用 Android SDK 构建工具核对 APK 本身的版本和 ABI；不要仅根据文件名判断：

```powershell
& "$env:ANDROID_HOME\build-tools\36.0.0\aapt2.exe" dump badging android-app/app/build/outputs/apk/release/app-arm64-v8a-release.apk
```

## 5. 创建 GitHub Release

发布标签必须与 App 版本一致：

```text
version = 1.1.20
tag     = v1.1.20
```

- 稳定版：创建普通 Release，不勾选 “Set as a pre-release”。
- 预览版：版本可使用 `0.3.0-beta.1`，标签使用 `v0.3.0-beta.1`，并勾选 Pre-release。
- 不要把 Draft 当作可测试更新；GitHub 公共接口不会向普通用户提供 Draft。
- 标准 APK 文件名采用 `Pokemon-Champions-Assistant-v1.1.20-arm64.apk`；仅发布标准 ARM64 资产。
- 旧客户端直接显示 Release 正文。本次正文用两句话说明截图导入和选人识别的变化，安装、隐私和验证详情见 [1.1.20 发布说明](release_1.1.20_public_zh.md)。
- 发布前核对本页产物记录与本轮最终 APK 一致，不照抄旧包大小、哈希或历史通过结果；发布后核对实际标签、资产名和下载链接，再更新发布状态。

## 6. 发布签名是硬性要求

Android 只有在 `applicationId` 相同且新旧 APK 使用同一签名证书时，才能覆盖升级并保留 App 私有队伍与对局数据。

`1.0.1` 在尚无真实用户的前提下切换为独立的 4096 位生产证书；debug 包恢复使用 Android 调试证书，不再与 release 共用签名。生产 keystore 固定保存在仓库外，随机强密码由 Windows 当前用户的 DPAPI 文件保护，Gradle 不再提供 `android`、`androiddebugkey` 或任何其他弱默认值。release 构建在密钥、四项签名环境变量或证书指纹缺失/不一致时都会直接失败；所有后续 Release 必须持续使用同一证书。证书公开指纹记录在 `config/release-signing-certificate.sha256`，keystore、密码和 DPAPI 文件不得提交到仓库。

新开发机首次初始化或在正式发布前轮换尚未投入使用的证书时执行：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/android/provision-release-signing.ps1
```

初始化脚本只负责创建强密钥并保护本机凭据。发布前还必须把 `.p12` 复制到独立的离线介质，并把密码保存到独立密码管理器；不能把同机 DPAPI 副本当成唯一灾备。

可以先用下面的命令生成带指纹和文件哈希的备份目录，再把整个目录复制到离线介质：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/android/backup-release-signing.ps1 -Destination E:\pokemon-champions-signing-backup
```

其中 `release-signing.clixml` 只能由同一台 Windows 上的同一用户解密，因此灾难恢复仍必须依赖独立密码管理器中的 PKCS12 密码。

如果正式签名丢失，用户将无法在原安装上直接升级。应用现已同时启用 Android 加密云备份/设备迁移，并在设置页提供不含截图的 JSON 整包导出与恢复；但这不能替代签名密钥灾备。后续发布周期仍要执行“旧版安装 -> 新版覆盖 -> 私有队伍仍存在”的真机回归。

## 7. 维护边界

- 更新检查访问 `api.github.com`，发布页和 APK 下载使用 `github.com`。
- GitHub 仓库地址集中定义在 `AppUpdateConfig`，以后若正式发布仓库改变，只改这一处并重新构建。
- 版本比较遵循语义化版本的核心号和预发布标识；构建元数据不会改变版本先后。
- GitHub `404`、网络不可用、超时和频率限制都有用户可读提示。
- 伤害引擎、识别和本地存储不依赖网络；GitHub 暂时不可用不会影响核心功能。

## 8. 1.1.8 Android / HarmonyOS 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.8>
- Android 标准版：`Pokemon-Champions-Assistant-v1.1.8-arm64.apk`，`71,410,954` 字节，SHA-256 `B4726C1EDABC66DD224584225D34253E15A3EBEDBBF86231EF8C8CDF7F2BB749`。
- Android 录屏功能版：`Pokemon-Champions-Assistant-v1.1.8-replay-arm64.apk`，`71,574,846` 字节，SHA-256 `91BE187750D912F98B2069F78DB9F80D1EA04A858977C25B8F16D802E64EEE83`。
- HarmonyOS 标准版：`Pokemon-Champions-Assistant-v1.1.8-harmonyos-standard.hap`，`39,242,187` 字节，SHA-256 `849BD8679F4BA5E89B555F55402292F5936ABBB1D0169323D519A4283E0E3973`。
- HarmonyOS 录屏功能版：`Pokemon-Champions-Assistant-v1.1.8-harmonyos-replay.hap`，`39,367,756` 字节，SHA-256 `1A0B05CC66052C52F7AF160FA5B05AF0351E70A7D69D8570DE07E5D8C56AB3CC`。
- Android 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`；HarmonyOS 项目发布证书 SHA-256：`087C36F8FBCAB8EAE749E01BA11D9312D1C7347547D5548FDC32E40E56DB55FB`。
- 源码：Android 标准版由 `main` 的提交 `d0d1f7de5d5abadc5de5a87492f7b0d875f7019f` 构建；Android 录屏功能版由 `feature/battle-replay-phase-4` 的提交 `61ba09bd8e9b1cc8c8447cbdc3cf891b622645ab` 构建；HarmonyOS 双版本由 `feature/harmonyos-port` 的提交 `a520ab3c334e4e064da4bf9dd5504aa1b1a0120f` 构建。
- 验证：Android 标准版 Node `11/11`、JVM `124/124`，录屏功能版 Node `11/11`、JVM `159/159`；两边的 `lintRelease`、许可证、依赖审计（`0 vulnerabilities`）、生产签名和双单 ABI Release 校验通过。HarmonyOS 综合测试 `82/84` 通过，双版本完成 Release 构建、签名验签、包结构、变体隔离和双 ABI 校验；另外两项分别因旧审计证据锁按设计失效、未连接 HarmonyOS x86 目标而不通过。
- Android 录屏功能版已在物理 `RMX3820`从 `1.1.7 (12)` 原地覆盖升级到 `1.1.8 (13)`，设备内 APK 哈希与本地产物一致并完成冷启动。Android `x86_64` APK 只用于本地模拟器构建校验，不上传 Release。
- 发布截图来自物理手机相册第一张图，原始 MediaStore ID `1000012630`；公开资产 `docs/assets/readme/type-matchup-hud-v1.1.8.jpg` 只遮挡双方游戏昵称。
- **HarmonyOS 标准版和录屏功能版均未经过真实设备安装、升级或功能测试；若遇到安装、权限、识别、浮窗、录屏或界面问题，请及时反馈。没有 E5 ARM64 真机证据，不得把源码或包级校验写成实机 PASS。**

完整选择、变化、安装边界、验证结果和反馈信息见 [1.1.8 发布说明（Android / HarmonyOS）](release_1.1.8_zh.md)。

## 9. 1.1.7 Android / HarmonyOS 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.7>
- Android 标准版：`Pokemon-Champions-Assistant-v1.1.7-arm64.apk`，`71,359,270` 字节，SHA-256 `87035DDFE44DA332D3C0A8499A1EB92A10E70EB8ADEB5E83299F02F852CA4714`。
- Android 录屏功能版：`Pokemon-Champions-Assistant-v1.1.7-replay-arm64.apk`，`71,539,542` 字节，SHA-256 `43E5406E574E7C2ED199FEA8A5113BFA9330F4CE59A8BE13B211C98695EA173F`。
- HarmonyOS 标准版：`Pokemon-Champions-Assistant-v1.1.7-harmonyos-standard.hap`，`39,112,883` 字节，SHA-256 `AB45B76D9E782248F0A282097AE8811770E2D9832121082217E75A27C67CFDF7`。
- HarmonyOS 录屏功能版：`Pokemon-Champions-Assistant-v1.1.7-harmonyos-replay.hap`，`39,230,264` 字节，SHA-256 `684E0FAE5BD5C3EAF2EB222DE79E9703AC562B72EC3740F994E61813D0D12703`。
- Android 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`；HarmonyOS 项目发布证书 SHA-256：`087C36F8FBCAB8EAE749E01BA11D9312D1C7347547D5548FDC32E40E56DB55FB`。
- 源码：Android 标准版由 `main` 的提交 `2ba8284b76c74fd610fe0b4a81ba4e649530e2a3` 构建；Android 录屏功能版由 `feature/battle-replay-phase-4` 的提交 `8ee17dc266f10de437ea98fae7be9ea42b7cffec` 构建；HarmonyOS 双版本由 `feature/harmonyos-port` 的提交 `1386899a721b6a2db7325d2739a2d6f6b90db138` 构建。
- 验证：Android 标准版 Node `11/11`、JVM `118/118`，录屏功能版 Node `11/11`、JVM `153/153`；两边的 `lintRelease`、许可证、依赖审计、生产签名和双单 ABI Release 校验通过。HarmonyOS 综合测试 `81/83` 通过，双版本完成 Release 构建、签名验签、包结构、变体隔离和双 ABI 校验；另外两项分别因旧审计证据锁按设计失效、未连接 HarmonyOS 模拟器而不通过。
- Android 真机发布前验证由用户确认完成；按用户要求，本轮没有重复执行 ADB 安装、版本、设备内 APK 哈希或冷启动采证。Android `x86_64` APK 只用于本地模拟器构建校验，不上传 Release。
- **HarmonyOS 标准版和录屏功能版均未经过真实设备安装、升级或功能测试；若遇到安装、权限、识别、浮窗、录屏或界面问题，请及时反馈。没有 E5 ARM64 真机证据，不得把源码或包级校验写成实机 PASS。**

完整选择、变化、安装边界、验证结果和反馈信息见 [1.1.7 发布说明（Android / HarmonyOS）](release_1.1.7_zh.md)。

## 10. 1.1.6 Android / HarmonyOS 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.6>
- Android 标准版：`Pokemon-Champions-Assistant-v1.1.6-arm64.apk`，`71,359,266` 字节，SHA-256 `FD546FEFC3F191C32AFE5171AF6051F7E069868B28EB8660B62114534D3B8EFE`。
- Android 录屏功能版：`Pokemon-Champions-Assistant-v1.1.6-replay-arm64.apk`，`71,539,538` 字节，SHA-256 `1609E4B3C2637A34014AF997A48C3DD7258D1FA081AEFEA85FC6D9A580E20C4B`。
- HarmonyOS 标准版：`Pokemon-Champions-Assistant-v1.1.6-harmonyos-standard.hap`，`39,113,600` 字节，SHA-256 `C2C3A6EDF6E3B94979916C1FE3F33F1FADB5996D4B3D9791A4DFDFAB1B572FFD`。
- HarmonyOS 录屏功能版：`Pokemon-Champions-Assistant-v1.1.6-harmonyos-replay.hap`，`39,230,974` 字节，SHA-256 `053B8B7580BC6BA8701B2F42F0C50D18034882FD12BBF5357B390468F163F36B`。
- Android 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`；HarmonyOS 项目发布证书 SHA-256：`087C36F8FBCAB8EAE749E01BA11D9312D1C7347547D5548FDC32E40E56DB55FB`。
- 源码：Android 标准版由 `main` 的提交 `94047cf8176c5e76f0493de40774a53c4dd4440a` 构建；Android 录屏功能版由 `feature/battle-replay-phase-4` 的提交 `3304eee0d7f9596bc558cdcf8c0414907bed763a` 构建；HarmonyOS 双版本由 `feature/harmonyos-port` 的提交 `5ba0a9caa27bffd80d9e524ce34c47ff8a6d4fba` 构建。
- 验证：Android 标准版 Node `11/11`、JVM `118/118`，录屏功能版 Node `11/11`、JVM `153/153`；两边的 `lintRelease`、许可证、依赖审计、生产签名和双单 ABI Release 校验通过。HarmonyOS 综合测试 `81/83` 通过，双版本完成 Release 构建、签名验签、包结构、变体隔离和双 ABI 校验；另外两项分别因旧审计证据锁按设计失效、未连接 HarmonyOS 模拟器而不通过。
- 发布边界：Android `x86_64` APK 只用于模拟器构建校验，不上传 Release；HarmonyOS HAP 同时包含 `arm64-v8a` 与 `x86_64`。当时 Android 真机处于离线状态，HarmonyOS 没有连接目标，因此没有新增安装、覆盖升级或真机功能 PASS。
- **HarmonyOS 标准版和录屏功能版均未经过真实设备安装、升级或功能测试；若遇到安装、权限、识别、浮窗、录屏或界面问题，请及时反馈。没有 E5 ARM64 真机证据，不得把源码或包级校验写成实机 PASS。**

完整选择、变化、安装边界、验证结果和反馈信息见 [1.1.6 发布说明（Android / HarmonyOS）](release_1.1.6_zh.md)。

## 11. 1.1.5 Android / HarmonyOS 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.5>
- Android 标准版：`Pokemon-Champions-Assistant-v1.1.5-arm64.apk`，`71,359,266` 字节，SHA-256 `4CB6BEB02D9809609E2931B150EE8E1F422669D5C9704799E7F37EA69C5E0413`。
- Android 录屏功能版：`Pokemon-Champions-Assistant-v1.1.5-replay-arm64.apk`，`71,523,158` 字节，SHA-256 `B7CE12465B86F6B316CB3E80C63C8F6E97B2DC4AE3D5F82F9631824B19443B77`。
- HarmonyOS 标准版：`Pokemon-Champions-Assistant-v1.1.5-harmonyos-standard.hap`，`39,106,433` 字节，SHA-256 `27F79B15C4F0E2824F6C165974F0ADCCAD54CB43E9839221596FA2BD473EA5B8`。
- HarmonyOS 录屏功能版：`Pokemon-Champions-Assistant-v1.1.5-harmonyos-replay.hap`，`39,232,004` 字节，SHA-256 `30887803EEB32FA86A0DE96F1B71906E2B7EABF8E40DE4CCB0CCCEEB2D1DB5CF`。
- Android 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`；HarmonyOS 项目发布证书 SHA-256：`087C36F8FBCAB8EAE749E01BA11D9312D1C7347547D5548FDC32E40E56DB55FB`。
- 源码：Android 标准版由 `main` 的提交 `78a40d5b754b0dd76252ffa0a6e4d89cb259310b` 构建；Android 录屏功能版由 `feature/battle-replay-phase-4` 的提交 `623000c9dba697f64c59f389282384e6c4775199` 构建；HarmonyOS 双版本由 `feature/harmonyos-port` 的提交 `cc9faf1b71843740d63a2187a8932d79bf108407` 构建。
- 验证：Android 两个分支的 Node、JVM、lint、许可证、依赖审计和签名单 ABI Release 校验通过；录屏功能版已在 `RMX3820` 完成覆盖安装、版本、哈希和冷启动核对。HarmonyOS 双版本完成 Release 构建、签名验签、包结构、变体隔离和双 ABI 校验，综合测试 `80/82` 通过。
- 发布边界：Android `x86_64` APK 只用于模拟器构建校验，不上传 Release；HarmonyOS HAP 同时包含 `arm64-v8a` 与 `x86_64`。
- **HarmonyOS 标准版和录屏功能版均未经过真实设备安装、升级或功能测试；若遇到安装、权限、识别、浮窗、录屏或界面问题，请及时反馈。没有 E5 ARM64 真机证据，不得把源码或包级校验写成实机 PASS。**

完整选择、变化、安装边界、验证结果和反馈信息见 [1.1.5 发布说明（Android / HarmonyOS）](release_1.1.5_zh.md)。

## 12. 1.1.4 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.4>
- 标准资产：`Pokemon-Champions-Assistant-v1.1.4-arm64.apk`
- 标准 APK 大小：`71,342,882` 字节
- 标准 APK SHA-256：`1832809DA4F069A41B4E8E4303349DCBD764389C9C7C6EE517060F1866A76A11`
- 录屏功能版资产：`Pokemon-Champions-Assistant-v1.1.4-replay-arm64.apk`
- 录屏功能版 APK 大小：`71,523,158` 字节
- 录屏功能版 APK SHA-256：`6101690CE6C0A4263A8BF805BCAB703E5FF1208D40C4A371404B7A2F75DCF1BB`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 源码：标准版由 `main` 的提交 `8fd69bc113bad637a1c4548bfa108d851c5ae2be` 构建，正式标签使用 `v1.1.4`；录屏功能版由 `feature/battle-replay-phase-4` 的提交 `4f04a351144d413770d49c760ba2efe78cde887d` 构建。
- 验证：标准版 Node `11/11`、Android JVM `111/111`，录屏功能版 Node `11/11`、Android JVM `146/146`；两个分支的 `lintRelease`、许可证检查、依赖安全审计及签名单 ABI APK 发布校验均通过。
- 发布边界：两个公开资产均仅包含 `arm64-v8a`；本地 `x86_64` 产物只用于模拟器构建验证，不上传 Release。

面向用户的完整选择说明、对手配置管理与分享、形态继承、招式候选、升级行为和已知事项见 [Android 1.1.4 发布说明](android_1.1.4_release_notes_zh.md)。

## 13. 1.1.3 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.3>
- 标准资产：`Pokemon-Champions-Assistant-v1.1.3-arm64.apk`
- 标准 APK 大小：`71,252,478` 字节
- 标准 APK SHA-256：`B3467FE917E43B069F5FE254A6B71ED36D42F1BE182B5F3668DB9309C7576447`
- 录屏功能版资产：`Pokemon-Champions-Assistant-v1.1.3-replay-arm64.apk`
- 录屏功能版 APK 大小：`71,383,602` 字节
- 录屏功能版 APK SHA-256：`3B2EEB7B2A64C6DABDD856BD45519A0B5246A00ACDD7A0028D50C42986002AE5`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 源码：标准版由 `main` 的提交 `54734a9c32f0805f49572b51f10f8e74357f41e8` 构建，正式标签使用 `v1.1.3`；录屏功能版由 `feature/battle-replay-phase-4` 的提交 `ab2f72236ac4337af775198360c5c7910adc54d1` 构建。
- 验证：标准版 Node `11/11`、Android JVM `87/87`，录屏功能版 Node `11/11`、Android JVM `122/122`；两个分支的 `lintRelease`、许可证检查、依赖安全审计及签名单 ABI APK 发布校验均通过。
- 发布边界：两个公开资产均仅包含 `arm64-v8a`；本地 `x86_64` 产物只用于模拟器构建验证，不上传 Release。

面向用户的完整选择说明、单打 HUD、伤害公式修复、性能优化、升级行为和已知事项见 [Android 1.1.3 发布说明](android_1.1.3_release_notes_zh.md)。

## 14. 1.1.2 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.2>
- 标准资产：`Pokemon-Champions-Assistant-v1.1.2-arm64.apk`
- 标准 APK 大小：`71,220,990` 字节
- 标准 APK SHA-256：`3890B5E21C6CAAF7FFE309D0624A8B4006D60AE82D869FE100163D0B06ADC969`
- 录屏功能版资产：`Pokemon-Champions-Assistant-v1.1.2-replay-arm64.apk`
- 录屏功能版 APK 大小：`71,368,498` 字节
- 录屏功能版 APK SHA-256：`27AED011A3BA37073B2A176025C057B0F0C56D9046A309EA3384F35DA2930C0B`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 源码：标准版构建提交 `9bd46bb3a42420643b1262a41dd16749761ddc03`，正式标签使用 `v1.1.2`；录屏功能版由 `feature/battle-replay-phase-4` 的提交 `00b62074a6a566329b5ce45d08e73cc63190fa6d` 构建。
- 验证：标准版 Node `10/10`、Android JVM `84/84`，录屏功能版 Node `10/10`、Android JVM `119/119`；两个分支的 `lintRelease`、许可证检查、依赖审计及签名单 ABI APK 发布校验均通过。
- 发布边界：两个公开资产均仅包含 `arm64-v8a`；本地 `x86_64` 产物只用于模拟器构建验证，不上传 Release。

面向用户的完整选择说明、HUD 变化、升级行为和已知事项见 [Android 1.1.2 发布说明](android_1.1.2_release_notes_zh.md)。

## 15. 1.1.1 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.1>
- 标准资产：`Pokemon-Champions-Assistant-v1.1.1-arm64.apk`
- 标准 APK 大小：`71,089,918` 字节
- 标准 APK SHA-256：`CED8F2786BF41CC4FB9DF3F588A8B4CE9198B2BD44E59E893F56859FA4FEA12B`
- 录屏功能版资产：`Pokemon-Champions-Assistant-v1.1.1-replay-arm64.apk`
- 录屏功能版 APK 大小：`71,253,810` 字节
- 录屏功能版 APK SHA-256：`2BC5550262744097301C05BC1C8E53334A10B4C068242EC175081A780F8314F3`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 源码：标准版构建提交 `cdcf60f71135aff40dbdd51fa53bb28804ca0cb5`，正式标签使用 `v1.1.1`；录屏功能版由 `feature/battle-replay-phase-4` 的提交 `53ae684f1e1cf21988395b344bd5ab861c134ab8` 构建。
- 发布边界：两个公开资产均仅包含 `arm64-v8a`；应用内更新页按当前构建身份默认匹配同类资产，同时提供跨版本切换。

面向用户的完整选择说明、升级行为、验证结果和已知事项见 [Android 1.1.1 发布说明](android_1.1.1_release_notes_zh.md)。

## 16. 1.1.0 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.0>
- 公开资产：`Pokemon-Champions-Assistant-v1.1.0-arm64.apk`
- APK 大小：`71,056,740` 字节
- APK SHA-256：`38E80B0169E6BB1E9CB4C411F4E3CC2330F92D49D0BEA5AB01F5FABD083E2EDE`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 验证：`npm.cmd test`、Android 单元测试、release lint、许可证检查、依赖安全审计和 ARM64 APK 发布校验通过。
- 发布边界：本次只编译并上传 `arm64-v8a` APK，没有生成 `x86_64`、universal 或 32 位产物。

面向用户的完整变化、升级说明、已知事项和权利边界见 [Android 1.1.0 发布说明](android_1.1.0_release_notes_zh.md)。

## 17. 1.0.1 正式发布记录

- Release：<https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.0.1>
- 公开资产：`Pokemon-Champions-Assistant-v1.0.1-arm64.apk`
- APK SHA-256：`B0DD01CE7B82C6DDC363907B571A0D394701B86CDADB3BA0A267B2BA769E3876`
- 生产签名证书 SHA-256：`671B45190A9DAC81A2747355CB9F10703503F1302EAF3E59582A282DD827EEF8`
- 验证：Node 10/10、Android 单元测试 41/41、release lint、许可证检查、依赖安全审计和双 ABI APK 发布校验通过；OPD2409 / Android 16 实机验收解除原 P0 阻断。
- 发布边界：GitHub Release 只上传 `arm64-v8a` APK；`x86_64` 成品仅保留为本地模拟器构建，不上传。

面向用户的完整变化、迁移步骤、已知说明和权利边界见 [Android 1.0.1 发布说明](android_1.0.1_release_notes_zh.md)。

参考：

- GitHub Releases REST API：<https://docs.github.com/en/rest/releases/releases>
- GitHub REST API 频率限制：<https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api>
