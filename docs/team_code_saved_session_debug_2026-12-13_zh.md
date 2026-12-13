# 原始 main 方案：已有会话手机验证（历史调试记录）

> 本文记录正式化之前的 debug 阶段。随后用户明确授权将专用账号会话用于分发；1.1.16 已取消 debug-only 及 `teamCodeSessionFile` 参数接线，改为 main asset。当前行为与正式包验收见 [1.1.16 发布说明](release_1.1.16_zh.md)，下文旧命令与隔离结论不再代表当前构建。

## 范围和验收

保留标准版 main 的官方接口查询与队伍导入界面；不启用 root、抓包、游戏界面自动化或重新登录。只在 debug 构建中加载电脑轮询最后保存的会话配置，验证手机可直接查询队伍。

验收条件：

1. 使用真实 App 工厂和网络栈，查询 `802CTR9L23` 返回 HTTP 200、业务码 0，解析六名成员及招式。
2. 配置存在时只发送 `/api/trainingcode/search`，不发送 get-token/login。
3. 响应外层 sid 用请求时的旧 sid、token、响应 dummy 和成功解密 pmc 的版本进行 AES 解密；sid 明文不经 gzip。保存新 sid、数据版本、Cookie，再由新的客户端实例继续查询。
4. 合成配置回归覆盖轮换、无轮换、配置无效和服务端拒绝；失败不能悄悄退回登录。
5. 正式版不加载或打包测试会话；无配置的原有行为不变。

## 本机私有配置

构建参数仅指定文件路径，不在命令行传凭据值：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/android/run-gradle.ps1 :app:assembleDebug :app:assembleDebugAndroidTest -PandroidAbis=arm64-v8a -PteamCodeSessionFile=<本机私有状态文件的绝对路径>
```

源状态结构为 `{token,sid,version,cookies,body,headers,sexp}`。`sid` 与 `version` 以顶层当前值为准，不使用请求模板里的历史 sid 或 Cookie。APK 初始种子名为 `team_code_session_seed.json`，仅 debug 资产目录可见。手机更新后的状态保存到应用私有目录 `files/team_code_session/state_private.json`。

**此 debug APK 包含可提取的账号会话，只能本机和本人手机使用；不得提交、上传或作为公开发行包分发。** 本文不记录 token、sid 或 Cookie 的实际值。

## 手机测试

在线 instrumentation 显式开启：

```text
am instrument -w -r -e class com.crazylei12.pokemonchampionsassistant.TeamCodeLiveQueryTest -e liveTeamCodeCheck true -e savedSessionOnly true -e teamCodes 802CTR9L23,802CTR9L23 com.crazylei12.pokemonchampionsassistant.debug.test/androidx.test.runner.AndroidJUnitRunner
```

两次查询分别创建客户端，以验证私有状态复用。测试仅报告接口路径、HTTP/业务码和公开队伍成员，不报告凭据或原始协议包。编译成功、历史电脑成功均不能替代当前手机实测。

## 2026-12-13 验证结果

- 基线已切回本地 `main@afdf908`，原 `feature/root-game-ui-background` 分支及提交保留。变更未提交或推送。
- 手机 RMX3820、Android API 36、arm64；覆盖更新 debug 包，正式包未改。
- 首次在线检查在联网前发现请求模板的 `Content-Length` 是数值，严格字符串校验拒绝；已新增合成回归并兼容有限数值请求头，发送前仍移除旧长度。
- 完整 Android 单测 186 项通过，Node 协议测试 10 项通过；类型/版本、第三方许可、`lintDebug`、补丁空白检查均通过。
- 手机两次运行在线检查，每次新建客户端连续查两次，均仅调用 search，HTTP 200、业务码 0、六名成员及招式解析成功。
- 两次真实 Compose 界面预览测试均通过，最后一次针对最终重建并覆盖安装的交付 APK。测试不点击保存，不覆盖现有队伍。
- 手机私有状态已生成；脱敏核对确认 sid 与初始种子不同、token 保持一致，Cookie 和数据版本已保存。跨 instrumentation 进程及覆盖安装后仍可查询。
- 实际构建未传 seed 参数的 debug APK，确认不含种子；release 合并资产在传参/不传参两种情况下均不含种子。未构建或发布正式 release APK。
- 最终 APK：`android-app/app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`。
- 最终 APK SHA-256：`068b5e4c4e8c72931b7a6d3fdd8c3b58a5e30201236515efdb03a5c7e1471bea`。

当前结果证明已有会话和 sid 轮换可用于手机直接查询，不代表应用已能独立重新登录，也不保证会话永久有效。本轮未启动游戏、未使用 root 抓包、未新增持续轮询或系统定时任务。
