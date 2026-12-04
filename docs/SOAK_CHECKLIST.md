# 30 分钟头戴机浸泡与稳定性清单（SOAK CHECKLIST）

> 适用作品：**灯下回信 / Letters Under the Lamp**（`io.github.boulea7.lampletters`）
> 对应赛事门槛：`docs/VIBELAB_RULES.md` §稳定性（连续运行 30 分钟无崩溃、卡死或数据丢失）与 `docs/SPEC.md` §12.4。
> 本清单分两部分：**A. 自动化 45 模拟分钟浸泡**（仓库内 `SoakSimulationTest`，每次构建都跑）与 **B. 头显真机 30 分钟协议**（由创作者本人在 PICO Space Pro 上执行；Agent 不连接、不操作头显，`adb` 命令也由本人运行）。

---

## A. 自动化浸泡模拟（已随仓库运行）

### A.1 测试是什么

`app/src/test/kotlin/io/github/boulea7/lampletters/soak/SoakSimulationTest.kt` 是**纯 JVM** 测试（不依赖 Robolectric/Android 框架），用固定随机种子 `20261204` 与可推进的 `MutableClock`（起点固定为 2026-12-04 12:00 +08:00）驱动真实的会话核心：

- 时钟按 **16ms 帧**推进（与 `EnvelopeCard` 注视进度环的 `delay(16L)` 帧循环同 cadence），共 **168,750 帧 = 45 模拟分钟**；
- 约每模拟秒产生 1 个带种子的用户动作（活跃 39 分钟共 **2317** 个动作；两个各 3 分钟的暂停窗不产生动作）；
- 覆盖：会话开始 / 两次暂停 / 恢复 / 结束、4 次模拟冷启动重建、语言切换 118 次、季节/字号/行距/灯参数/开关设置 199 次、草稿编辑 251 次、普通信保存 172 次、未来信封存 184 次（解锁时刻压缩到 5–40 模拟分钟后，可在同一轮内观察 SEALED→DUE_READY 成熟与到期提示）、启封（完整注视 191 次、捏合/按钮立即路径 112 次、视线离开衰减放弃 53 次）、锁定信强开被拒 195 次、滚动记忆 230 次、导出标记 84 次、删除 116 次、清空全部 3 次；
- 持久化走**真实的 `LampFileStore` + `CoreJson` + 原子写**到 JUnit 临时目录：**12 次**全量 save/load 深比较往返（含 2 次暂停落盘、9 个 5 分钟检查点、1 次终态）、**4 次**新 store 实例冷启动重建、**1 次**损坏文档隔离恢复演练；
- 提交去重 `SubmissionGuard` 用同一假时钟驱动，每次提交都验证同帧重复被吞（累计 357 次突发抑制计数）。

### A.2 断言的不变量与命名上限

| 结构 | 上限 / 不变量 | 本轮峰值 |
| --- | --- | --- |
| `letters`（内存信件集合） | 测试信封上限 `SoakConfig.MAX_LETTERS = 400`（生产无人工上限：每封信来自一次显式提交，删除/清空会移除） | 226 |
| `readingStates`（已读/滚动 Map） | `size <= letters.size`，且每个 key 都对应现存信件（控制器删除/清空同步移除） | 114 |
| `DueNotifier.notifiedDueIds`（到期提示去重 Set） | 本次新增 `forget/prune` 并接线删除/清空后，`trackedCount <= letters.size` | 27 |
| `SubmissionGuard` | 恒定 1 个最近 key + 2 个时间戳（无集合增长；既有测试锁定其“仅最近 key”契约） | 常量 |
| Toast | 只保留最新一条 `LampToast`；`toastSeq` 为 Long 单调递增，断言 `< 100_000` | 35 |
| `DwellTracker` | 标量状态；`progress ∈ [0,1]`、`accumulatedMs ∈ [0,1000]`、相位机合法迁移 | — |
| 原子写临时文件 | 每次往返后目录内 `*.tmp` 残留 = 0（唯一临时名 + rename） | 0 |
| 损坏隔离文件 | 本轮注入 1 次损坏，产生 1 个 `*.corrupt-<ts>.json` 并恢复空文档 | 1 |
| 统计/排序 | 种类三分和、状态四分和均等于总数；opened/exported/unread 计数与模型一致；所有计数器非负；`DeskOrdering` 三级键（状态 rank → 解锁时刻 → 创建时间倒序）相邻有序 | 通过 |
| 持久化相等 | 用户信列表、`reading_state` Map、草稿经 JSON 往返后与内存快照**逐字段相等** | 12/12 |

