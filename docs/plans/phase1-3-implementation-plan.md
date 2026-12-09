# LoopLog 工程落地与分模块实施计划（Phase 1 – Phase 3）

> **基准架构**：`docs/design/looplog-design-spec.md`（v2.0 四维架构：习惯 · 训记 · 身体 · 轨迹）  
> **GitHub 仓库**：`https://github.com/wtiaw/LoopLog`（Fork 自 `iSoron/uhabits`，分支 `dev`，保留 GPL-3.0 协议）  
> **本机环境**：Android Studio (`D:\software\Android Studio`)、Android SDK (`C:\Users\96422\AppData\Local\Android\Sdk`)

---

## 1. Gradle 多模块边界设计

保留原版 `:uhabits-core` 零侵入（100% 兼容 `uhabits.db` 与 `LoopDBImporter`），新增三个干净模块并逐步替换原 XML 版 `:uhabits-android`：

```text
LoopLog/
├── uhabits-core/              # [保留零侵入] 原版 KMP 习惯领域模型、评分、连续天数、SQLite 迁移与 LoopDBImporter
├── design-system/             # [新增 Android Lib] 和蔼圆润 Warm Soft Theme(Light/Dark)、Motion 曲线、双色矢量图标、通用圆角组件
├── workout-core/              # [新增 Pure Kotlin/JVM Lib] 训记模型/种子动作库、身体指标计算(BMI/瘦体重/BLE体脂秤解析/导出包CSV-ZIP解析)、桥接规则引擎 + 完整单测
├── looplog-android/           # [新增 Android App] com.wtiaw.looplog，纯 Jetpack Compose UI + Room(looplog_ext.db) + uhabits.db 桥接 + 前台计时服务 + 提醒调度
└── uhabits-android/           # [暂保留作参照] 迁移完 SQLite/通知底层逻辑并验证通过后从 settings.gradle.kts 移出或归档
```

### 1.1 关键依赖增补（`gradle/libs.versions.toml`）
- **Jetpack Compose**（随 Kotlin 2.3.x 使用 `org.jetbrains.kotlin.plugin.compose` 官方编译器插件）：
  - `androidx.compose:compose-bom`、`ui`、`ui-graphics`、`ui-tooling-preview`、`material3`、`animation`、`foundation`
  - `androidx.activity:activity-compose`、`androidx.navigation:navigation-compose`、`androidx.lifecycle:lifecycle-viewmodel-compose`、`androidx.lifecycle:lifecycle-runtime-compose`
- **本地存储与偏好**：
  - `androidx.room:room-runtime`、`room-ktx`、`room-compiler`（KSP，管理 `looplog_ext.db`）
  - `androidx.datastore:datastore-preferences`（模块开关、主题模式、个人档案身高/目标体重、首次引导标记）
- **健康连接与蓝牙（方案 1-3）**：
  - `androidx.health.connect:connect-client`（方案 2：Android Health Connect）
  - 原生 Android BLE (`BluetoothLeScanner`) + `workout-core` 协议解码器（方案 1：小米/华为体脂秤广播帧解析）
  - 标准 `java.util.zip` + `opencsv`（方案 3：华为/小米/OPPO 官方导出包 ZIP/CSV 解析去重）

---

## 2. 分阶段执行与并行拆分（适配多模型 Worker 协作）

### Phase 1：工程基座与编译跑通（Coordinator + 并行子模块骨架）
- **1.1 工具链就绪**：
  - 解决本机 JDK 17/21 与 Gradle 8.11.1 / Android SDK 36 的匹配（确保 CLI `./gradlew` 与 Android Studio 均可一键 Build）。
  - 在 `gradle/libs.versions.toml` 和 `settings.gradle.kts` 注册 `:design-system`、`:workout-core`、`:looplog-android` 三个新模块。
  - 配置 `looplog-android` 包名 `com.wtiaw.looplog`、应用名 `LoopLog`、GPL-3.0 `NOTICE.md` 致谢。
