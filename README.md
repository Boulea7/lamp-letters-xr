# 灯下回信 · Letters Under the Lamp

一盏暖色台灯下的安静空间写信应用（Kotlin + PICO Spatial SDK 6.3.4 Spatial Compose），面向 PICO Space Pro 与 Vibe Lab。主窗口是暖色台灯照亮的书桌：灯光用渐变与柔光程序化绘制，亮度与色温（2200–4000K）可调，春夏秋冬有不同的窗外光影与点缀色；信件以信封卡片排列在信匣上。注视信封约 1 秒（进度环走完）或捏合/扳机/按钮/键盘 Enter 即可启封，信纸在独立的竖幅第二窗口以 Noto Serif SC 衬线排版展开阅读；第三个窗口是写信台，可写普通信存档，也可写给未来的自己并设定启封日期——到期前保持封存，书桌上只显示倒计时。

- 全离线、无账号、不申请 `INTERNET` 权限，数据仅存本机应用私有目录。
- 默认简体中文，可即时切换 English（UI 铬件双份文案）。
- 内置 3 封中国已进入公有领域的名人书信短片段（傅雷《傅雷家书》、朱生豪《朱生豪情书》、林觉民《与妻书》），应用内附出处与著作权保护期依据，见 [`docs/LETTER_SOURCES.md`](docs/LETTER_SOURCES.md)。
- 导出 UTF-8 纯文本或衬线排版 PNG，经系统 Storage Access Framework 由用户选择位置，不申请存储权限。
- 无障碍：可点区域 ≥60dp、字号 18–34sp、行距 1.5–2.2 可调、减少透明度（全部玻璃面切换为不透明暖纸）、降低动态、音效与触觉开关。

![灯下回信宽海报](store/poster-2560x1440.jpg)

![书桌主窗：台灯、信封信匣与右侧灯控](store/detail-1.jpg)

![信纸阅读窗：衬线排版、出处卡与导出工具条](store/detail-2.jpg)

![写信台：普通信/未来信、日期选择与封存确认](store/detail-3.jpg)

![未来信到期高潮：时间锁开启仪式横幅与倒计时](store/detail-4.jpg)

> 上图的宽海报与 `store/detail-1..4.jpg` 由 `tools/make_poster.py` 合成：底图是 Roborazzi/Robolectric 在 JVM 上渲染的应用真实 Compose 界面（`store/screens/real-*.png`，共 19 张：7 张常规书桌帧（默认冬/秋/春/夏/英文 5 档 + 1040×640、1120×640 两个生产最小窗档）、2 张书桌状态帧（空书桌「写第一封信/重新加载」、清除全部信件确认框）、4 张阅读窗（中文傅雷帧采用 26sp/2.0 舒适档、未来信仪式横幅中英 2 帧、阅读缺信独立页）、2 张写信台（未来信日期快捷档、空正文首帧）、2 张首启引导卡（中英 A 案文案与卡内语言切换）、1 张锁定面板「预览到期」证据帧、1 张设置面板（含「重新查看使用引导」入口）；合成口径为 poster/detail-1←默认书桌帧、detail-2←`real-reader-zh`（26sp/2.0 商店档）、detail-3←`real-writing-future-zh`、detail-4←`real-reader-future-zh`，可用 `:app:recordStoreScreens` 复现，流程与来源标注（JVM 内部 Compose 树、不含 Spatial 宿主与 backdrop 模糊，玻璃材质/胶囊位置/字重以真机捕获为准）见 [`store/README.md`](store/README.md)），脚本再用 Pillow 与随仓 OFL 字体排版标题和说明。台灯+信封品牌标志源图 `store/source/icon-source-1024.png` 则由 `tools/make_lamp_assets.py` 用 Pillow 程序化绘制，图标与 R1001 三层图标由 `tools/make_icon.py` 从该源图生成。上架前可按 [`store/README.md`](store/README.md) 的「Real-headset captures」流程，用真机 2560×1440 截图经 `make_poster.py --desk/--reader/--writing` 替换 `store/detail-1..3.jpg`。