性能：模拟引擎本身墙钟 **773 ms**（要求整测 < 20 s；整个 `SoakSimulationTest` 类含 3 个测试方法——主浸泡、同种子轨迹可复现、真实 `LampLettersController` 1200 次公开 API 突发——在 Gradle 任务内秒级完成）。固定种子两次运行的动作计数与最终世界签名完全一致（`fixedSeedProducesIdenticalTraceAndCounts`）。

### A.3 复现命令

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline :app:testDebugUnitTest \
    --tests "io.github.boulea7.lampletters.soak.SoakSimulationTest" \
    --tests "io.github.boulea7.lampletters.core.state.DueNotifierPruneTest" \
    --tests "io.github.boulea7.lampletters.ui.reader.LetterImageExporterTest"
```

主浸泡运行后会把人类可读报告写到 `app/build/soak/soak-report.txt`（构建产物，不入库）。

> 夹具确定性说明：`StoreScreenScreenshotTest` 的书桌夹具用 `LocalDate.now().plusDays(3)` 造未来信并调用真实 `controller.tick()`，卡片倒计时的“小时”分量取自运行时刻墙钟。因此在不同钟点重跑 `:app:recordStoreScreens` 时，5 张书桌 PNG 中锁定卡倒计时的个别数字像素会变化（像素级差异仅一个字形、约 200 像素），读者/写信台两张不含倒计时的 PNG 逐字节不变；布局与其余像素完全一致。这是营销截图夹具的时间相关性，不是应用缺陷（真机倒计时本就应随时间变化）。刷新书桌帧后需按 `store/README.md` 重跑 `tools/make_poster.py` 合成海报/detail-1。

### A.4 自动化覆盖不到、必须靠 B 部分真机协议的内容

- 真实 Compose 重组、帧调度与 90/120Hz 渲染负载、`rememberInfiniteTransition` 台灯呼吸动画的 GPU/耗电；
- PICO Spatial SDK 6.3.4 的窗口容器、Augment/Subwindow、注视/捏合/手柄输入链路与 `Local*` 平台对象；
- 真实 `MediaPlayer`（CC0 启封铃声）与 Spatial `AudioResource` 的音频服务、并发与释放、扬声器/头显音频路由；
- 触觉 LRA 硬件；`Bitmap`/`StaticLayout` 在真实 Android 图形栈上的内存与回收（Robolectric 仅覆盖 PNG 产出与尺寸）；
- 真机内存（PSS/Java heap/native）、发热与降频、电池、系统杀后台、`am force-stop` 后的进程重建；
- 头显实际佩戴、注视射线漂移、控制器电量与连接。

---

## B. 头显真机 30 分钟浸泡协议（创作者本人执行）

> 原则：用**与提交同版**的 APK（建议先按 `skills/vibelab-publish/SKILL.md` §6 构建；本地头显调试可加 `-Pvibelab.localDebugSigning=true` 出 debug 签名 release 包再 `adb install`）。全程不联网也可完成（应用无网络权限）。建议在电量 > 50%、室温正常、头显不充电或记录充电状态下进行。

### B.1 开始前准备（约 5 分钟）

1. 记录：日期、设备型号（PICO Space Pro）、系统版本、应用版本 `0.1.0` 与完整 Commit SHA（`git rev-parse HEAD`）、APK 来源（debug/unsigned+本地签名）。
2. 头显开启开发者选项与 USB 调试，连接 Mac，确认 `adb devices` 能看到设备（以下命令在 Mac 终端由本人运行；SDK 路径 `~/Library/Android/sdk/platform-tools/adb`）。
3. 清空旧日志并开始抓取（可在一个终端窗口常驻，结束时 Ctrl-C）：

   ```sh
   ADB=~/Library/Android/sdk/platform-tools/adb
   $ADB devices
   $ADB logcat -c
   $ADB logcat -v time > /tmp/lamp-soak-$(date +%Y%m%d-%H%M).log
   ```

4. 记录起始内存与热状态基线：

   ```sh
   $ADB shell dumpsys meminfo io.github.boulea7.lampletters | sed -n '1,25p'
   $ADB shell dumpsys thermalservice | grep -iE "mStatus|Temperature" | head -20
   ```

5. 戴上头显冷启动「灯下回信」，完成首次引导（或点开始），确认书桌主窗、台灯、三封种子信卡片与底部胶囊正常；记下起始时间 T0。

### B.2 每 5 分钟一个循环（共 6 个检查点：T+5/10/15/20/25/30）

每个 5 分钟块内按 `docs/SPEC.md` §12.4 的完整用户路径操作，**三个窗口反复开关累计 ≥ 50 次**（30 分钟内均匀分布）：

1. **浏览书桌**：视线扫过信匣卡片，观察排序（封存→到期→未读→已读）与倒计时；切换季节胶囊（自动/春/夏/秋/冬）与语言（中/EN）各至少 1 次/块。
2. **启封**：对不同卡片分别用四种等价路径——注视约 1 秒等进度环走完、捏合、手柄扳机、点「启封/Open」按钮（键盘/手柄焦点 + Enter 如可用）；对封存中的未来信点「详情/Details」打开锁定面板。
3. **阅读窗**：A−/A+ 调字号到边界（按钮应禁用）、行距 −/＋ 到边界；上下滚动长信，停留后关闭再打开同一封信确认滚动位置记忆；展开/收起出处卡。
4. **写信台**：写一封普通信（标题/收件人可留空）并保存；切到「写给未来的自己」，选明天/后天/一年后日期，写正文后「封入信封」→ 二次确认；故意在确认框上用快速双击/重复捏合验证不会产生两封；用返回键先关确认框再关窗。
5. **导出**：在阅读窗分别导出 TXT 与 PNG（SAF 选一个测试目录），确认文件生成、PNG 可打开且中文无乱码；每块至少 1 次。
6. **设置与数据**：打开设置 Subwindow，拖动亮度/色温滑块、切换减少透明度/降低动态/音效/触觉开关；在锁定面板删除一封未到期未来信；在设置里「清除我的全部信件」并确认（三封种子信应保留）。
7. **窗口与返回**：反复打开/关闭读者窗、写信台窗、设置/锁定 Subwindow；用手柄 B-Y 与系统返回逐层关闭弹层；偶尔用 `adb shell am force-stop io.github.boulea7.lampletters` 杀进程后重新启动，验证草稿、信件、滚动位置、设置恢复（30 分钟内至少做 2 次杀进程恢复）。

每个检查点花约 1 分钟做**观察与记录**（用 B.4 表格），其余时间继续操作。

**同卡连续启封/回看循环（P2 回归，必做）**：任选一封已启封的信（优先三封种子傅雷卡，启封后它会经 `DeskOrdering` 排到已读组并被 keyed `LazyRow` 移动到中卡/peek 位），执行「点该卡『启封/Open』或卡片本体 → 阅读窗打开 → 关闭阅读窗 → 回到书桌」为一轮，**连续 ≥ 50 轮（含卡片在重排后位置变化的轮次）**；每轮都必须再次打开读者窗并有启封反馈（音效/触觉按设置）。另在其中 5 轮里于 600ms 内连续触发 dwell 完成 + 捏合/按钮双触发，确认同一爆发只放行一次（不重复开窗、不叠铃声）。修复前 `EnvelopeCard` 的一次性 `openFired` 布尔在首次打开后永久闩锁，该循环在第 2 轮同卡实例上必然静默失败（无音效、无 Toast、不开窗）；修复后卡片级 `OpenCoalescer` 只合并 600ms 内的同爆发重复， deliberate 再开不受限。自动化对应 `core/state/OpenCoalescerTest`（5 项，含两分钟后再开的回归用例）与 `state/LampLettersReopenGateTest`（同一 id 连续两次 `openLetter` 均 `Opened` 且保留首次 `openedAt`）。

### B.3 每 5 分钟重点观察项（出现即记录时间点与现象）

- **卡顿/掉帧（stutter）**：台灯呼吸光晕、卡片缩放、进度环、窗口开关是否有明显掉帧/停顿；主观分 0（流畅）–3（频繁卡顿）。可选量化：`$ADB shell dumpsys gfxinfo io.github.boulea7.lampletters` 看帧统计与 janky 比例。
- **音频 dropout**：每次启封铃声与保存/选择提示音是否完整、有无中断、重复、爆音或该响不响；连续快速操作时是否出现多个铃声叠加异常。
- **输入丢失（input loss）**：注视进度是否稳定走完、视线移开是否正确消退；捏合/扳机/按钮/返回是否每次都有视觉或触觉/音频反馈；有无“点了没反应”。
- **发热（thermals）**：头显外壳/贴面温度是否明显升高、有无系统降频或高温提示；记录 `dumpsys thermalservice` 状态。
- **内存**：每个检查点运行 B.4 的 meminfo 命令，记录 TOTAL PSS（MB）与 Java Heap/Native 行；重点看是否**单调持续增长**（正常应在窗口开关后回落到相近平台）。
- **日志异常**：在抓取的 log 中检索 `FATAL EXCEPTION`、`ANR in io.github.boulea7.lampletters`、`LampLetters`、`MediaPlayer`、`AudioResource`、`OutOfMemory`；也可随时：

  ```sh
  $ADB logcat -d -v time | grep -E "AndroidRuntime|FATAL|ANR|LampLetters|MediaPlayer|OutOfMemory" | tail -50
  ```

### B.4 可选 adb 只读命令（本人运行，头显正在使用中）

```sh
ADB=~/Library/Android/sdk/platform-tools/adb
PKG=io.github.boulea7.lampletters