- **1.2 并行开发（可同时派发 2~3 个 Worker）**：
  - **Worker A（Hydrogen High · UI/视觉）— `:design-system` 模块**：
    - 实现 `LoopLogTheme`（Warm Soft Light / Dark 完整 ColorScheme + ExtendedColors）、圆润排版（含 `tnum` 等宽数字样式）、`LoopLogMotion`（弹性底栏滑块、果冻打勾、路径描边、无缝循环水波与呼吸环）、自定义双色矢量图标集（含「轨迹」日历+动态色点图标）。
  - **Worker B（Sol 6.2 High · 核心逻辑与单测）— `:workout-core` 模块**：
    - 训记领域模型与 60+ 内置动作库种子数据（胸/背/腿/肩/臂/核心/有氧，默认 `restSec` 展示为 `休 XXs`）、分化模板（推/拉/腿）默认种子与推荐轮换算法、上次成绩匹配逻辑、容量计算。
    - 身体指标核心算法（BMI、瘦体重、BLE 体脂秤广播帧解码器、华为/小米/OPPO 导出包 CSV/ZIP 解析与去重器）。
    - Habit ↔ Workout 桥接规则与用药完成率 → `uhabits-core` 映射纯逻辑 + 完整 JUnit 单元测试。
- **1.3 基座合流**：
  - 搭建 `looplog-android` 外壳：`MainActivity` + 首次启动 1 步模块勾选 + 动态 2~4 Tab 悬浮底栏（常驻弹性滑块）+ `⚙️ 设置` 抽屉（外观、模块开关、个人档案身高/目标体重、备份入口）。
  - 验收：`./gradlew :uhabits-core:jvmTest :workout-core:test :looplog-android:assembleDebug` 全部通过，可在 Android Studio 模拟器或真机安装启动。

### Phase 2：「习惯」核心体系 Compose 落地
- **数据层**：接入 `uhabits-core`（复用 `AndroidDatabase` + `SQLModelFactory` + `LoopDBImporter` 零侵入读写 `uhabits.db`）+ Room `looplog_ext.db`（`HabitMetaExtDao`、`MedScheduleDao`、`HabitEntryLogDao`）。
- **首页上下分区**：
  - 上半区：瘦身两行「每日喝水」卡（点击弹二级饮水流水抽屉）+ 无左侧空心圆「定时用药」卡（计划时间 vs 右侧 `服药`/`✓ 实际时间`）+ 展开的数值快捷卡。
  - 下半区：共享 5 日日期标尺（支持右滑回看与回今日）+ 严格对齐 4 状态格（实心 ✓ / 今日虚线 / 漏打浅灰 / 休息日 `−`）+ **单击今日、长按 450ms 补卡防误触** + 今日未练时才显示的「去开练」紧凑条。
- **`+ 新建` 两步流**：底部选型抽屉（基础习惯 vs 单例专属组件）→ 带顶部实时迷你卡片预览的专属配置页（是非 4 频率 / 数值至少与不超过 / 喝水体重推荐 0 修改保存 / 用药时间轴同点合并与疗程归档 / 训记联动轮换）。
- **通知提醒**：WorkManager / AlarmManager 多时段场景通知（饭前/饭后/随餐/睡前、饮水间隔提醒，通知栏快捷操作直达打卡）。

### Phase 3：「训记」「身体」「轨迹」三大业务闭环
- **训记 Tab + 实时训练页**：
  - 首屏：自由训练卡 + 本周容量与肌群恢复提示 + 分化模板（次要模板淡色描边按钮）+ 近期训练记录；右上角收口「动作库」抽屉/子页。
  - 实时训练：自动带入上次成绩、`⏱ 休 90s`、单手勾选触发 Foreground Service 组间倒计时（锁屏/通知栏同步），完成后弹出数字滚动结算卡并触发「力量训练」习惯自动打卡。
- **身体 Tab**：
  - 顶部动态 3 卡（体重含 BMI / 体脂率 / 瘦体重与目标进度）+ 平滑贝塞尔折线图 + 下半屏历史体测明细与身体围度记录。
  - 方案 1-3 同步通道：BLE 体脂秤扫描直连、Android Health Connect 读取、SAF 文件选择器一键导入华为/小米/OPPO 导出包。
- **轨迹 Tab（纯只读聚合总览）**：
  - 顶部月度摘要条 → 中部聚合月历（右上角可点击 `习惯` 热力图 / `训记` 推拉腿标签 / `体测` 体重微标筛选，受模块开关动态控制）→ 底部当日只读快照（空日期「这一天还没有留下记录」，点击仅看只读明细，无编辑控件）。
- **跨模型 Code Review & 真机验收**：Gemini ↔ Codex 交叉审查关键数据库迁移、并发与前台服务保活，确保原版 Loop `.db` 导入零丢失。
