<h1 align="center">LoopLog</h1>

<p align="center">
  <strong>习惯 · 训记 · 身体 · 轨迹</strong><br/>
  基于 <a href="https://github.com/iSoron/uhabits">iSoron/uhabits</a> 的全量 Jetpack Compose 重构与个人自律记录应用
</p>

<p align="center">
  <a href="https://github.com/wtiaw/LoopLog/releases/latest">
    <img alt="Release" src="https://img.shields.io/github/v/release/wtiaw/LoopLog?color=5B9A8B" />
  </a>
  <img alt="License" src="https://img.shields.io/badge/License-GPL--3.0-E8835C" />
  <img alt="Android" src="https://img.shields.io/badge/Android-9.0%2B%20(API%2028)-6398C4" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-D99B4E" />
</p>

**LoopLog** 完整保留原版 Loop Habit Tracker（`uhabits-core`）经过长期验证的习惯评分算法与 SQLite 数据库结构（100% 兼容原版 `.db` 备份导入导出），使用 **Jetpack Compose** 重写全部 Android 界面，统一为「和蔼圆润（Warm Soft）」浅色 / 深色视觉体系，并扩展了 **力量训练记录（训记）**、**多源身体指标追踪** 与 **纯只读聚合轨迹日历**。

> 纯本地离线运行，无广告、无账号强制登录、无后台数据上传。

---

## 界面预览

<p align="center">
  <img src="docs/screenshots/01-habits.png" width="18%" alt="习惯主页" />
  <img src="docs/screenshots/02-train-hub.png" width="18%" alt="训记工作台" />
  <img src="docs/screenshots/03-live-workout.png" width="18%" alt="实时训练与组间倒计时" />
  <img src="docs/screenshots/04-body.png" width="18%" alt="身体数据与趋势" />
  <img src="docs/screenshots/05-track.png" width="18%" alt="轨迹只读聚合" />
</p>

---

## 四维核心架构

### 1. 习惯（核心必选）
- **上下分区首页**：
  - **上半区富组件**：精简两行式「每日喝水」动态水位卡（支持自定义 3 档杯量、一键累加/撤销、点击查看二级饮水明细抽屉）；「定时用药」多时段卡（支持饭前/饭后/随餐/睡前场景与单时段多药合并批量打卡，清晰区分计划时间与实际服药时间）。
  - **下半区 Loop 5 日矩阵**：顶部共享可左滑回看的 5 日日期标尺，统一 4 种状态格（完成实心 `✓` / 今日待办虚线 / 漏打浅灰 / 休息日 `-`），采用「单击今日、长按过去日期补卡」防滑动误触；绑定训记的习惯在今日未练时紧凑展示 `▶ 去开练` 快捷条。
- **`+ 新建` 两步流**：底部抽屉选型 → 带顶部实时迷你卡片预览的精简配置页，支持是非打卡（4 种 Loop 频率）、数值目标（至少达到 / 不超过，可选首页置顶卡片）、每日喝水、定时用药（长期或按疗程归档）与训记联动。
- **原版兼容**：在「轨迹 → ⚙️ 设置」中支持直接导入/导出原版 Loop Habit Tracker 的 `.db` 备份文件。

### 2. 训记（可选模块）
- **动作库与分化模板**：内置 45 个常见肌群中文动作库与推 / 拉 / 腿（PPL）分化模板，支持自定义动作、自定义模板与自由训练一键开练；首页呈现本周训练次数、总吨位、6 大肌群恢复状态与近期训练记录。
- **实时训练与组间计时**：自动带入上次训练重量与次数；每组单手打勾即触发**底部悬浮组间倒计时条 + Android 前台通知服务**（支持 `-15s / +15s / 跳过` 与完成震动提示）。
- **习惯双向联动**：训练结算后自动通过 `HabitWorkoutBridge` 勾选匹配的「力量训练」习惯，并自动收起首页快捷开练条。

### 3. 身体（可选模块）
- **动态指标与围度**：顶部 3 张动态 KPI 卡（体重含 BMI 副标题 / 体脂率 / 瘦体重与目标差值）、平滑贝塞尔趋势折线图（切换体重 / 体脂 / 瘦体重）、历史体测明细与 2×2 身体围度记录（腰 / 胸 / 臂 / 大腿）；身高与目标体重收口在个人档案中。
- **免审核多源同步（方案 1–3）**：
  1. **BLE 蓝牙体脂秤直连**：直接解析小米 / 通用标准蓝牙体脂秤广播（`0x181B` / `0x181D`），上秤即录。
  2. **Android Health Connect**：通过 Jetpack Health Connect 读取近 90 天体重、体脂与身高数据。
  3. **厂商导出包一键导入**：支持直接选择华为运动健康 / 小米运动健康 / OPPO 健康导出的 ZIP 或 CSV 文件，自动解析并按时间戳去重。

### 4. 轨迹（纯只读聚合总览）
- 顶部月度摘要条 → 中部聚合月历（右上角 `习惯 / 训记 / 体测` 胶囊可点击切换 4 阶热力图、`推/拉/腿/全` 分化标签或体重微标签）→ 底部当日纯只读聚合快照。
- 右上角 `⚙️ 设置` 统一收口外观模式（浅色 / 深色 / 跟随系统）、模块按需开关（关闭训记或身体后底部悬浮导航自动重排为 3-Tab / 2-Tab，本地历史数据仅隐藏不删除）、个人档案与 Loop `.db` 备份导入导出。

---

## 模块结构

```text
LoopLog/
├── uhabits-core/       # 上游 Loop 核心业务、评分算法与 SQLite 模型（零侵入保留）
├── design-system/      # Warm Soft 浅/深色 Design Tokens、动效规范、双色图标与 Compose 组件
├── workout-core/       # 纯 Kotlin 训记领域模型、内置动作/模板种子、BLE/导出包解析、桥接与轨迹聚合
├── looplog-android/    # Jetpack Compose 主应用（习惯/训记/身体/轨迹、Room 扩展库与前台计时服务）
└── docs/
    ├── design/         # 设计规范文档、Figma Tokens、可编辑 SVG 画板与交互式 HTML 原型
    └── plans/          # 分阶段实施计划
```

---

## 安装与构建

### 直接安装 APK
前往 [Releases 页面](https://github.com/wtiaw/LoopLog/releases/latest) 下载最新的 `LoopLog-v*.apk`（支持 Android 9.0 / API 28 及以上）。

### 本地从源码构建
环境要求：**JDK 17** + **Android SDK (Compile SDK 36 / Build-Tools 35)**。

```bash
# 运行全部模块单元测试
./gradlew :uhabits-core:compileKotlinJvm \
          :design-system:testDebugUnitTest \
          :workout-core:test \
          :looplog-android:testDebugUnitTest \
          --no-configuration-cache

# 构建 Debug / Release APK
./gradlew :looplog-android:assembleDebug --no-configuration-cache
./gradlew :looplog-android:assembleRelease --no-configuration-cache
```

---

## 开源协议与致谢

<img align="right" alt="GPL v3" src="https://www.gnu.org/graphics/gplv3-88x31.png">

本项目基于 **[Loop Habit Tracker (iSoron/uhabits)](https://github.com/iSoron/uhabits)** 进行派生与扩展，继续遵循 **GNU General Public License v3.0 (GPL-3.0)** 开源协议，详见 [LICENSE.txt](LICENSE.txt) 与 [NOTICE.md](NOTICE.md)。

```text
Original work: Copyright (C) 2016-2025 Álinson Santos Xavier <isoron@gmail.com>
LoopLog modifications & extensions: Copyright (C) 2026 wtiaw

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
```
