# Startup Update Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement inline, task by task.

**Goal:** 启动检查一次，以首页横幅和详情弹窗提示更新。
**Architecture:** 进程级启动状态复用现有 AppUpdateChecker；Compose 观察状态；设置页共享结果。
**Tech Stack:** Kotlin, Compose Material3, JUnit4, existing GitHub HTTP client.
**Spec:** docs/superpowers/specs/2026-12-03-startup-update-design.md

## Global Constraints
Android 标准版 main；不发布、不提升版本；下载使用浏览器；保留用户数据。

## Review Focus
重复启动、延迟响应、频道切换、无 APK、超长或空说明。

## Task 1: Startup state and UI
- [x] 新建 StartupUpdateStateTest.kt：检查请求次数、成功、失败、频道切换与手动刷新；观察 RED。
- [x] 实现 StartupUpdateState.kt 和 StartupUpdateNotice.kt，接入 MainActivity HOME 与设置；观察 GREEN。
- [x] 更新 README、发布指南及应用内联网披露。
- [x] 执行 JVM 测试、debug Kotlin 编译、diff 检查；记录回滚校验和证据；提交明确路径。

## Execution ledger
完成：先观察缺少 StartupUpdateState 的 RED，随后 GREEN；171 项 JVM 测试零失败，其中 6 项新增。debug Kotlin 编译和 lintDebug 通过。独立代码审查无阻断问题；设置页增加 epoch，拒绝频道切回和页面销毁后的旧回调。回滚仅对独立副本执行，原文件 SHA256 恢复一致，工作区保留新功能。未执行设备 UI 验收。