## 核心体验与操作

| 场景 | 操作 |
| --- | --- |
| 启封一封信 | 注视信封约 1 秒（进度环走完自动启封，视线移开进度消退）；或捏合 / 手柄扳机；或点卡片上的「启封 / Open」按钮；键盘焦点在按钮上按 Enter |
| 查看封存中的未来信 | 点「详情 / Details」打开右侧锁定信息面板，查看倒计时与设定启封日；面板内「预览到期后的样子（仅本次模拟） / Preview the unlocked view (temporary)」是诚实标注的评审演示入口，仅在本进程内存中模拟到期（不改正文与锁数据，重启恢复锁定），可在 30 秒内走完到期→启封；删除按钮为短标签「删除这封信 / Delete letter」单行；真实到期后卡片自动变为可启封并播放到期提示 |
| 阅读未来信 | 未来信（真实到期或预览路径）打开后，阅读窗顶部显示陶土色「时间锁已开启 · 来自过去的信」仪式横幅：写信日、约定启封日与相隔天数（中英双份日期格式） |
| 再次打开已读信 | 关闭阅读窗后点同一张已读卡片（或其「启封」按钮/注视）可再次打开；卡片级 `OpenCoalescer` 只合并 600ms 内的同爆发重复触发，不会像一次性布尔那样永久闩锁 |
| 浏览信匣 | 书桌信匣可左右滑动，也可点底部页点（每个圆点有 40dp 语义点击盒与「第 n 封信」标签）或信匣两侧圆形箭头逐页滚动；页脚双行提示滑动/点圆点教学；右缘灯组已避让第三张 peek 卡 |
| 阅读 | 独立信纸窗：A−/A+ 调字号、行距−/＋ 调行距（到达边界按钮禁用），滚动位置记忆；底部工具条含「上一封信 / 下一封信」圆形箭头（按书桌可启封序列启用）与「导出文本 / 导出图片」；关闭统一走左上「‹ 关闭」或系统返回/B-Y |
| 写信 | 写信台分段切换「普通信件 / 写给未来的自己」；标题、收件人可留空；正文为空时主按钮置灰，红色「请先写下正文」仅在正文失焦或尝试提交后出现；未来信可选明天起的日期（前一天/后一天/一年后，或「一周后 / 一月后 / 三月后」今天锚定快捷档），日期轴整行居中 |
| 首启引导 | 引导卡为 A 案长文案（中英），含品牌句与卡内「中文 / English」切换；「开始读信 / Start reading」完成引导并直接打开书桌上第一封可读信；设置面板内「重新查看使用引导 / Replay the welcome guide」可随时重放引导卡，且不改变 `onboardingDone` 已完成状态 |
| 封存确认 | 「封入信封」弹出二次确认；确认有重复提交防护（UI 标志 + 控制器内容时间窗去重 + 串行写队列）；返回键先关闭确认框 |
| 数据管理 | 设置 →「清除我的全部信件」需二次确认；锁定信面板可删除未到期信；清除后内置三封经典书信保留 |
| 主题与灯光 | 底部胶囊与页眉右侧季节芯片均可点击循环 自动/春/夏/秋/冬（芯片带 ≥60dp 热区与 Button 语义）；设置面板可精确调亮度、色温、字号、行距与各开关；书桌灯组锚点与灯罩高度已避让信匣第三张 peek 卡与右栏标题 |
| 返回 | 主窗弹层（确认框/引导/设置/锁定面板）由手柄 B-Y 或系统返回逐层关闭；读者窗、写信台窗内的返回（Compose BackHandler 与 Activity OnBackInvoked 路由）先关本窗，根层才退出 Activity |

三个空间窗口（书桌主窗 1120×680dp 最小 1040×640、信纸窗 880×1180dp 最小 760×1000、写信台 1120×780dp 最小 1000×700）与设置/锁定 Subwindow 共享同一个进程内 `LampLettersController`，状态与持久化实时同步。

