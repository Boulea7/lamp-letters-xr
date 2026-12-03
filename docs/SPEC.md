# 灯下回信 Letters Under the Lamp — 产品与交互规格（SPEC）

- 版本：v0.1（实现基线草案） · 日期：2026-12-04
- 仓库：`/Users/ln/Developer/Personal/lamp-letters-xr`（公开，GitHub `Boulea7/lamp-letters-xr`）
- 包名：`io.github.boulea7.lampletters` · 技术栈：Kotlin 2.1.20 + PICO Spatial SDK BOM 6.3.4 Spatial Compose（`com.pico.spatial.ui.*`），Gradle 8.13 / AGP 8.13.2 / compile·target SDK 35 / minSdk 32 / 仅 arm64-v8a
- 目标平台：PICO Space Pro（PICO OS 6，眼动+捏合+手柄）；分发：Vibe Lab + PICO Space Program 2026 中国区赛道一「Android 空间应用」（提交截止 2026-12-19 09:00 UTC+8）
- 关联文档：`docs/VIBELAB_RULES.md`（提交与云打包硬规则）；`/Users/ln/Developer/Personal/wordspace-xr/docs/dev/SPATIAL_API_NOTES.md`（6.3.4 已编译验证 API，不确定的 API 先查它，不凭空写）；`/Users/ln/Developer/Personal/pico-design-lab/glass/v1/README.md` 与 `compose/GlassTokens.kt`（白色液态玻璃令牌）；`/Users/ln/Developer/Personal/pico-asset-library/CATALOG.md`（CC0/OFL 素材台账）

---

## 1. 一句话

「灯下回信」是一款安静的空间写信应用：你坐在一盏暖色台灯下的书桌前，**注视信封约 1 秒（或捏合）启封**，信纸在独立第二窗口以高级衬线排版展开阅读；也可以在第三个窗口写信——写给未来的自己并约定启封日期（到期前封存、只显示倒计时），或写普通信件存档；全部内容离线保存在本机，可导出纯文本或图片。

## 2. 目标用户与场景

### 2.1 目标用户

1. 喜欢书信、日记、慢阅读与「给未来写信」仪式感的中文用户；默认简体中文，界面可切 English。
2. PICO Space Pro / PICO OS 6 用户：已有空间多窗口使用习惯，重视阅读舒适度、排版与无障碍。
3. Space Program 评审与 Vibe Lab 早期用户：需要在 3–15 分钟内完整体验「书桌—启封—阅读—写信—封存—导出」闭环。

### 2.2 核心场景

| 场景 | 时长 | 关键路径 |
| --- | --- | --- |
| 夜读经典 | 10–20 分钟 | 戴上头显 → 暖灯书桌 → 注视傅雷/朱生豪/林觉民书信信封 → 信纸窗阅读、调字号行距 → 导出或关闭 |
| 写给未来 | 5–10 分钟 | 打开写信台 → 选「写给未来的自己」→ 写正文、选启封日期 → 确认封存 → 主窗看到带倒计时的封存信封 |
| 日常存档 | 3–5 分钟 | 写信台写普通信 → 存入信匣 → 随时启封阅读 → 导出 TXT/PNG |
| 季节短停留 | 1–3 分钟 | 切换春夏秋冬主题与灯的亮度/色温，欣赏窗外光影与玻璃质感 |

### 2.3 节奏原则

单次会话以「读一封」或「写一封」为最小闭环；不做信息流、不做红点催促、不做后台通知；氛围安静，反馈克制。

## 3. 对标与差异化

| 参照 | 它的形态 | 灯下回信的差异 |
| --- | --- | --- |
| Day One / 格志等日记写信 App | 手机平面列表+编辑器 | 空间书桌隐喻、注视停留启封仪式、独立信纸窗口、四季光影与暖灯可调 |
| 传统书信/摘抄类内容 App | 平面长文阅读 | 信封卡片阵列 + 启封动效 + 「出处与公有领域依据」可信内容卡 |
| 本团队 WordSpace（Spatial Compose 已验证工程模式） | 主窗口+统计第二窗+Subwindow，学习卡片 | 复用同一套窗口/状态/玻璃/触觉音频模式，把「单词卡」换成「信封—信纸—写信台」情感叙事 |
| visionOS 阅读/日记类 | 系统窗口与列表为主 | 单一「台灯书桌」空间舞台 + 1 秒注视进度启封 + 未来信时间锁，仪式感与叙事更强 |

四个差异化支点：① **注视 1 秒启封**（进度环+可取消+捏合即时+显式按钮等价）；② **三窗口叙事分工**（书桌 / 信纸 / 写信台，满足 Space Program「多窗口是基本要求」）；③ **未来信时间锁**（到期前不可读、只显示倒计时，到期自动转可启封）；④ **公有领域中文书信 + OFL 衬线排版 + 四季主题**，全离线、无账号、无网络权限。

## 4. 设计语言与视觉硬约束

### 4.1 色彩与材质（移植 GlassTokens 暖纸白体系）