# 每 5 分钟：内存快照（TOTAL PSS / Java Heap / Native Heap）
$ADB shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL RSS|Java Heap|Native Heap|Graphics" | head -12

# 图形帧统计（janky frames）
$ADB shell dumpsys gfxinfo $PKG | grep -E "Total frames|Janky frames|50th|90th|99th" | head -8

# 热状态
$ADB shell dumpsys thermalservice | grep -iE "mStatus|ThermalStatus|temperature" | head -20

# 进程是否存活 / 是否有 ANR
$ADB shell ps -A | grep lampletters
$ADB shell dumpsys activity activities | grep -i "lampletters" | head -5

# 杀进程恢复演练（会关闭应用，属预期操作；之后重新戴上冷启动）
$ADB shell am force-stop $PKG
```

> 说明：`dumpsys meminfo` 在 PICO 系统上输出字段可能与手机略有差异，记录 `TOTAL PSS` 与各 Heap 即可；若设备无 `grep` 过滤支持，直接 `$ADB shell dumpsys meminfo $PKG` 人工抄录前 25 行。

### B.5 通过 / 失败标准

**通过（全部满足）**

1. 连续运行 ≥ 30 分钟（含上述全部路径与 ≥50 次窗口开关），无崩溃、无 ANR、无卡死；logcat 无 `FATAL EXCEPTION` / 未捕获异常。
2. 数据不丢失：2 次 `force-stop` 后重启，用户信件、未来信倒计时、草稿、滚动位置、语言/主题/字号等设置与杀前一致；损坏文档（如手工改坏一个 JSON，可选）能被隔离并显示提示而不崩溃。
3. 无持续性内存泄漏迹象：6 个检查点的 TOTAL PSS 在窗口反复开关后呈“锯齿/平台”而非单调爬升；末值/首值比值建议 < 1.5，且 Java Heap 不触及上限、无 `OutOfMemory`。
4. 交互反馈完整：注视/捏合/按钮/返回无持续输入丢失；音频无长时间 dropout 或资源泄漏报错；触觉仅在 deliberate 提交时出现。
5. 热与流畅可接受：30 分钟后无高温降频提示，主观卡顿评分 ≤ 1（偶发可接受），gfxinfo janky 比例无异常高值。

**失败（任一即不通过，需修复后重跑整轮）**

- 任何崩溃/ANR/未捕获异常；
- 杀进程后数据丢失或状态错乱；
- 内存单调增长且伴随窗口开关次数线性上升，或出现 OOM；
- 音频/输入在同一操作上反复失效；
- 明显发热降频或持续严重卡顿。

### B.6 真机记录模板（复制到提交备注或个人记录）

| 检查点 | 时间 | TOTAL PSS(MB) | Java Heap(MB) | 热状态 | 卡顿 0-3 | 音频问题 | 输入问题 | logcat 异常 | 备注 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| T0 基线 |  |  |  |  |  |  |  |  |  |
| T+5 |  |  |  |  |  |  |  |  |  |
| T+10 |  |  |  |  |  |  |  |  |  |
| T+15 |  |  |  |  |  |  |  |  |  |
| T+20 |  |  |  |  |  |  |  |  |  |
| T+25 |  |  |  |  |  |  |  |  |  |
| T+30 |  |  |  |  |  |  |  |  |  |

结论：□ 通过　□ 失败（现象/日志/Commit：________）　执行人：____　设备/SHA：____

---

## C. 30 分钟风险 → 代码位置映射与审计结论

| 风险类别 | 代码位置 | 现状与缓解 | 自动化覆盖 | 真机观察点 |
| --- | --- | --- | --- | --- |
| 台灯呼吸无限动画、每帧分配 | `app/src/main/kotlin/io/github/boulea7/lampletters/ui/desk/DeskScene.kt:101-114`（`rememberLampBreath`：`rememberInfiniteTransition` + `infiniteRepeatable` Reverse）；前台灯层 `DeskLampFront` 同函数 | Compose 无限过渡随组合生命周期自动取消；`reduceMotion=true` 直接返回常量 `1f`，不创建过渡；绘制用 `DrawScope` 复用，无每帧集合/对象累积 | 截图测试以 `setReduceMotion(true)` 渲染（确定性）；浸泡测试不渲染 Compose | 30 分钟 GPU/耗电、呼吸是否卡顿；开/关「降低动态」对比 |
| 每卡片 60fps 注视帧循环 | `ui/desk/EnvelopeCard.kt:127-139`（`LaunchedEffect(letter.id)` + `while(true){ tracker.tick; delay(16) }`）；状态机 `core/state/DwellTracker.kt` | 纯算术；IDLE 时 `progress=0f` 写入 Compose state 为等值 no-op，不触发重组；`LaunchedEffect` 随卡片离开 LazyRow 组合取消；时间差累计使帧率不影响 1s 时长 | `SoakSimulationTest` 以 16ms 帧驱动 244 个手势（完成 191/捏合 112/衰减放弃 53/恢复路径）；`DwellTrackerTest` 9 项 | 注视进度环流畅度、多卡片滚动后循环是否停止、输入响应 |
| 书桌 30s 倒计时 tick | `ui/desk/MainDeskScreen.kt:134-139`；常量 `core/rules/LetterRules.kt` `RhythmConstants.DESK_TICK_INTERVAL_MS=30000`；`state/LampLettersController.kt:319-328` `tick()` | `LaunchedEffect(Unit)` 随主窗组合取消；tick 只更新一个 Long state 并跑 `DueNotifier` | 浸泡 91 次 tick + 到期迁移断言 | 倒计时是否准时、到期提示音/徽章 |
| 协程作用域与防抖 Job | `state/LampLettersController.kt:165`（进程单例 `shared` 的 `SupervisorJob()+Default`，随进程存活，符合单例语义）、`:183-184` 两个防抖 Job、`:500-535`（每次输入取消重建）、`:539`/`:621-622`（清草稿/清空取消）；导出协程 `ui/reader/ReaderScreen.kt:77,489,512` 用 `rememberCoroutineScope()` 随读者窗组合取消 | 防抖 Job 每次取消旧任务；清空路径取消两个 Job 后再排队删除；导出在 IO 分发器且 `runCatching` | 控制器突发测试 1200 次 API 调用无异常；既有提交/清除竞态测试 3 项 | 快速连续输入、关窗后是否有后台写/崩溃 |
| 串行写线程与原子文件 | `LampLettersController.kt:176-178`（单线程 daemon `lamp-persist`）、`:191-202` `queuePersist`；`core/store/LampFileStore.kt` 与 `core/store/AtomicJsonFile.kt:20-60`（唯一临时文件 `createTempFile` + 原子 rename，失败删 tmp） | 所有文档写按调用序串行；唯一 tmp 名避免并发截断；损坏隔离为 `*.corrupt-<ts>.json` 并重置有效空文档 | `LampFileStoreTest` 10 项、`AtomicJsonFileConcurrencyTest`、浸泡 12 次往返 + 1 次损坏恢复 + 0 tmp 残留 | 杀进程瞬间写入、磁盘满（可选）错误横幅 |
| MediaPlayer 启封铃声资源 | `spatial/LampFeedback.kt:26-79` `SealChimePlayer`（每次 play 新建 `MediaPlayer`；完成 `:43`、错误 `:44-47`、准备异常 `:50-52` 均 `release()`；缓存单个 `seal_open.wav`） | 一次性短音（≤2s）自释放；所有调用防御性 try/catch，音频失败不阻断信件流程 | 纯 JVM 无法驱动 Android MediaPlayer（Robolectric 无真实音频）；逻辑路径经代码审查 | 30 分钟反复启封后音频是否 dropout、logcat MediaPlayer 报错、内存 |
| Spatial AudioResource 原生资源 | `spatial/SpatialAudioCuePlayer.kt:22-94`（`preloadIfNeeded` 只加载一次 `:32-51`；`release()` 调 `res.close()` `:70-80`；`rememberSpatialAudioCuePlayer` 的 `DisposableEffect` 在 `:102-104` 释放）；`spatial/LampFeedback.kt:144-164` 每窗一个 feedback | 三个窗口各 remember 一个 cue player（同一份小 wav 三份资源），窗口 dispose 时释放；加载失败回退系统音效 | 截图测试在无 Spatial 运行时下走 catch 回退；真机资源释放需 B 部分验证 | 反复开关三窗 ≥50 次后音频资源/内存 |
| 触觉 | `spatial/SpatialHapticFeedback.kt:44-61`（level/freq/duration 全部 `coerceIn`，平台调用 try/catch）；`Main.kt:49-51` 与各窗 `ZeroHoverBuzzHapticConfiguration` | 仅 deliberate 提交触发；hover/press/step 全部配置为 None，杜绝注视扫过的马达疲劳 | 控制器突发覆盖开关切换 | 30 分钟马达是否异常振动/发热 |
| Bitmap 导出内存 | `ui/reader/LetterImageExporter.kt:146-183`（1600px 宽、高度随内容增长；**本次改为 try/finally `bitmap.recycle()`**，任何绘制/压缩异常路径都回收） | 后台线程渲染；外层 catch 返回 null 并由 UI 提示失败；超长信高度不裁剪 | 新增 `LetterImageExporterTest`（Robolectric）2 项：常规信产出 1600px 合法 PNG（≥2200 高、>20KiB）；240 段超长信高度 >6000、>100KiB | 反复导出长信后 meminfo Graphics/Java 内存 |
| 集合/缓存无界增长 | `core/state/LetterLifecycle.kt:60-97` `DueNotifier`（**本次新增 `forget/prune/trackedCount`，并在 `LampLettersController.deleteUserLetter:603-611` 与 `clearAllUserData:620-633` 接线**）；`state/LampLettersController.kt:92-96` letters/readingStates（删除/清空同步移除）；`state/SubmissionGuard.kt:17-35`（恒定单键）；`ui/common/LampUi.kt:56-63` `LampTypefaces` 单 Typeface 缓存；`spatial/LampFeedback.kt:28` 单缓存 File | 见 A.2 上限表；Toast 单条 + Long 序号；无历史列表/事件总线/图片缓存 | 新增 `DueNotifierPruneTest` 4 项（含 400 轮创建-删除集合不越界）；浸泡不变量持续断言 | meminfo 中 Java Heap/Native 是否随操作时长增长 |
| 监听器重复注册 | `platform/LaunchActivity.kt:22-48`（OnBackInvokedCallback onCreate 注册、onDestroy 反注册并置空）；Compose `BackHandler`/`LaunchedEffect` 随组合绑定与取消 | 无手动 addListener 重复注册；Activity 销毁对称反注册 | 既有控制器返回路由测试 + 编译验证 | 反复进出/旋转（空间窗）后返回行为是否重复触发 |
| 滚动回调风暴 | `ui/reader/ReaderScreen.kt:229-231`（`LaunchedEffect(scrollState.value)` 键变化取消旧协程）；`LampLettersController.updateScrollY:493-498` 等值早退 + 700ms 防抖 | 每帧滚动只更新一个 Int state 并防抖落盘 | 浸泡 SCROLL 230 次 + 既有存储测试 | 长信快速滚动是否卡顿、落盘频率 |
| SharedPreferences 写入 | `data/SettingsPrefsAdapter.kt:15-34`（`apply()` 异步；每次设置变更写全量 11 键） | 滑块拖动高频变更由 SharedPreferences 内部队列合并落盘；数据量极小 | `SettingsRules`/`LampCopyParity` 等纯 JVM 测试 | 拖动亮度滑块时是否卡顿/磁盘占用 |
| 数据损坏/并发写 | `core/store/LampFileStore.kt:111-198`（三文档加载失败隔离 + 重置/删除）；`core/codec/CoreJson.kt` 严格解码 | 损坏不崩溃；串行队列保序 | 浸泡损坏恢复 1 次；`LampFileStoreTest` 覆盖三文档损坏 | 可选：真机手工改坏 JSON 后启动看横幅 |

### C.1 本次审计实际修改（每个均带单元测试）

1. **`DueNotifier` 集合边界修复**（`core/state/LetterLifecycle.kt`）：新增 `forget(letterId)`、`prune(activeIds)` 与 `trackedCount`；`LampLettersController.deleteUserLetter` 调用 `forget`、`clearAllUserData` 调用 `reset`。此前该进程内 Set 只增不减，删除/清空后残留已不存在信件的 id（单次 30 分钟真机使用量级很小，但属于明确的无界累积路径）。回归测试：`app/src/test/kotlin/io/github/boulea7/lampletters/core/state/DueNotifierPruneTest.kt`（4 项，含 400 轮创建/删除循环断言 `tracked <= live`）。
2. **PNG 导出 Bitmap 回收加固**（`ui/reader/LetterImageExporter.kt`）：把 `bitmap.recycle()` 移入 `try/finally`，保证绘制或压缩抛异常（如超长信/图形失败）时大位图也被回收。回归测试：`app/src/test/kotlin/io/github/boulea7/lampletters/ui/reader/LetterImageExporterTest.kt`（Robolectric，2 项，校验 PNG 签名、1600px 宽度与常规/超长信高度）。

其余风险经审计已有正确的生命周期释放或属于进程单例的预期存活，列入上表由真机协议验收，未做无谓改动。

---

## D. 验收口径汇总

- 自动化门禁（每次提交前）：`JAVA_HOME=...temurin-21 ANDROID_HOME=... ./gradlew --offline testDebugUnitTest assembleDebug` 全绿；`./gradlew --offline :app:recordStoreScreens assembleRelease` 物料与 release 构建通过；`python3 -I /Users/ln/Developer/Personal/vibelab-starter/tools/vibelab_check.py <repo>` 为 `FAIL 0`。
- 真机门禁（提交赛事前由创作者完成）：本文件 B 部分 30 分钟协议全部满足，记录表存档；这是 `skills/vibelab-publish/SKILL.md` §8 中明确留给人类的事项，Agent 不代跑 adb/头显。