## 环境要求

- JDK 21（本机验证命令使用 `~/.local/share/mise/installs/java/temurin-21`）；Vibe Lab 云端与 GitHub Actions 使用 JDK 17（Gradle 8.13 兼容）。
- Android SDK：compileSdk/targetSdk 35、build-tools 35.0.0、platforms;android-35；`ANDROID_HOME` 指向 `~/Library/Android/sdk`。
- 仅 arm64-v8a；PICO Spatial SDK BOM 6.3.4 来自已缓存的 Gradle 依赖（离线构建）。
- 生成商店物料与运行图标管线测试需要 Python 3 + Pillow（见 [`store/README.md`](store/README.md)）；`vibelab_check` 规则测试仅需标准库，完整 `tools` 测试套件共 61 项（无 Pillow 时 22 项图标管线测试自动跳过）。

## 构建与测试

```sh
# 本机（JDK 21）：离线构建 Debug APK 并运行全部 JVM 单元测试
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest

# 云端/CI（JDK 17）等价命令
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-17 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest

# Release 未签名 APK（Vibe Lab 云端签名；产物 app/build/outputs/apk/release/app-release-unsigned.apk）
./gradlew assembleRelease

# 仓库自带工具测试：VibeLab 规则 39 项 + 单卡图标管线 22 项 = 61 项
# （图标测试需要 Pillow；CI 先 pip install pyyaml pillow）
python3 -I -m unittest discover -s tools

# 规则检查（清单/物料/APK 对齐与体积）
python3 tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
```

当前 JVM 单元测试 166 个全部通过（138 个纯 JVM 测试：领域规则、状态机、JSON 编解码与原子存储并发、导出文案中英、i18n 文案完整性与引导 A 案/空态缺信/案头润色批断言、提交去重与清除竞态、日期快捷档与阅读连续序列、引导重放与空书桌重载 API 契约，固定种子驱动 45 模拟分钟的 `SoakSimulationTest` 浸泡与 `DueNotifier` 集合边界回归，以及 P1 预览到期控制器/横幅/日期 helper 与 P2 `OpenCoalescer` 时间窗合并、重复开信契约回归；外加 28 个 Robolectric 测试：`screenshot/` 下 19 个 Roborazzi/Robolectric Compose 截图测试（19 张 `store/screens/real-*.png`，含 `w1040dp-h640dp` 与 `w1120dp-h640dp` 两个生产最小窗复拍档、春夏秋冬书桌帧与英文书桌、首启引导中英卡、空正文写信首帧、未来写信加高捕获档、P1 锁定面板/未来信横幅中英 3 帧与 26sp/2.0 阅读帧，以及设置「重新查看使用引导」、空书桌写信/重载行动态、阅读缺信独立页、清除确认框 4 张新证据帧）、`ui/desk/EnvelopeCardSemanticsTest` 2 个 Compose 语义合并与信件级命名测试、`ui/desk/ShelfPagerControlsTest` 3 个信匣翻页箭头契约测试（`shelfScrollPrevCd/NextCd` 描述与首页禁用门控、60dp 命中目标、箭头与卡片/提示文字几何不重叠、点击逐页步进并翻转门控）、2 个 WCAG 令牌对比度测试与 2 个 PNG 导出渲染/回收测试）；Python 工具测试 61 项全部通过（VibeLab 规则 39 + 移植自 vibelab-starter `3c212da` 的单卡自动边距图标管线 22）；`tools/make_icon.py --check`（R1001 内切圆 alpha=255、卡片四周边距 PASS ≥12%）与 `vibelab_check.py` 均无 FAIL；`spatial-lint --strict` 为 FAIL 0 error（仅余 1 条既有 warning：品牌源图 10sp CE-002 装饰印章字形；确认框遮罩 CE-010 已通过补 `Role.Button` 消除）。