- 纸面：`Paper1Light #FAF8F3`、`Paper2Light #FFFDF8`；墨色文字 `Ink1 #23201A` / `Ink2 #4C463C` / `Ink3 #6B6354`（在 86% 暖纸玻璃上对比 ≥4.5:1，令牌已核算）；主按钮暖近黑渐变 `#2E2920→#1D1A14` + 奶白文字 `#FBF7EF`；唯一品牌强调陶土 `Accent #C05F3C`（按压 `#A84E2E`，柔底 `#1FC05F3C`）。
- 玻璃四层：主阅读窗 `GlassWindowLight 0xDBFCFAF5`（约 86%）、内卡 `GlassCardLight 0xB8FFFDF8`（72%）、铬件胶囊 `GlassChromeLight 0x9EFAF7F0`、强阅读面 `GlassWindowStrongLight 0xF0FDFBF7`（94%）。
- **描边红线**：所有玻璃/信封边缘用 1dp 渐变反光边（`EdgeLight`/`RimLight`：左上近白高光→中段近透明→右下暖反弹）或暖灰低透明发丝线 `HairlineLight 0x245E5240`（rgba(94,82,64,.14)）。**禁止黑色或深灰实色描边**（不得出现 `#000000`、`#222222` 类 border）；禁止不透明纯白/纯黑 slab（「减少透明度」模式除外，那时切换为不透明暖纸/暖墨面）。
- 同心圆角：窗口 32dp → 面板/信纸 22dp → 控件 16dp → 胶囊 999dp；窗口 padding 24dp、卡片 padding 20dp。

### 4.2 台灯、书桌与季节（全部 Compose 绘制，只用已验证 API）

- 主窗口场景用 `Box/Column/Canvas` + `Brush.radialGradient/linearGradient` 程序化绘制：暖木色桌面渐变、墙面、一扇窗、台灯剪影（灯罩+灯臂）、信封卡片。**灯光用渐变与柔光表现**：灯罩下 `RadialGradient` 暖光光晕 + `LinearGradient` 光锥；亮度滑杆改变光晕 alpha/半径，色温滑杆在 2200K（暖橙 `#FFB26B` 系）–4000K（中性暖白 `#FFE7C6` 系）间插值灯色、光锥与桌面反光。
- 不引入未在 SPATIAL_API_NOTES 验证的 glTF/3D 加载 API；资产库中 CC0 的 `polyhaven/models/desk_lamp_arm_01` 摇臂台灯模型留作后续 Volumetric/Stage 版本，v1 不使用。
- 季节主题只改窗外天空渐变、环境光 tint、信封点缀色与桌面反光；品牌陶土与主按钮保持不变。默认按设备月份自动（不定位、不联网），可手动覆盖并持久化：

| 季节 | 月份 | 窗外光影 | 点缀色 |
| --- | --- | --- | --- |
| 春 SPRING | 3–5 | 嫩绿天光 `#DCEBD8` + 樱粉 `#F2D7D5` | 新芽绿 `#7A9B6E` / 樱粉 |
| 夏 SUMMER | 6–8 | 清蓝天光 `#CFE4E8` + 浓绿树影 `#9DBF9A` | 夏绿 `#55704A` |
| 秋 AUTUMN | 9–11 | 琥珀天光 `#F0D9B5` + 赭叶 `#C08A3E` | 赭橙 `#A84E2E` |
| 冬 WINTER | 12–2 | 冷蓝白雪光 `#DCE6F0`，室内暖灯对比加强 | 霜蓝 `#3F6480` |

### 4.3 字体与排版（高级阅读应用标准）

- 信纸正文使用素材库 OFL 衬线 **Noto Serif SC**（`pico-asset-library/fonts-icons/fonts/noto-serif-sc/NotoSerifSC[wght].ttf`，SIL OFL 1.1，随附 `OFL.txt`），复制进 `app/src/main/assets/fonts/` 并在 `ASSET_CREDITS.md` 登记来源与许可；UI 铬件使用 PICO Spatial 主题默认无衬线字体（不额外打包 Noto Sans SC，避免 17.8 MB 未使用资产把 release APK 推过 50 MiB 警告线）；`tools/fonts/NotoSansSC-VF.ttf`（SIL OFL 1.1）由商店物料脚本 `tools/make_poster.py`（真实 Compose 合成管线，默认字体）与 `tools/make_lamp_assets.py`（纯 Pillow 品牌插画管线）渲染中文标题时使用；`tools/make_icon.py` 只缩放/校验已渲染的品牌源图，不加载字体。不得单独售卖字体、改名衍生须遵守 OFL 保留字体名条款。
- 字号刻度：UI display 34sp SemiBold、标题 22sp SemiBold、正文 17sp Medium、meta 15sp（不低于 15sp、不用细字重）；**信纸正文默认 22sp，可调 18–34sp；行距默认 1.8，可调 1.5–2.2**；段落间距 ≥ 0.6 倍字号；长文在 bounded 滚动容器内（`verticalScroll` 或 `LazyColumn`），禁止溢出固定列。
- 中英文混排：中文衬线 + 西文随 Noto Serif SC 自带字形；数字倒计时用等宽感 tabular 数字（字体特性或固定宽度排版）避免跳动。

