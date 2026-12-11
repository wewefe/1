# Pilot 2 开启插件后后台启动项目 App 执行方案

2026 年 12 月 10 日 · 基线 App 2.0.6 · MSDK 5.21.0 · 目标设备 DJI RC Plus 2

## 目标与完成条件

操作员在 DJI Pilot 2 的插件管理中，将本项目的开关从关闭切到开启一次。项目主进程已退出时，Pilot 唤起它；主进程仍在时，复用原进程建立会话。Pilot 始终显示在前台，操作员无需先点桌面 App 或插件卡片。现场已连接甲烷负载时，第一次启用即可在 Pilot 浮窗看到本次会话的新读数。[DJI 插件操作流程](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/basic-introduction/overview.html)

按日常使用场景实施，即 App 已在遥控器上完成首次部署与激活。全新安装、系统强行停止分别验证并说明可用的用户路径。MQTT 和云端遥测目前由项目主界面启动的业务服务负责；本功能以后台启动、Pilot 连接和甲烷数据为验收目标。[可行性分析报告](Pilot2插件管理页后台启动App可行性分析报告.md) · [现有业务服务](app/src/main/java/com/kingfisheruav/uavbase/services/ApplicationForegroundService.kt#L117)

## 修改边界检测

本功能的修改范围从 **Pilot 开启本插件** 开始，到 **后台主进程建立有效会话、已有负载恢复收数** 为止。每处代码改动都要对应第二步中的一个实际失败现象。若当前包已通过验收，预期交付为验收记录，功能代码增量为零。

### 实施前记录基线

在仓库根目录记录 `git rev-parse HEAD` 和 `git status --short --untracked-files=all`。分别保存 `git diff --binary` 与 `git diff --cached --binary` 的结果；对本轮可能编辑且已有改动的文件另存开工前原文，对已有未跟踪文件记录路径和哈希。这些记录放在本地工作目录之外的临时位置，供交付时逐段比较。

编写方案时，工作区已有构建脚本、三套环境配置、`ApplicationForegroundService.kt`、`MqttManager.kt`、`ConstantUtil.kt`、字符串资源和插件合约的修改，也有未跟踪的报告及拍照复测记录。实施当天重新取样。尤其注意：即使本轮需要修改同一个服务或合约，也只有开工后新增且对应故障的代码段可以计入本功能。

### 按故障限定可改内容

| 实测触发条件 | 可改内容 | 越界信号 |
| --- | --- | --- |
| 最终 APK 缺失或错误声明 SDK 绑定入口 | 修正引起差异的插件合约、清单或依赖合并项，用最终 APK 复核 | 修改包名、签名、环境地址，或新增权限、导出其他服务来尝试唤醒 |
| 已有主进程，首次启用未建立会话 | 修正 `ZkApplication`、`MsdkRepository` 中已定位的初始化、注册或连接处理；按需记录 PID、会话号和状态 | 自动打开 `MainActivity`、启用开机自启或新增常驻服务 |
| 已连接却未开始收数，或重新启用后重复收数 | 修正 `PayloadRepository` 中的会话启动、订阅去重或旧订阅清理 | 改动甲烷协议、过滤或告警阈值、浮窗绘图算法、历史数据结构 |
| 项目界面退出时误清理了仍由 Pilot 使用的资源 | 修正 `ApplicationForegroundService` 与共享资源使用方之间的释放时机 | 顺带启动 MQTT、遥测、直播，或改动飞控、航线、云台、相机业务 |

### 交付前判定

1. **检查实际增量。** 再取一次工作区、暂存区和未跟踪文件清单。干净文件直接审查差异；已有改动的文件用 `git diff --no-index -- <开工前副本> <当前文件>` 逐段核对。记录每处增量的“文件及方法、对应故障、验证证据、判定”。若形成提交，再核对提交中的实际差异；若交付 APK，则记录构建所用源码是否含既有差异，以及实测包的哈希。
2. **检查行为边界。** 冷启动时先停在管理页，确认开关关闭时未开始甲烷会话；开启后确认 Pilot 始终在前台、项目主界面没有启动，且未因开关动作新拉起 `ApplicationForegroundService`。在进程复用和重新启用用例中，确认一次连接只有一个有效会话、旧监听不再交付样本。若修改了共享资源释放，再验证从桌面打开 App、退出界面、返回 Pilot 的原有路径。
3. **给出结论。** 所有本轮差异均可对应故障及验证证据，且相关行为检查通过，记录为“通过”。同一文件的既有改动与本轮改动无法区分，或相关实测尚缺，记录为“待核实”并列明缺项。发现范围外增量，记录为“越界”，从本功能交付中分离后复查，保留工作区原有修改。基线中已经存在的差异单独披露，避免误算为本轮新增或擅自回退。

## 第一步：用当前安装包建立基线

1. 在地面测试遥控器上记录 Pilot 构建、Android 版本、插件版本及 APK 哈希。当前已核对的 `envProduct` 2.0.6 包为 `com.kingfisheruav.uavbase.v3`，SHA-256 为 `9F2E003579964A8D92D8739374759CD15F64274BA0A3DB1370E973D159D3F5EF`。最终 APK 已包含 SDK 注册服务和导出的 `dji.open.pilot.client.ClientService`。
2. 关闭插件开关并保留应用数据，使已激活的项目主进程退出。在测试机上可在解除绑定、退出项目界面后用 `adb shell am kill com.kingfisheruav.uavbase.v3` 尝试结束可回收的后台进程。以实查结果为准：点开关前 `pidof` 应无主进程，当前用户的包状态应为 `stopped=false`。若仍有进程，这一轮转作进程复用测试。既有 2.0.5 的 20 轮测试都先手动启动过 App，不能作为此次冷启动基线。[既有测试记录](Pilot2甲烷插件首次启用无数据修复报告.md)
3. 先开始录屏和系统日志采集，在插件管理页再次确认开关和 PID，记下点击时刻，只打开开关一次。用下列只读命令在点击前后取样，并保留系统的进程启动事件。用 Pilot 的连接状态、系统绑定方、屏幕前台应用和项目日志交叉确认结果。

   ```powershell
   adb shell pidof com.kingfisheruav.uavbase.v3
   adb shell dumpsys package com.kingfisheruav.uavbase.v3
   adb shell dumpsys activity services com.kingfisheruav.uavbase.v3
   adb shell dumpsys activity activities
   ```

4. 记录三个时刻：第一次出现项目主进程、Pilot 首次显示已连接、甲烷与光强首个新样本。前两项可在无飞机时单独观察。生产版的 `AppLog.i` 受 `BuildConfig.DEBUG` 控制；优先取现有设备日志中的 `app_start`、`MainActivity start`、`methane_session_start`、`methane_first_dual_sample` 和 `methane_first_render`。只有连接状态仍无法判读时，才在 `MsdkRepository` 的状态变化处用现有 `LogUtil.recordLog` 补一条含 PID、会话号和状态的诊断记录。[日志开关](app/src/main/java/com/kingfisheruav/uavbase/utils/AppLog.kt#L10) · [设备日志](app/src/main/java/com/kingfisheruav/uavbase/utils/LogUtil.kt#L76)

## 第二步：按第一个失败环节实施

| 基线观测 | 具体动作与代码落点 |
| --- | --- |
| 开启一次就出现新 PID、Pilot 已连接，带负载时已收数 | 复用现有实现，直接进入回归。项目已经在 `ZkApplication.onCreate()` 初始化 SDK，在主进程观察 Pilot 会话。无须为这次操作另建服务或启动主界面。[应用初始化](app/src/main/java/com/kingfisheruav/uavbase/ZkApplication.kt#L212) |
| 点击后无主进程，或新进程立即退出 | 查系统启动、绑定和崩溃记录。先核对**实装 APK** 的包名、启用状态、两个 SDK 服务和插件合约，再核对 Pilot 与 MSDK 版本。发现打包差异则修正对应的合约或依赖合并；若宿主没有发起绑定，向 DJI 提供版本、开关录像和系统记录。若系统已经启动进程，按首次崩溃堆栈修复。[插件合约](app/src/main/res/xml/dji_open_pilot_plugin.xml) · [构建依赖](dependencies.gradle#L4) · [DJI 版本配对](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/basic-introduction/version-compatibility.html) |
| 主进程存活，Pilot 未连上 | 在 `ZkApplication` 和 `MsdkRepository` 对齐进程启动、`REMOTE_PILOT` 初始化、注册结果和连接回调。确认是激活、版本兼容、初始化失败还是回调遗漏，再修复对应分支。沿用 `checkAndRegisterSDK()` 的防重复初始化逻辑，以真实 `CONNECTED` 创建会话。[SDK 初始化](app/src/main/java/com/kingfisheruav/uavbase/services/MsdkRepository.kt#L341) · [会话状态](app/src/main/java/com/kingfisheruav/uavbase/services/MsdkRepository.kt#L492) |
| Pilot 已连接，已知正常的负载没有新样本 | 依次核对主进程是否观察到非零 `pilotSession`、SDK 注册、飞控上线和端口订阅。问题若出在负载启动或恢复，修正在 `PayloadRepository` 的现有运行逻辑内；重复回调共用同一会话，断连后清理旧订阅。沿用现有甲烷协议和浮窗绘图。[会话观察](app/src/main/java/com/kingfisheruav/uavbase/ZkApplication.kt#L250) · [负载启动与收数条件](app/src/main/java/com/kingfisheruav/uavbase/repository/PayloadRepository.kt#L328) |
| 平时可后台运行，但打开项目界面再退出后中断 | 重现并确认 Pilot 此时仍绑定。核对 `ApplicationForegroundService.onDestroy()` 对共享负载及注册状态的清理。若证明确有冲突，仅调整共享资源的释放时机：Pilot 会话有效时保留其监听，项目业务服务仍清理自己的任务，最后一个使用方退出后再释放共享资源。[界面启动入口](app/src/main/java/com/kingfisheruav/uavbase/MainActivity.kt#L1132) · [服务清理入口](app/src/main/java/com/kingfisheruav/uavbase/services/ApplicationForegroundService.kt#L160) |

## 第三步：真机回归与交付

| 场景 | 通过条件 |
| --- | --- |
| 已激活，开关关，无主进程 | 开启一次后出现新主进程，系统记录显示 Pilot 绑定 `ClientService`，Pilot 已连接并持续在前台。全程没有启动项目主界面，也无需再次拨动开关。 |
| 已激活，开关关，主进程已在运行 | 开启一次，PID 不变，新连接只建立一个有效会话；有负载时验证每个有效样本只处理一次。 |
| 有甲烷负载，停用后重新启用 | 首次启用收到当次浓度和光强并提交绘图。停用后旧会话停止；再次启用有新的会话及新样本。记录关闭和重开的时刻，排除缓存曲线。 |
| 手动进入项目界面再返回 Pilot | 用户仍可通过现有入口打开主界面，回到 Pilot 后同一有效会话继续收数，不重复注册监听。 |
| 刚安装从未打开，或已在系统设置中强停 | 两种状态分别记录一次开启后的 PID、绑定、激活与连接结果。首次需要联网激活或交互授权时，记录部署步骤；强停后需要手动恢复时，记录目标固件的实际行为。[DJI 首次部署流程](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/developer-guide/quick-start.html) |

建议首轮各做 5 次普通冷启动与进程复用，并列出成功数、总次数及从点击到就绪的耗时。若发生失败，保留原轮记录并按第二步定位；修复后用同一设备和条件重跑。业务代码有改动时，从 `source` 目录执行 `.\gradlew.bat :app:testDebugUnitTest :app:assembleEnvProduct`，同时验证现有运行时重启及订阅清理用例。若基线已满足全部日常场景，交付当前包的验收记录即可。[运行时重启用例](app/src/test/java/com/kingfisheruav/uavbase/utils/RestartableRuntimeStateTest.kt) · [订阅回归用例](app/src/test/java/com/kingfisheruav/uavbase/repository/MethaneSubscriptionsTest.kt)

实施结束时交付目标 APK 哈希、逐轮结果、关键系统及设备日志，以及逐项修改边界结论，并注明已验证的 Pilot 构建与首次部署条件。若需发布修复包，保留经过核对的基线包和对应改动，以便发生启动或收数回归时恢复原版本。