稳定性验收见 [`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)：仓库内 `SoakSimulationTest` 以固定种子、16ms 假时钟帧驱动 45 模拟分钟（约 2300 个种子动作、会话开始/暂停/结束、语言切换、12 次持久化往返与冷启动重建、损坏恢复，断言状态机不变量、集合上限与往返相等，引擎墙钟 < 1s）；文档同时给出创作者本人在 PICO 头显上执行的 30 分钟真机浸泡协议（每 5 分钟操作与观察项、`dumpsys meminfo/gfxinfo/thermalservice` 命令、通过/失败标准与风险→代码位置映射表）。

生成品牌图标与商店物料（需要 Pillow）：

```sh
python3 -m venv /tmp/lamp-assets-venv && /tmp/lamp-assets-venv/bin/pip install pillow

# 商店海报/detail-1..4/方海报：先用 Roborazzi 在 JVM 上渲染真实 Compose 界面
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens   # -> store/screens/real-*.png
/tmp/lamp-assets-venv/bin/python tools/make_poster.py

# 品牌源图 + 程序化品牌插画（备选物料管线）
/tmp/lamp-assets-venv/bin/python tools/make_lamp_assets.py
# 由品牌源图生成 store/icon-1024.jpg 与包内 R1001 三层图标/SDF
/tmp/lamp-assets-venv/bin/python tools/make_icon.py \
  --source store/source/icon-source-1024.png --accent '#C05F3C'
# 只校验不重绘：R1001 内切圆 alpha==255、单卡四周边距（FAIL<8% / WARN 8-12% / PASS≥12%）
/tmp/lamp-assets-venv/bin/python tools/make_icon.py --check
```

`tools/make_poster.py` 默认把 `store/screens/real-*.png`（真实 Compose 内容的
JVM 渲染，详见 `store/README.md`）合成为海报与详情图；也可用
`--screenshot` / `--desk` / `--reader` / `--writing` 换成真机截图。
`tools/make_lamp_assets.py` 保留纯 Pillow 程序化插画管线。

## 目录结构

```
app/src/main/kotlin/io/github/boulea7/lampletters/
├── Main.kt                  # 三个 WindowContainer + PicoTheme 图
├── platform/                # LaunchActivity（OnBackInvoked 路由）、SpatialApplication
├── core/
│   ├── model/               # Letter/Draft/AppSettings/LocaleTag 等纯模型
│   ├── rules/               # LetterRules 校验/建信、ExportRules、ReadingTypography、灯色
│   ├── state/               # DwellTracker、OpenCoalescer、FutureLetterBanner、LetterLifecycle、DeskOrdering、DueNotifier
│   ├── store/               # LampFileStore + AtomicJsonFile（唯一 tmp + 原子 rename）
│   ├── codec/  time/  stats/
├── data/                    # SeedLetters（assets 三封信）、SettingsPrefsAdapter
├── i18n/LampCopy.kt         # zh/en 全部 UI 文案
├── state/LampLettersController.kt  # 进程共享状态、串行写队列、提交去重、返回路由
├── tokens/LampTokens.kt     # 暖纸/玻璃/季节/字号/热区令牌 + lampGlassSurface
├── spatial/                 # 反馈、铃声、触觉
└── ui/
    ├── common/LampUi.kt     # 按钮、模态对话框（消费遮罩）、Toast、LampMetaLine、衬线字体
    ├── desk/                # MainDeskScreen、DeskScene（程序化台灯）、EnvelopeCard
    ├── reader/              # ReaderScreen、LetterImageExporter
    ├── writing/             # WritingScreen
    └── settings/            # SettingsPanel、LockedLetterPanel
app/src/main/assets/         # NotoSerifSC OFL 字体、CC0 启封铃声、seed_letters.json
app/src/test/kotlin/         # 138 个纯 JVM 单元测试（含 soak/SoakSimulationTest 45 分钟模拟、预览到期、OpenCoalescer、日期快捷档、阅读序列、引导重放与重载契约回归、案头文案润色批断言）
                             # + screenshot/ 下 19 个 Roborazzi 截图测试（19 张 real-*.png）
                             # + ui/desk/EnvelopeCardSemanticsTest 2 个 Compose 语义测试
                             # + ui/desk/ShelfPagerControlsTest 3 个翻页箭头布局/语义/步进契约测试
                             # + tokens/ 2 个对比度测试 + 2 个 Robolectric 导出测试
tools/                       # vibelab_check、make_icon、make_poster、Python 工具测试、物料字体
store/                       # 商店图标/海报/详情图与品牌源图
docs/                        # SPEC.md、LETTER_SOURCES.md、VIBELAB_RULES.md、SOAK_CHECKLIST.md（30 分钟浸泡协议）
```

## 数据存储与隐私

所有数据只保存在设备上：

- `app-private/files/lampletters/user_letters.json`：用户普通信与未来信（原子写 + 损坏隔离为 `*.corrupt-<ts>.json`）。
- `app-private/files/lampletters/draft.json`：写信台草稿（防抖落盘；空白草稿删除文件）。
- `app-private/files/lampletters/reading_state.json`：已读时间、滚动位置。
- `SharedPreferences/lamp_letters_settings`：语言、主题季节、灯参数、字号行距、开关。

写入经单线程串行队列与唯一临时文件，避免并发写互相截断；写失败会记录日志并在主窗显示错误横幅。应用不收集任何数据、无账号、无统计/崩溃上报、无网络权限；导出仅通过系统 SAF 由用户指定目标。详见 [`PRIVACY.md`](PRIVACY.md)。

## 许可与署名

- 代码：[MIT License](LICENSE)，Copyright (c) 2026 Boulea7。
- 字体、CC0 铃声、图标与物料来源/许可：[`ASSET_CREDITS.md`](ASSET_CREDITS.md)。
- 三封内置书信的逐字文本、版本与公有领域依据：[`docs/LETTER_SOURCES.md`](docs/LETTER_SOURCES.md)。
- 产品与验收规格：[`docs/SPEC.md`](docs/SPEC.md)；Vibe Lab 提交规则：[`docs/VIBELAB_RULES.md`](docs/VIBELAB_RULES.md)；30 分钟浸泡协议与风险审计：[`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)。
- 提交 Vibe Lab / Space Program 时，网页表单需锁定完整 40 位 Commit SHA（`git rev-parse HEAD`）；`vibelab.yaml` 的 `repo_url` 指向公开仓库 `https://github.com/Boulea7/lamp-letters-xr`。