### 4.4 交互与图标红线

- 所有可点区域 `Modifier.sizeIn(minWidth = 60.dp, minHeight = 60.dp)`（视觉 48dp 的小钮用透明外扩命中区）；相邻控件间距 ≥16dp，破坏性操作前间距 24dp；通过 spatial-lint `SP-ERG-001/002` 与 CE 规则 strict。
- 图标优先 `com.pico.spatial.ui.design.icons.PicoIcons`（`Lock/Clock/Edit/Book/ArrowLeft/Download/Image/Sun/Bulb/Gear/Check/Delete/Plus` 等；6.3.4 无 `Close/X`，关闭用文字按钮或 `ArrowLeft/Undo`）；自定义信封/台灯/季节图标用自绘 `ImageVector`/`Canvas` 矢量，或从资产库 CC0/MIT/ISC 图标集（Lucide/Tabler/Phosphor）转换并保留 LICENSE、登记 `ASSET_CREDITS.md`。**禁止 emoji 当图标**；图标按钮必须有 `contentDescription`。
- 文案默认简体中文，`i18n/LampCopy.kt` 以 zh/en 双份 data class + 控制器 `locale` 状态实现即时切换（沿用脚手架 `StarterStrings` 模式）；英文只翻译 UI 铬件与元数据，3 封示例信原文为中文（v1 不提供译文）。

## 5. 窗口结构与多窗口契约

应用图在 `SpatialApplication.onCreate` 经 `launch(::lampLettersApp)` 构建；所有容器同进程同 Application，共享进程级 `LampLettersController.shared`（Compose state）与 `LetterRepository` 单例，禁止持有 Activity 引用。

| 表面 | 标识 | 形态与默认尺寸 | 内容 | 打开 / 关闭 |
| --- | --- | --- | --- | --- |
| 主窗口（书桌） | `MainPlanarWindow`（Manifest `pico.spatial.windowcontainer.id`，LaunchActivity 默认容器，1120×680dp，Planar，materialbackground=1） | 平面 | 台灯书桌场景、信封卡片匣、灯控玻璃卡（亮度/色温 Slider）、底部 `Augment` 操作胶囊、设置 `Subwindow` | 启动即存在；系统返回经 `OnBackInvokedCallback` → `controller.handleBack()`，主窗口兜底 `finish()` |
| 信纸阅读窗 | DSL `WindowContainer(id="LetterReaderWindow")` | Planar，`WindowContainerSize(880.dp, 1180.dp)` 竖幅信纸，`resizeType=ContainerResizeType.Automatic`（或 ContentSize），`WorldScale.Dynamic`，`enableMaterialBackground=true` | 衬线信纸全文、作者/收件人/日期/出处卡、PD 依据展开、字号行距、导出 TXT/PNG、关闭 | 启封时 `LocalSpatialNavigator.current.openWindowContainer("LetterReaderWindow","LetterReader",Bundle(letterId))`；单例复用，内容读 `controller.readingLetterId`；窗内关闭钮与系统关闭调 `closeWindowContainer` |
| 写信台窗 | DSL `WindowContainer(id="WritingDeskWindow")` | Planar，`1120×780dp`，同上动态缩放 | 普通信/未来信分段、标题/收件人/多行正文、`DatePicker`、草稿、保存/封存确认 | 主窗胶囊「写信」打开（tag 单例）；关闭时草稿已落盘 |
| 设置面板 | design `Subwindow(placement=Right, followViewpoints=setOf(Front, Left/Right 按 RTL))` | 宽 400dp 左右 | 语言、减少透明度、字号/行距、灯参数、季节、音效/触觉/降低动态、关于与许可、清除数据 | `controller.settingsOpen` 条件组合；内容关闭钮 + 返回键优先关闭（CE-011 必须有 dismiss 路径） |
| 底部操作胶囊 | `Augment(anchor=NormalizedPoint3D.Bottom, …)` | 胶囊 | 写信、设置、语言切换（显示另一种语言名）、季节快捷、音效开关 | 常驻；锚定底部/前方，不锚顶部 |

多窗口验收要点：打开信纸窗与写信台窗后**主窗口不关闭、仍可见可交互**；在写信台保存一封信，主窗信封列表立即出现新卡片；在信纸窗调字号，重开/切换信件保持；三个 OS 容器在系统窗口管理中各自独立可移动/缩放。每个容器内容根加 `Modifier.windowConstraints(minWidth=…, minHeight=…)` 保证最小可读尺寸。返回层级：设置 Subwindow 开 → 先关设置；否则二级窗由其自身关闭钮/系统标题栏关闭；主窗返回走 LaunchActivity 既有 `OnBackInvokedDispatcher` 模式（API 细节照 SPATIAL_API_NOTES §2.2/§3.2）。v1 不使用 `Stage`/Full Space。

## 6. 核心体验流程（注视 + 捏合，逐步界面状态）

