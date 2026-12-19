# 灯下回信 · Letters Under the Lamp

简体中文 · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

在 PICO Space Pro 上，书桌、信纸和写信台各有一扇空间窗口。你可以读一段傅雷、朱生豪或林觉民的家书与情书，也可以给一年后的自己写封信。

![台灯下的信匣](store/poster-2560x1440.jpg)

## 读第一封信

1. 在引导卡上选择简体中文（默认）或 English，点「开始读信」直接打开第一封可读的信。设置里可以重看引导。
2. 回到书桌，滑动信匣或点箭头、页点翻页。注视信封约一秒，进度环走完即启封，移开视线可取消。也可以捏合、按扳机、点「启封」或让按钮获得焦点后按 Enter。
3. 在信纸窗用 A−/A+ 调整 Noto Serif SC 字号（18–34 sp），行距可设为 1.5–2.2 倍。底部箭头切换可读信件。关闭后再打开，应用会记住阅读位置。系统返回或手柄 B/Y 先关闭当前弹层或子窗。
4. 点季节标签切换自动、春、夏、秋、冬。设置里可调亮度、色温（2200–4000 K）、透明度、动态效果、声音与触觉。

## 给未来的自己写信

在写信台输入正文，标题和收件人可留空。「普通信件」可直接保存。选「写给未来的自己」时，最早可选明天，也可以从今天起算一周、一个月或三个月。点「封入信封」再确认。

书桌显示倒计时。到期后启封，信纸顶部会显示写信日、约定启封日和相隔天数。

> **封存仅控制界面上的阅读时间。** 在「详情」里选「预览到期后的样子（仅本次模拟）」即可提前阅读。预览不改保存的日期，重启应用进程后，未到期的信会恢复锁定。

## 隐私与导出

应用离线运行，无需账号，不申请 `INTERNET` 权限。信件、草稿、阅读进度和设置保存在本机应用私有目录。阅读窗可通过系统文件选择器导出 UTF-8 文本或 PNG，无需存储权限。未到期的信可单独删除。在设置里确认「清除我的全部信件」后，三封内置信件仍会保留。[隐私说明](PRIVACY.md)

## 构建与验证

项目使用 Kotlin 和 PICO Spatial SDK 6.3.4 Spatial Compose，限 `arm64-v8a`，最低 API 32。配置 `JAVA_HOME`（CI 用 JDK 17，本地也可用 21）和 `ANDROID_HOME`（Android API 35、Build Tools 35.0.0）。在仓库根目录构建并运行 JVM 测试。第二行需要连接已授权调试的头显并安装 adb。

```sh
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

首次构建需下载依赖，缓存齐全后可加 `--offline`。在头显上封存一封明天启封的测试信，预览后重启进程，确认倒计时恢复。[贡献指南](CONTRIBUTING.md)包含源码目录、数据文件、Python 测试、素材生成和未签名 APK 检查。另见[产品规格](docs/SPEC.md)、[真机稳定性测试](docs/SOAK_CHECKLIST.md)和 [Vibe Lab 提交规则](docs/VIBELAB_RULES.md)。

## 界面图集

海报和详情图由 Roborazzi/Robolectric 在 JVM 上渲染的 Compose 画面合成，未包含空间宿主和背景模糊。参见[商店素材与真机截图流程](store/README.md)。

![书桌与灯控](store/detail-1.jpg)

![信纸与导出工具栏](store/detail-2.jpg)

![写信台与日期选择](store/detail-3.jpg)

![未来信启封横幅](store/detail-4.jpg)

## 许可与署名

代码采用 [MIT 许可](LICENSE)，© 2026 Boulea7。[素材署名](ASSET_CREDITS.md)列出字体、铃声与图标来源。[书信出处](docs/LETTER_SOURCES.md)记录三段节选的版本与在中国进入公有领域的依据。