---

## English summary

**Letters Under the Lamp** is a quiet spatial letter-writing app for PICO Space Pro / Vibe Lab built with Kotlin and PICO Spatial SDK 6.3.4 Spatial Compose. A warm procedural desk lamp (adjustable brightness and 2200–4000K color temperature, four seasonal themes) lights a shelf of envelope cards. Gaze at an envelope for about one second (or pinch / trigger / button / Enter) to open it; the letter reads in a separate vertical window set in bundled OFL Noto Serif SC with adjustable size (18–34sp) and leading (1.5–2.2). A third writing desk saves ordinary letters or seals letters to the future with an unlock date (countdown only until due). TXT and PNG export go through the system Storage Access Framework. The app is fully offline, account-free, requests no INTERNET permission, stores everything in app-private storage, ships three public-domain Chinese classic letter excerpts with source/copyright basis, and supports Simplified Chinese (default) and English, plus reduce-transparency / reduce-motion / sound / haptic toggles and ≥60dp targets.

Build and test:

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest
python3 -I -m unittest discover -s tools
```

See [`PRIVACY.md`](PRIVACY.md), [`ASSET_CREDITS.md`](ASSET_CREDITS.md), [`docs/SPEC.md`](docs/SPEC.md) and [`docs/LETTER_SOURCES.md`](docs/LETTER_SOURCES.md) for details.