信封卡片状态机：`Idle → Hovered → DwellProgress(0..1) → Opening → （Reader 打开）→ Opened`；未来信另有 `SealedLocked`（不可启封）与 `DueReady`（到期可启封）。

### 6.1 启动与书桌首帧（S0）

1. `SpatialApplication` 用 applicationContext 初始化控制器：同步读 `SharedPreferences` 设置，后台加载 `user_letters.json`/`draft.json`/`reading_state.json`（失败容错见 §7）；种子信从 assets 只读加载。
2. 界面状态：暖灯按设置点亮（默认 2700K、亮度 80%，光晕缓慢呼吸，「降低动态」时静止）；窗外为自动/手动季节；书桌上以卡片阵列排列 3 封种子信与全部用户信（未到期未来信带锁与倒计时，排在前列）；底部胶囊可见。
3. 首次启动（`onboardingDone=false`）显示一次三步引导玻璃卡：「注视信封停留一秒启封」「捏合立即打开」「点写信台写给未来」，含「开始」按钮（≥60dp），关闭后写 `onboardingDone=true`，不再出现。

### 6.2 注视停留启封（主路径）

1. 视线 ray 命中信封卡：卡片经 `spatialHoverEffect()` + `clickable(Role.Button)` 进入 Hovered——原生凝视高亮、`scale(1.025)` 轻微放大、渐变边缘增强；卡片下方浮现 1 秒停留进度环（或底部进度条）与文案「注视片刻启封 · 捏合立即打开」。
2. 停留计时约 1000ms（`LaunchedEffect(hoveredId)` + 进度动画；视线离开则进度在 ~200ms 内回零、卡片回 Idle）。
3. 进度走满：卡片进入 Opening——封盖翻开 ~450ms 弹簧动画、信封内透出暖光；触发一次沉稳启封触觉与轻柔铃音（§8）；控制器置 `readingLetterId` 并打开 `LetterReaderWindow`；主窗该卡随后转为 Opened 样式（开口信封 + 陶土 `Check` 已读标记），写 `reading_state`。
4. 进度未满时捏合（或手柄 trigger）：立即进入 Opening，不等满 1 秒。

### 6.3 等价输入（必须三条通道同效）

每张信封卡常驻显式「启封」文字按钮（60dp 高，PICO `Button`）：凝视该按钮停留/捏合、手柄 ray+trigger、键盘 Tab 聚焦后 Enter/Space 均可触发同一 `openLetter(id)`；控制器射线与键盘焦点由 PICO 设计控件原生支持。

### 6.4 信纸阅读窗（R 状态）

1. 窗口打开即展示：顶部标题 + 作者/收件人 + 日期/篇名行；种子信下方有「出处与公有领域说明」卡（可展开全文依据，§7.3）；正文用 Noto Serif SC、默认 22sp/1.8 行距，分段排版，滚动位置按 letterId 记忆。
2. 底部工具条（每项 ≥60dp）：`A−` / `A+`（字号步进 2sp，范围 18–34）、行距减/增（1.5–2.2）、「导出文本」、「导出图片」、「关闭」（文字按钮，无 X 图标）。
3. 关闭：`navigator.closeWindowContainer` 或系统返回；回到书桌时已读态与滚动位置保留。

### 6.5 写信台（W 状态）

1. 主窗胶囊「写信」打开 `WritingDeskWindow`；顶部分段控件 `SegmentControls`：「写给未来的自己」/「普通信件」，默认普通。
2. 普通信：标题（可空，默认「无题」）、收件人（可空）、多行正文（PICO `TextField`，最小高度 240dp，支持物理键盘与系统 IME）；正文非空才可保存。
3. 未来信：额外显示 `DatePicker` 选启封日期（粒度为日，最小明天，默认今天 +365 天）；日期非法时保存按钮禁用并显示行内提示。
4. 草稿：输入 debounce ~1s 写入 `draft.json`；关窗/进程被杀后重开自动恢复；保存成功后清草稿。
5. 普通信点「存入信匣」：写库 → 确认触觉 + `StateSuccess` 音 + Snackbar「已存入信匣」→ 关闭写信窗，主窗出现新信封（状态 SAVED，可立即启封阅读）。
6. 未来信点「封入信封」：弹 `AlertDialog` 二次确认（标题、启封日期、「到期前不可阅读」）→ 确认后写库（status=SEALED、`unlockAtEpochMs`）→ 封存触觉/音 + Snackbar「已封存，将于 YYYY-MM-DD 启封」→ 关窗；主窗新卡片为 `SealedLocked`：锁矢量图标 + 「还有 X 天 X 小时」倒计时 + 启封日期文字。

### 6.6 到期与倒计时

- 主窗口可见时每 30s tick 一次（`LaunchedEffect` + 协程，生命周期内取消）；冷启动加载后立即检查。`now >= unlockAt` 的 SEALED 信转为 `DueReady`：卡片变为可启封样式并显示「已到启封日」，首次到期给一次柔和提示音与 Snackbar「你有一封未来的信到期了」（仅前台，不做后台通知）。
- 未到期信的卡片交互：注视只显示倒计时与锁（不启动 1s 启封进度）；捏合/点击打开一个小型信息卡（`Subwindow` 或卡片展开态）展示标题、设定日期、剩余时间与「到期后即可启封」；仅提供「删除这封未到期信」（`Delete` 图标 + `AlertDialog` 二次确认 + destructive 触觉），**任何路径都不能提前读取正文**。

