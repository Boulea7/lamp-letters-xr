# 参与灯下回信的开发

[项目首页](README.md) · [English guide](README.en.md) · [产品规格](docs/SPEC.md)

修改前先按文末目录定位模块。调整封存日期时，从 `core/rules/LetterRules.kt` 的日期校验开始，再看控制器里的预览状态与阅读窗横幅。改动文案时同步维护 `i18n/LampCopy.kt` 的中英文版本。

## 本地验证

在仓库根目录使用 JDK 17（与 [CI](.github/workflows/ci.yml) 一致）或 JDK 21，将 `JAVA_HOME` 指向 JDK，`ANDROID_HOME` 指向装有 API 35 和 Build Tools 35.0.0 的 Android SDK。

```sh
./gradlew assembleDebug testDebugUnitTest
```

- 用一封测试信核对封存、预览、进程重启后恢复锁定和到期启封。关闭阅读窗后重新打开同一封信，检查滚动位置与重复触发。卡片级 `OpenCoalescer` 合并 600 ms 内的重复操作。
- 改动布局时检查书桌最小尺寸 1040×640 dp 和 1120×640 dp 窗口里的翻页箭头、第三张卡片与灯控，并检查两种语言的按钮标签。信纸窗和写信台的最小尺寸分别为 760×1000 dp 和 1000×700 dp。
- `SoakSimulationTest` 通过固定种子和假时钟模拟 45 分钟，覆盖持久化、重建和损坏恢复。空间窗口、返回路由和温度表现需要按[真机流程](docs/SOAK_CHECKLIST.md)另测 30 分钟。

## 发布检查

使用安装了 PyYAML 和 Pillow 的 Python 3 环境。缺少 Pillow 时图标测试会跳过。[CI](.github/workflows/ci.yml) 构建未签名 APK，执行规则检查与 Python 测试。上面的 JVM 测试需要另跑。

```sh
./gradlew assembleRelease
python3 tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
python3 -I -m unittest discover -s tools
```

Vibe Lab 在云端签名。提交时核对 [vibelab.yaml](vibelab.yaml) 中的仓库地址，并按[提交规则](docs/VIBELAB_RULES.md)在网页表单填写 `git rev-parse HEAD` 输出的完整 40 位提交 SHA。

## 提交 PR

说明操作步骤、预期与实际结果、已运行的检查和未覆盖的设备。界面变更请标明窗口大小、语言和截图来源，用示例文本替代私人信件。执行 `git diff --check` 和 `git status --short`，检查是否意外改写了商店素材。新增素材请更新[来源和许可](ASSET_CREDITS.md)，新增书信请补充[版本与来源](docs/LETTER_SOURCES.md)。

## 生成商店素材

以下命令会重写相应图片，仅在更新素材时执行。图标管线移植自 vibelab-starter 的 `3c212da`。截图映射及真机替换方法见[商店指南](store/README.md)。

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
app/src/test/kotlin/         # 领域、状态、存储、浸泡模拟、截图、语义、对比度与导出测试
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
