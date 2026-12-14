# Android 标准版 1.1.20 (25)

2026-12-14 · [发布页](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.20) · [下载 ARM64 APK](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/download/v1.1.20/Pokemon-Champions-Assistant-v1.1.20-arm64.apk)

- 导入队伍截图时，能更准确地区分宝可梦形态，减少招式和特性的漏识别。
- 对战选人时，识别双方宝可梦图标更快、更准。

识别仍在本机完成，保存前请核对结果。公开队伍码查询仍通过 HTTPS 代理提交公开码，不上传截图或本地队伍。

支持 Android 13 及以上的 ARM64 设备。沿用原包名和生产签名，可直接覆盖安装。升级前可在设置中导出 JSON 备份。

## 构建与校验

- 源码标签 `v1.1.20`，提交 `5e943a8`。
- `Pokemon-Champions-Assistant-v1.1.20-arm64.apk`，74,251,190 字节，单一 ABI `arm64-v8a`。
- APK SHA-256 `781770716100efb12790fc47bcf36686ae6b9585ef14b0faf34cf31614cf9b6c`，与 GitHub 资产摘要一致。
- 生产签名校验通过，证书指纹见 [SHA-256 记录](../config/release-signing-certificate.sha256)。
- 90 项 Node 测试、Debug 和 Release 各 207 项 Android 单元测试、Release lint、许可证与 APK 校验均通过。生产依赖审计未发现漏洞。
- 本轮未用正式包进行真机覆盖升级或在线队伍码查询。