### 6.7 导出（在信纸窗内）

- 导出纯文本：`Intent.ACTION_CREATE_DOCUMENT`（`text/plain`，建议名 `灯下回信-<标题>-YYYYMMDD.txt`），UTF-8 写入标题、作者/收件人/出处、正文、导出时间；成功/失败均有 Snackbar。
- 导出图片：后台线程用 Android `Canvas` 绘制约 1600×2200 PNG（暖纸底、暖灰发丝边、Noto Serif SC 自动换行、标题与出处页脚、底部「灯下回信 · Letters Under the Lamp」），经 `ACTION_CREATE_DOCUMENT`（`image/png`）写出；不依赖 Compose 窗口截图。
- 两条导出都走 SAF，**不申请任何存储权限**；导出成功记录 `exportedAtEpochMs`。

### 6.8 设置与主题（Settings Subwindow）

行项：语言分段（中文 / English，即时重组并持久化）；减少透明度 `Switch`；信纸字号 Slider（带 A 预览）；行距 Slider；灯亮度 Slider（0–100%）；色温 Slider（2200–4000K，两端暖/冷标签）；季节分段（自动/春/夏/秋/冬）；音效 `Switch`；触觉 `Switch`；降低动态 `Switch`；「关于与出处」进入二级面板（版本号、OFL/CC0 素材与 `ASSET_CREDITS.md` 摘要、三封示例信出处与公有领域依据、「数据仅存本机，无账号无网络」）；「清除我的全部信件」→ `AlertDialog` 二次确认 → 删除全部用户信与草稿（种子信保留）+ destructive 触觉。所有设置变更即时生效并 `apply()` 持久化。

## 7. 数据模型与持久化

### 7.1 实体（Kotlin data class + `org.json` 手工序列化；不引入 Room/ksp/kotlinx-serialization 插件，离线缓存无这些依赖）

```kotlin
enum class LetterKind { SEED_CLASSIC, USER_ORDINARY, USER_FUTURE }
enum class LetterStatus { SAVED, SEALED, DUE_READY, OPENED } // 普通信=SAVED；未来信 SEALED→DUE_READY→OPENED

data class Letter(
    val id: String,                 // 种子固定 id；用户信 "u-<epochMs>-<rand4>"
    val kind: LetterKind,
    val title: String,
    val body: String,               // 纯文本，段落以 \n\n 分隔
    val author: String? = null,     // 种子：傅雷/朱生豪/林觉民；用户可空
    val recipient: String? = null,  // 种子：傅聪/宋清如/陈意映
    val createdAtEpochMs: Long,
    val unlockAtEpochMs: Long? = null, // 仅 USER_FUTURE；所选日期本地 00:00
    val openedAtEpochMs: Long? = null,
    val season: Season? = null,
    val source: LetterSource? = null,   // 仅 SEED_CLASSIC
    val exportedAtEpochMs: Long? = null,
)

data class LetterSource(
    val work: String,          // 如《傅雷家书》
    val author: String,        // 傅雷
    val letterDate: String,    // 如 "1954"
    val edition: String,        // 实现内容任务锁定的通行版本（出版社/年份/篇目）
    val attributionLine: String, // 应用内展示的出处署名行
    val pdBasis: String,       // 公有领域依据（见 7.3）
)

data class AppSettings(
    val locale: LocaleTag = LocaleTag.ZH_CN,
    val reduceTransparency: Boolean = false,
    val readingFontScale: Float = 1.0f,  // 映射信纸字号基准 22sp
    val lineSpacing: Float = 1.8f,
    val lampBrightness: Float = 0.8f,
    val lampColorTempK: Int = 2700,
    val season: Season = Season.AUTO,
    val hapticsEnabled: Boolean = true,
    val audioEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val onboardingDone: Boolean = false,
)
```

### 7.2 存储布局与写入规则

| 位置 | 内容 | 写法 |
| --- | --- | --- |
| `SharedPreferences("lamp_letters_settings")` | `AppSettings` 全部字段 | `edit().put…().apply()`；`SpatialApplication.onCreate` 先恢复 |
| `filesDir/lampletters/user_letters.json` | `{ "version":1, "letters":[…] }` 用户信 | 先写 `user_letters.json.tmp` 再 `renameTo` 原子替换；写失败保留旧文件 |
| `filesDir/lampletters/draft.json` | 当前写信草稿 | debounce 原子写；保存成功删除 |
| `filesDir/lampletters/reading_state.json` | `{ "<letterId>": { "openedAt":…, "scrollY":… } }` | 同上原子写 |
| `app/src/main/assets/letters/seed_letters.json` | 3 封种子信 + source（只读） | 随 APK；仓库内为内容源文件 |

