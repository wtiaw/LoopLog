# LoopLog 交互预览

打开 [loop-demo.html](../loop-demo.html) 即可离线体验。桌面端默认四屏并排，手机端从训记开始。数据只保留在当前页面，刷新后恢复初始状态。

- 选择「今天补练背部」查看调课，再确认开练。点一次组数开始休息计时，完成后可在轨迹里查看当天记录。
- 选择「帮我排计划」体验新手引导。生成的课表使用示例规则，部分排期只演示界面变化。

![小米 15 模拟器上的训记与组间计时](../xiaomi15-preview.png)

## Android 预览包

独立包名为 `design.looplog.motionpreview`，适用于 Android 11 及以上。预览使用系统 WebView 加载内置网页，与正式版的数据相互独立。

在 Windows 仓库根目录使用 PowerShell 7.3 或更高版本执行以下命令。需要 JDK 17、Android SDK Platform 36、Build Tools 36.0.0 和 Android 默认调试密钥。SDK 路径可通过参数 `-Sdk` 指定。

```powershell
./docs/design/preview/build.ps1
```

构建结果位于 `build/LoopLog-Preview.apk`，使用本机调试密钥签名。不同密钥构建的预览包如需互换，请先卸载旧预览包。
