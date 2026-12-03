# ASSET_CREDITS — 灯下回信 / Letters Under the Lamp

本仓库公开。应用离线运行、无账号、无网络权限；随 APK 打包的第三方素材只有下列
OFL 字体与 CC0 音频。所有矢量图标均为应用内自绘 `ImageVector`/`Canvas` 或
PICO Spatial SDK 自带 `PicoIcons`（SDK 许可随依赖），未复制任何图标集 SVG。

## 1. 字体（SIL Open Font License 1.1）

| 用途 | 文件（仓库内） | 来源 | 许可 |
| --- | --- | --- | --- |
| 信纸正文衬线（读者窗标题与正文、导出 PNG 排版） | `app/src/main/assets/fonts/NotoSerifSC.ttf`（上游 `NotoSerifSC[wght].ttf`，可变字重） | Google Fonts 仓库 `ofl/notoserifsc`，经本机 CC0/OFL 素材库 `pico-asset-library/fonts-icons/fonts/noto-serif-sc/` 逐字节复制；SHA-256 `050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9` | SIL OFL 1.1，许可全文见 `app/src/main/assets/fonts/NotoSerifSC-OFL.txt` |
| 商店物料图（图标/海报脚本渲染中文标题） | `tools/fonts/NotoSansSC-VF.ttf`（上游 `NotoSansSC[wght].ttf`，可变字重 100–900；与曾打包进 APK 的 `NotoSansSC.ttf` 逐字节相同，SHA-256 `a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da`） | Google Fonts 仓库 `ofl/notosanssc`，经 `vibelab-starter/tools/fonts/` 与素材库 `pico-asset-library/fonts-icons/fonts/noto-sans-sc/` 复制 | SIL OFL 1.1，许可全文见 `tools/fonts/NotoSansSC-OFL.txt`。该字体**不打包进 APK**：应用 UI 铬件使用 PICO Spatial 主题默认无衬线字体，以控制 APK 体积并避免未使用资产 |