容错：JSON 解析失败时把坏文件复制为 `user_letters.corrupt-<ts>.json` 并以空用户列表启动、记录日志，绝不崩溃；所有仓库读写在后台协程/线程，Compose state 只持有内存模型。`android:allowBackup="false"` 保持脚手架现状（隐私优先）。

### 7.3 内置 3 封离线示例信与公有领域依据（内容合规闸门）

只收中国已进入公有领域的名人书信**短片段**（每封 150–500 字、自足成段，不整书搬运）；实现内容任务须锁定具体版本与篇目，把逐字文本、出处与依据写入 `seed_letters.json` 与 `docs/LETTER_SOURCES.md`（或 `ASSET_CREDITS.md` 的书信节），应用内「关于与出处」可查：

| # | 信件 | 作者/收信人/时间 | 公有领域依据（SPEC 口径，内容任务复核法条与版本） |
| --- | --- | --- | --- |
| 1 | 《傅雷家书》片段（如 1954 年送别后家书或「赤子孤独」名段） | 傅雷（1908–1966）、朱梅馥（1913–1966）致傅聪，1954–1966 | 依《著作权法》（2020 修正）第二十三条，自然人作品财产权保护期为作者终生及死亡后 50 年、截止于死亡后第 50 年 12 月 31 日；傅雷 1966 年逝世，保护期 2016-12-31 届满，2017-01-01 起在中国进入公有领域；出版本的编排/注释权不延及书信原文 |
| 2 | 《朱生豪情书》片段（如「不要愁老之将至」等通行名段） | 朱生豪（1912–1944）致宋清如，1933–1944 | 朱生豪 1944-12-26 病逝，保护期 1994-12-31 届满，早已进入公有领域；整理出版者的版式/编排权利不影响书信原文状态；只摘短片段并标注整理本 |
| 3 | 林觉民《与妻书》片段（1911 年黄花岗起义前致陈意映，取「意映卿卿如晤」起首自足段） | 林觉民（1887–1911） | 作者牺牲于 1911 年，逝世已逾百年，作品当然进入公有领域；为收入多种教材与辛亥革命史料集的公开文献，标注通行出处 |

新增任何种子信必须过同一闸门（作者死亡满 50 年或古代作品）并登记依据；仓库公开，不写入任何真实用户/开发者姓名、手机号、邮箱、序列号或内网地址（历史人物姓名是作品内容本身）。

### 7.4 导出物

TXT/PNG 由 SAF 写到用户选择的 URI；应用不持有导出目录权限、不做自动备份。导出图片字体从 assets 加载 Noto Serif SC；导出文本含完整元数据头。

## 8. 音频与触觉

- **触觉**：沿用脚手架 `spatial/SpatialHapticFeedback.kt` 与 SPATIAL_API_NOTES §8 模式（`LocalHandControllerHaptic` + `HandControllerHapticType.custom(level,frequency,duration).coerceToValidRange()`，全部 `try/catch` 静默降级）。根内容用 `LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration`——**凝视扫过不震**，只在刻意提交时给脉冲：启封 `sealOpen`（level 55 / 160Hz / 26ms，必要时间隔 120ms 双脉冲模拟封蜡）、保存普通信 `confirmSelection`（32/220/14）、封存未来信（48/140/22 双脉冲）、删除（68/120/28）。受 `hapticsEnabled` 开关控制。
- **音频**：UI 反馈用 `SpatialAudioCuePlayer` 的系统音（`StateSelected/StateSuccess/OpClose`），覆盖按钮、保存、关闭；启封专用一声轻柔短铃/木风铃，从资产库 CC0 `audio/freesound/gentle-notification/`（如 johnnyguitar01 Gentle Chime Tree、Soup_UnderScore Wooden Wind Chime）或 OGA `bell-ding-*` 中选 ≤2s 片段，转码为 16-bit 48kHz mono PCM WAV 放入 `app/src/main/assets/audio/seal_open.wav`（保存音同理可选），经 Core `AudioResource`/播放器加载并在 `onDispose` 释放；来源 ID、作者、CC0 许可登记 `ASSET_CREDITS.md`。受 `audioEnabled` 开关控制，默认轻音量。**不做背景音乐/长环境循环**（v1 范围外，降低资源与 30 分钟运行风险）；所有音频调用防御性 try/catch，服务不可用不影响流程。

## 9. 无障碍与输入等价

