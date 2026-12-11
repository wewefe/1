# DJI Pilot 2 开启插件开关后后台启动项目 App 可行性分析报告

2026 年 12 月 10 日 · 项目 App 2.0.6 · DJI MSDK 5.21.0 · 目标遥控器 DJI RC Plus 2

## 结论

**可行。** 对已完成首次激活的设备，操作员在 Pilot 2 的插件管理中将本插件从“关闭”切到“开启”，项目已有一条由 Pilot 唤起后台进程、建立连接并启动甲烷采集的路径。整个过程可以让 Pilot 保持前台，操作员无需先点桌面 App。若项目进程已在运行，可在原进程中接入本次会话。DJI 的标准流程将“启用插件”和“点击浮窗进入插件界面”列为两个独立动作。[DJI 插件启用流程](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/basic-introduction/overview.html)

**先用现有 2.0.6 包验证即可，暂不需要开发新的启动入口。** 当前已核实安装包与项目代码；仍缺一项直接证据，即在目标 Pilot 构建上，点击开关前确认项目主进程不存在，点击一次后观察到由 Pilot 发起的后台冷启动。本次未进行新的遥控器实测。

## 开关打开后，项目会执行哪些步骤

| 时机 | 已核实的项目行为 | 如何判定 |
| --- | --- | --- |
| Pilot 启用插件 | 生产 APK 包含 SDK 提供的注册服务和已导出的 `dji.open.pilot.client.ClientService`。当 Pilot 绑定并创建这个服务时，Android 可以启动项目主进程，无需创建项目主界面。 | 新进程 PID 和系统服务绑定记录可证明冷启动；已有进程时观察原 PID。 |
| 进程开始运行 | `ZkApplication.onCreate()` 调用 `checkAndRegisterSDK()`，以 `REMOTE_PILOT` 模式初始化 MSDK。代码对已注册、初始化进行中两种情况均做了处理。 | 对照进程启动日志与 SDK 注册状态；Pilot 始终是屏幕上的应用。[应用初始化](app/src/main/java/com/kingfisheruav/uavbase/ZkApplication.kt#L218) · [SDK 初始化](app/src/main/java/com/kingfisheruav/uavbase/services/MsdkRepository.kt#L341) |
| Pilot 连接就绪 | 首次进入 `CONNECTED` 时创建会话并设置插件浮窗，主进程启动负载逻辑。相同连接状态重复上报时沿用会话，负载逻辑也有防重复启动检查。 | 查看 `onRemoteServerStateUpdated: CONNECTED`；打开项目主界面是另一个用户操作。[连接状态处理](app/src/main/java/com/kingfisheruav/uavbase/services/MsdkRepository.kt#L492) · [会话启动入口](app/src/main/java/com/kingfisheruav/uavbase/ZkApplication.kt#L250) |
| 飞控与甲烷负载就绪 | 会话有效、SDK 已注册且飞控在线时，项目进入甲烷接收流程。实际负载供数后可更新浓度、光强和浮窗。 | 查看同一会话的 `methane_first_dual_sample` 和 `methane_first_render`。飞机或负载未接入时，可单独验收后台进程及 Pilot 连接。[甲烷接收条件](app/src/main/java/com/kingfisheruav/uavbase/repository/PayloadRepository.kt#L379) |

核查对象为包名 `com.kingfisheruav.uavbase.v3` 的本地 2.0.6 生产 APK。使用 Android 打包工具读取了其最终清单，确认 `ClientService` 为启用、导出状态。可用 SHA-256 `9F2E003579964A8D92D8739374759CD15F64274BA0A3DB1370E973D159D3F5EF` 核对后续实测使用的包。[Android 服务绑定机制](https://developer.android.com/develop/background-work/services/bound-services)

### 如果还要求 MQTT 和遥测同时上线

这部分需要额外改动。当前 `MainActivity.onStart()` 负责启动 `ApplicationForegroundService`，该服务创建时才执行其 MQTT 重连、下行监听和遥测调度。仅唤起 `ClientService` 的冷启动流程不会经过这个界面入口。因此可以把“后台收甲烷”和“云端收到遥测”分别验收；若两者都要随开关开启，应让界面和 Pilot 会话共用所需业务的启动和清理逻辑，避免同一设备重复订阅或上报。项目目标 API 为 34，在 Android 12 及以上从后台再启动前台服务受到系统条件限制，不能仅凭一次 Pilot 连接回调认定可以直接启动该服务。[界面入口](app/src/main/java/com/kingfisheruav/uavbase/MainActivity.kt#L1132) · [后台服务承担的业务](app/src/main/java/com/kingfisheruav/uavbase/services/ApplicationForegroundService.kt#L117) · [Android 后台启动前台服务限制](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)

## 现有证据与验收方法

2026 年 12 月 9 日，RC Plus 2、Pilot `root-develop-40135` 和插件 2.0.5 的 20 轮地面记录均显示，开启插件一次后，首个会话就收到了甲烷、光强并提交了浮窗绘图。每轮都先强停、再手动启动项目 App，然后才打开 Pilot 开关。因此这 20 轮支持“启用后收数”，尚未覆盖本次最关心的“由开关启动进程”。[既有真机报告](Pilot2甲烷插件首次启用无数据修复报告.md) · [20 轮原始记录](test-results/pilot-methane-20261209/cold-start.csv)

**首选验证场景**是在已激活的遥控器上保留应用数据，使插件开关关闭、项目主进程已退出且应用未被强制停止。进入插件管理页，在点开关前再次核对 PID，然后只开启一次。用系统记录核对 PID、`ClientService` 绑定方及前台 Activity，用项目日志核对连接和业务。验收成功应同时看到**新主进程出现、Pilot 连上插件、Pilot 始终在前台**，全程没有手动打开项目 App。如果点开关前已有主进程，该轮按进程复用记录，另取冷启动样本。记录实际 APK、Pilot 构建、Android 版本、各场景成功次数及从点击到就绪的耗时。

| 另需覆盖的初始状态 | 操作及通过条件 |
| --- | --- |
| 进程已运行、插件开关关闭 | 开启一次。在原 PID 中建立会话，Pilot 持续可见；检查一份监听和一份样本，避免重复启动业务。 |
| 系统设置中已强制停止 App | 保留数据，不先重开 App，手动启用一次。单独记录 Pilot 能否发现及唤起该包、是否需要额外用户操作。强停会设置 Android 的 stopped 状态，应与普通进程回收分别报告。[Android 停止状态](https://developer.android.com/reference/android/content/Intent#ACTION_PACKAGE_UNSTOPPED) |
| 全新安装且从未打开 App | 保持联网，记录首次启用能否完成 App Key 激活、所需授权是否要用户进入界面。若需一次部署操作，完成后再验证日常开启开关的路径。[DJI 首次激活步骤](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/developer-guide/quick-start.html) |
| 已通过开关启动且正在收数 | 关闭插件，确认本会话结束且停止接收；再次开启，确认新会话收到新样本、旧数据和旧监听不串入。停用后的进程可由 Android 保留。 |

**实施决策。** 若普通冷启动通过，沿用当前启动入口交付；若点击后一直无主进程，优先核对 Pilot 是否尝试绑定服务、包名和版本配对；若已有进程但一直未连接，查 SDK 激活、兼容错误及注册日志；若已连接却无甲烷，再查飞控在线状态、负载订阅和首包。这样能把修改落在实际中断的环节。[DJI 插件链接状态](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/tutorials/IRemoteLinkManager-open.html) · [DJI 版本配对](https://developer.dji.com/doc/mobile-sdk-tutorial/cn/Open-Pilot/basic-introduction/version-compatibility.html)