OFL 要求：字体本身不得单独售卖；修改后的衍生字体不得继续使用保留字体名
（Reserved Font Name：Noto / Source 相关名称）。本应用未修改字体字形，仅按
文件名简化后原样使用，并随附许可文本。版权声明：Copyright 2014–2021 Adobe
(https://www.adobe.com/) 与 Google Inc.，with Reserved Font Name 'Source'。

## 2. 音频（CC0 1.0）

| 用途 | 文件（仓库内） | 来源 | 许可与作者 |
| --- | --- | --- | --- |
| 启封轻柔短铃（`seal_open.wav`，16-bit PCM、48 kHz、mono、约 1.8 s，由源 MP3 截取前 1.8 s 并淡出、重采样转码） | `app/src/main/assets/audio/seal_open.wav` | Freesound 声音 ID **418164**，作者 **johnnyguitar01**，标题 *Gentle Chime Tree*；源文件 `pico-asset-library/audio/freesound/gentle-notification/418164_johnnyguitar01_gentle-chime-tree-wav_hq.mp3`；来源页 `https://freesound.org/people/johnnyguitar01/sounds/418164/` | **CC0 1.0**（`https://creativecommons.org/publicdomain/zero/1.0/`）。CC0 不要求署名；此处按素材库台账保留来源 ID、作者与标题以示尊重。转码仅做截取、淡出与格式转换，未改变声音内容。 |
| 模板自带提交提示音（PICO Core `AudioResource` 预加载示例，实际 UI 反馈以 PICO 系统音效为主） | `app/src/main/assets/audio/spatial_commit_cue.wav` | VibeLab Starter 模板随附素材（`vibelab-starter`），16-bit mono 48 kHz PCM | 随模板以项目许可分发；本应用仅在 `SpatialAudioCuePlayer` 中预加载并在释放时 `close()`，不作为主要听感。 |

本应用不包含背景音乐或环境循环音。所有音频调用均有防御性 `try/catch`，音频
服务不可用或资源缺失时不影响任何流程。音效开关关闭时不播放自定义铃声与系统
提示音。

## 3. 图标与视觉

- 界面功能图标使用 PICO Spatial SDK 6.3.4 自带 `com.pico.spatial.ui.design.icons.PicoIcons`
  （`Lock / Clock / Edit / Book / ArrowLeft / Download / Image / Sun / Bulb /
  Gear / Check / Delete / Plus / VolumeNone` 等），其许可随 PICO Spatial SDK
  依赖与 Vibe Lab 平台条款。
- 信封、封盖、台灯、灯臂、光晕、季节窗外光影、进度环等均为应用内 Compose
  `Canvas`/`ImageVector` 程序化绘制的原创矢量图形，未使用 emoji 充当图标，
  未复制 Lucide/Tabler/Phosphor/Material Symbols 图标集文件。
- 启动器与 PXRC-Package-R1001 三层 3D 图标（`app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png`、
  `app/src/main/res/drawable/icon_3d_layer_{0,1,2}.png`、`icon_3d_sdf_{0,1,2}.png` 与
  `values/drawables_3d.xml`）已替换为「灯下回信」品牌图：品牌源图
  `store/source/icon-source-1024.png` 是本仓库 `tools/make_lamp_assets.py` 用 Pillow
  程序化绘制的原创标志（青铜台灯照亮盖有陶土「灯」字火漆印的信封，配色取自
  `tokens/LampTokens.kt`），再由模板管线 `tools/make_icon.py --accent '#C05F3C'`
  生成三层图标、SDF 掩码、扁平启动器图标与 `store/icon-1024.jpg`，并通过 R1001
   inscribed-circle alpha==255 校验。
- 商店宽海报 `store/poster-2560x1440.jpg`、方海报 `store/square-poster-1024.jpg`
  与详情图 `store/detail-1..3.jpg` 由 `tools/make_poster.py` 合成：底图是
  Roborazzi/Robolectric 在 JVM 上渲染的应用真实 Compose 界面
  （`store/screens/real-*.png` 共 7 张，由 `:app:recordStoreScreens` 复现；
  提交 9bc5631 引入、6a6284c 做对比与排版打磨），脚本用 Pillow 加
  `tools/fonts/NotoSansSC-VF.ttf` 与 `app/src/main/assets/fonts/NotoSerifSC.ttf`
  （均为 SIL OFL 1.1）排版标题与说明。因此这些成图是真实界面的 JVM 渲染合成，
  既不是 `tools/make_lamp_assets.py` 的纯 Pillow 程序化 UI 示意，也不是头显截图。
  `tools/make_lamp_assets.py` 保留纯 Pillow 程序化品牌插画管线：它绘制上一条所述的
  品牌标志源图 `store/source/icon-source-1024.png`，也可另行绘制同路径的备选
  海报/详情图。上架前可按 `store/README.md` 用真机 2560×1440 截图经
  `make_poster.py --screenshot/--desk/--reader/--writing` 替换详情图。

## 4. 书信内容

内置 3 封离线示例信为中国已进入公有领域的名人书信短片段，逐字文本、版本与
公有领域依据见 [`docs/LETTER_SOURCES.md`](docs/LETTER_SOURCES.md) 与
`app/src/main/assets/letters/seed_letters.json` 中每封信的 `source` 字段；
应用内「设置 → 关于与出处」可查看同样信息。历史人物姓名与书信原文属于作品
内容本身，不涉及任何在世个人信息。

## 5. 其他依赖

仅使用 `gradle/libs.versions.toml` 中已声明的 PICO Spatial SDK BOM 6.3.4
（`com.pico.spatial:*`）与 AndroidX core-ktx / annotation / appcompat；
纯 JVM 测试使用 JUnit 4 与 `org.json:json`（仅测试 classpath）。未引入网络、
统计、崩溃上报、账号或 Room/ksp/kotlinx-serialization 依赖；Manifest 未声明
`android.permission.INTERNET` 或任何存储权限，导出经 Storage Access Framework
由用户主动选择位置。