1. **减少透明度**：开关持久化；开启后所有 `spatialGlassSurface(opaque=true)` 走不透明暖纸/暖墨面，`Augment(enableMaterialBackground=false)`；并参照 netsight `deviceNeedsSolidControls()` 响应系统高对比（`Settings.Secure.high_text_contrast_enabled`）、Android 14+ `UiModeManager.contrast>0`、省电模式，自动建议/启用不透明。
2. **大字号与行距**：信纸字号 18–34sp 可调（默认 22）、行距 1.5–2.2（默认 1.8），设置即时作用于已打开的阅读窗并持久化；UI 正文不小于 15sp、关键阅读内容不小于 18sp；文字色对比度按 GlassTokens 核算 ≥4.5:1，焦点环用 3dp 陶土色保证键盘/控制器焦点可见。
3. **手柄等价**：所有 PICO 设计控件原生支持手柄 ray 悬停与 trigger；自定义卡片走 `spatialHoverEffect + clickable`，trigger 即点击。
4. **键盘等价**：焦点顺序符合视觉顺序；Tab/方向键移动焦点、Enter/Space 激活；Esc/Back 按 §5 层级关闭 Subwindow/窗口；`TextField` 支持物理键盘与系统 IME；`DatePicker`/`Slider`/`Switch` 均可键盘操作。验收要求「仅手柄」与「仅键盘」各走通一遍主闭环。
5. **凝视路径不申请眼动/手部权限**：注视 hover 与捏合激活走 PICO Spatial 输入管线（设计控件与 `spatialHoverEffect` 自带），Manifest 仅保留 `android.hardware.vr.headtracking required="false"` 与 experimental meta-data；不声明 `EYE_TRACKING/HAND_TRACKING/SPATIAL_DATA` 权限。
6. **运动与多模态**：「降低动态」关闭灯呼吸、卡片浮动/缩放、进度流光与开启动画（仅保留 ≤150ms 必要淡入）；状态指示不只靠颜色（倒计时有文字、到期有图标+文字+Snackbar）；`supportsRtl="true"`，Subwindow/TabBar 的 `followViewpoints` 按 `LocalLayoutDirection` 镜像；图标均有 contentDescription，自定义语义节点补 `semantics`。

## 10. 隐私、权限与离线

- Manifest **不声明 `android.permission.INTERNET`**（作品简介明确为离线应用，无网络功能）；不引入网络/统计/崩溃上报/账号 SDK；依赖仅限 `gradle/libs.versions.toml` 中已有的 PICO BOM 6.3.4 与 androidx 白名单。
- 全部数据在 app 私有目录；导出由用户经 SAF 主动选择位置；公开仓库与物料不含任何个人敏感信息。
- 构建与运行均离线：构建命令用 `--offline`（JDK21 本机 / JDK17 云端，见任务头）；验收时飞行模式下完整走查。

## 11. 明确不做（v1.0 参赛版范围外，不留半成品入口）

- 不做账号、云同步、多设备、网络分享、社区/UGC、在线内容商店；不申请 INTERNET。
- 不做后台通知/到期推送（未来信到期只在下次打开或前台 tick 时呈现）。
- 不做语音输入、TTS 朗读、背景音乐与环境音循环。
- 不做 Full Space `Stage`、MR 房间扫描、glTF 3D 台灯/书桌交互（CC0 3D 灯具模型留待后续版本）。
- 不做种子信英文译文（译文可能另有权利）；不做 JSON 导入/备份恢复（仅 TXT/PNG 导出）。
- 不做手机/平板 2D 适配与其他头显适配；不做眼动/手部追踪高级能力（无运行时权限流程）。
- 不做付费、贴纸、信纸模板商城、AI 生成信件。

## 12. 验收清单

### 12.1 构建与静态门禁

- [ ] `JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew --offline assembleDebug testDebugUnitTest` 成功；新增倒计时/仓库原子写/JSON 容错的纯 JVM 单测通过（`app/src/test`）。
- [ ] 云端等价 `JAVA_HOME=…/temurin-17 … ./gradlew --offline assembleRelease` 成功（release 无签名配置产出 unsigned APK）。
- [ ] `node /Users/ln/Developer/Personal/pico-space-pro-kit/tools/spatial-lint/cli.mjs --strict /Users/ln/Developer/Personal/lamp-letters-xr` 为 PASS 0 errors；`python3 -I tools/vibelab_check.py` 无 FAIL。
- [ ] Manifest 无 INTERNET/存储等多余权限；无 `local.properties`、keystore、凭据；仓库单文件 ≤100MB；`ASSET_CREDITS.md` 登记 Noto Serif/Sans SC（OFL，附 OFL.txt）、CC0 音频/图标来源。

### 12.2 核心流程（真机 PICO Space Pro 由用户/QA 执行；本工作流不对头显做 adb 写操作）

- [ ] 冷启动进入书桌：灯、季节、信封阵列、底部胶囊、首启引导正确；杀进程重启后设置/信件/草稿/已读完整。
- [ ] 注视信封约 1s：进度环走完自动启封并打开 `LetterReaderWindow`；视线移开进度取消；捏合立即启封；「启封」按钮、手柄 trigger、键盘 Enter 四条路径等价。
- [ ] 三窗口可同时存在且状态同步：主窗+信纸窗+写信台；写信保存后主窗即时出现新信封；启封后卡片已读态同步；窗口可移动/缩放、最小尺寸下不溢出。
- [ ] 未来信：过去日期不可保存；未到期卡片只显示倒计时且无法读正文（含点击信息卡与删除流程）；把 `unlockAt` 调到近时刻（或单测+调试入口）验证到期转 `DueReady`、可启封、阅读后 `OPENED`。
- [ ] 普通信保存→出现→阅读闭环；草稿在输入后与杀进程后恢复；清除全部信件二次确认后用户数据清空、种子保留。
- [ ] 导出 TXT 内容完整（含出处头）；导出 PNG 排版正确、字体为衬线；均经 SAF 成功写入且无权限弹窗；失败路径有 Snackbar 不崩。
- [ ] 3 封种子信正文、出处行、PD 依据在阅读窗与关于页一致展示；中英切换即时生效并持久化。
- [ ] 设置八项开关/滑杆（语言、减少透明度、字号、行距、灯亮度、色温、季节、音效/触觉/降低动态）全部生效并持久化。

