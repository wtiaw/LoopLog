# LoopLog HarmonyOS NEXT 原生客户端（ArkTS · API 12）

LoopLog HarmonyOS NEXT 版基于 **Stage 模型 + ArkUI 声明式范式（API 12）** 构建，与 Android 版保持一致的 **Warm Soft（和蔼圆润）** 视觉语言与核心能力：

- **统一色板与深浅色主题**：暖浅色 `#FBF8F3` / 暖深色 `#1D1916`，搭配鼠尾草绿（`#5B9A8B` 习惯）、暖珊瑚橙（`#E8835C` 训记）、天水蓝（`#5B9BD5` 饮水）与琥珀金（`#D99B4E` 用药/体测）。
- **四大核心页签（统一 42vp 顶栏）**：
  - **习惯**：每日打卡矩阵、喝水快捷胶囊、定时用药时段。
  - **训记**：分化模板、动作库与组间计时。
  - **身体（`BodyTab.ets`）**：体重 / 体脂率 / 瘦体重 3 项动态 KPI、Canvas 三次贝塞尔交互趋势图（支持 `体重 kg` / `体脂 %` / `BMI` 切换）、历史体测左滑编辑删除、2×2 身体围度，以及 Health Service Kit / BLE 蓝牙体脂秤 / 华为·小米·OPPO CSV 导入。
  - **轨迹（`TrackTab.ets`）**：纯只读月度汇总、周一至周日 7 列聚合日历（支持 `全部` / `习惯` / `训记` / `身体` 筛选）、日记录只读快照，以及设置抽屉（外观、模块按需开关、身高/目标体重、使用指引）。
- **三大原生桌面服务卡片（`FormExtensionAbility`）**：
  - `TodayCard`（2×4）：今日概览与快捷打卡/喝水/服药（鼠尾草绿渐变 + 24vp 圆角）。
  - `WaterCard`（2×2）：每日喝水进度与 `+200` / `+300` 一键补水（天水蓝渐变 + 24vp 圆角）。
  - `MedCard`（2×4）：定时用药时段与一键服药打卡（暖琥珀渐变 + 24vp 圆角）。

---

## 目录结构（`harmonyos-next/entry/src/main/ets/`）

```text
entry/src/main/ets/
├── model/LoopLogModels.ets              # 核心领域模型与设置类型定义
├── core/
│   ├── BodyMetricCalculator.ets         # BMI 与瘦体重计算
│   └── TrackAggregator.ets              # 月度轨迹日历聚合逻辑
├── data/LoopLogStore.ets                # 本地持久化与状态同步仓库
├── theme/WarmSoftTheme.ets              # Warm Soft 浅/深色盘与标签映射
├── entryability/EntryAbility.ets        # 主应用入口 Ability
├── entryformability/EntryFormAbility.ets# 原生桌面服务卡片生命周期与事件处理
├── pages/Index.ets                      # 底部导航与 4 大 Tab 容器
├── components/
│   ├── HabitsTab.ets                    # 习惯 Tab
│   ├── TrainTab.ets                     # 训记 Tab
│   ├── BodyTab.ets                      # 身体 Tab
│   └── TrackTab.ets                     # 轨迹 Tab（只读总览 + 设置抽屉）
└── widget/
    ├── TodayCard.ets                    # 2×4 今日概览服务卡片
    ├── WaterCard.ets                    # 2×2 每日喝水服务卡片
    └── MedCard.ets                      # 2×4 定时用药服务卡片
```

---

## 环境准备与 DevEco Studio 5.0+ 打开步骤

1. **安装工具**：安装 **DevEco Studio 5.0 Release 或更高版本**（内置 HarmonyOS NEXT SDK API 12+）。
2. **打开工程**：
   - 启动 DevEco Studio，选择 **Open**。
   - 选中本仓库下的 `harmonyos-next` 目录打开工程。
   - 等待 `hvigor` 自动完成依赖解析与索引同步。

---

## 自动签名（Automatic Signing）与真机运行

在 HarmonyOS NEXT 真机上安装运行必须完成签名配置：

1. 使用 USB 数据线将 **HarmonyOS NEXT 真机** 连接到电脑，并在手机端开启 **开发者模式** 与 **USB 调试**（设置 → 系统 → 开发者选项）。
2. 确认 DevEco Studio 顶部设备下拉栏已识别到真机。
3. 打开菜单 **File → Project Structure... → Project → Signing Configs**。
4. 勾选 **Automatically generate signature**，点击 **Sign In** 登录华为开发者账号（个人免费账号即可用于真机调试签名）。
5. 等待自动生成调试证书、Profile 与 `.p7b` 配置后点击 **OK**。
6. 点击工具栏绿色 **Run 'entry'** 按钮（或 `Shift + F10`），即可将 LoopLog 编译并安装到 HarmonyOS NEXT 手机上。

---

## 添加三大原生服务卡片到 HarmonyOS 桌面

安装运行 LoopLog 后，可通过以下任一方式将服务卡片添加到手机桌面：

1. **从桌面直接添加**：
   - 在 HarmonyOS NEXT 桌面双指捏合，进入桌面编辑态，点击底部的 **服务卡片**。
   - 搜索或找到 **LoopLog**，在卡片预览中左右滑动选择：
     - **今日概览（`TodayCard`，2×4）**
     - **每日喝水（`WaterCard`，2×2）**
     - **定时用药（`MedCard`，2×4）**
   - 点击 **添加到桌面** 或长按拖拽至桌面空位。
2. **从应用图标上滑快捷添加**：
   - 在桌面找到 **LoopLog** 图标，轻轻上滑（或长按 → **服务卡片**），即可一键固定所需尺寸的卡片到桌面。
3. **卡片内直接交互**：
   - 在桌面点击 `+200` / `+300`、`服药` 或 `打卡` 按钮，会通过 `postCardAction(action: 'message')` 直接唤醒 `EntryFormAbility.onFormEvent`，后台更新 `LoopLogStore` 并通过 `formProvider.updateForm` 即时刷新桌面卡片，无需跳转打开主应用。
   - 点击卡片头部标题区或空白引导区，则通过 `action: 'router'` 直达主应用对应页面。

---

## 体测同步与扩展能力说明

- **CSV 导出导入**：在 **身体 → ↻ 同步** 中可直接粘贴华为运动健康、小米运动健康 / Zepp Life 或 OPPO 健康导出的 CSV 数据并立即解析入库。
- **Health Service Kit（华为运动健康）**：正式上架或联调 `@kit.HealthServiceKit` 时，需在 AppGallery Connect（AGC）为应用包名开通运动健康数据读取权限并配置对应签名 Profile。
- **蓝牙体脂秤（BLE）**：`BodyTab` 已预留 BLE 直连交互入口；如需启用完整 GATT 设备扫描，请确认 `module.json5` 已声明 `ohos.permission.ACCESS_BLUETOOTH` 并在运行时完成授权。