### 12.3 视觉与无障碍

- [ ] 全仓代码与资源 grep 无黑色/深灰实色描边；边缘为渐变反光或暖灰低透明发丝线；玻璃面在默认模式带 alpha、减少透明度模式为不透明。
- [ ] 代码核查所有可点目标 ≥60dp、间距 16/24dp；图标无 emoji、均有 contentDescription；长信在最大字号/行距下可滚动读完。
- [ ] 仅手柄走通主闭环；仅键盘（焦点+Enter+Esc/Back）走通主闭环；降低动态与减少透明度开启后表现正确。
- [ ] 四季主题与灯亮度/色温变化在主窗可见且符合 §4.2 色板；无霓虹堆砌、无文字位移滤镜。

### 12.4 稳定性与离线（赛事准入硬门槛）

- [ ] **30 分钟连续运行 soak**：循环「浏览信封→注视/捏合启封→阅读并调字号行距→关闭→写信（普通+未来各一封）→封存/保存→导出 TXT/PNG→切换季节/语言/设置→反复开关三个窗口 ≥50 次」，无崩溃、无卡死、无 ANR、无数据丢失；logcat 无未捕获异常；窗口反复开关后内存无持续增长（音频/字体/协程资源释放）。
- [ ] **无网络可用**：飞行模式（或断网）下冷启动与全部核心流程、SAF 导出正常；核查无 INTERNET 权限、无网络调用代码/依赖。
- [ ] 损坏 `user_letters.json` 注入后启动不崩且坏文件被隔离；空库/空草稿/超长正文（≥1 万字）/特殊字符（换行、引号）均正常。

### 12.5 上架与参赛物料（后续任务）

- [ ] `vibelab.yaml` 的 name/slogan/description/tags/category/features/ai_tool/ai_model/repo_url 按真实情况填写（`features` 至少 `controller_support`，眼动/手势能力仅在真机验证后申报）；简介首行按团队口径保留 `【PICO Space Program 参赛作品】` 并在提交当期核对表单。
- [x] `store/` 品牌物料（2026-12-04 重做）：1024×1024 图标与 PXRC 三层 3D 图标/SDF 已由原创台灯+信封品牌源图（`tools/make_lamp_assets.py` 纯 Pillow 绘制 `store/source/icon-source-1024.png`）经 `tools/make_icon.py --accent '#C05F3C'` 生成（R1001 不透明圆校验通过）；2560×1440 宽海报、3 张详情图（书桌/阅读窗/写信封存）与 1024 方海报已替换 Hello Space 占位图，且由 `tools/make_poster.py` 把 Roborazzi/Robolectric 在 JVM 渲染的真实 Compose 界面（`store/screens/real-*.png`，提交 9bc5631/6a6284c）合成；README 已重写为真实玩法与构建说明并新增 `PRIVACY.md`。
- [ ] 上架前收尾：用真机 2560×1440 截图替换/补充 `store/detail-*.jpg` 并逐张目视；提交前本人锁定完整 Commit SHA（`git rev-parse HEAD`，网页表单或 `vibelab.yaml.commit_sha`），截止 2026-12-19。

## 13. 实现顺序建议（供后续工作流任务拆分）

1. 令牌与资源：移植 `GlassTokens` 暖纸令牌 + 季节/灯色 token；复制 OFL 字体与 CC0 音频；建 `ASSET_CREDITS.md`。
2. 数据层：`Letter` 模型、`LetterRepository`（assets 种子 + filesDir 原子写 + prefs 设置 + 容错）与纯 JVM 单测；`seed_letters.json` 三封信定稿。
3. 控制器与 App 图：`LampLettersController`（state、倒计时 tick、back 路由、设置）；三容器 DSL + navigator 打开/关闭 + 共享状态。
4. 主窗口书桌场景：Compose 台灯/桌面/窗/四季绘制、信封卡片与注视进度状态机、灯控卡、Augment 胶囊、引导。
5. 信纸窗：衬线排版、字号行距、出处卡、滚动记忆、导出 TXT/PNG。
6. 写信台窗：表单、DatePicker、草稿、确认对话框、封存/保存。
7. 设置 Subwindow + 关于/许可 + 清除数据；音频触觉接线；i18n 双份文案。
8. 门禁：离线 assembleDebug + testDebugUnitTest + assembleRelease、spatial-lint strict、vibelab_check；真机 soak 与物料。
