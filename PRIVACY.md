# 隐私说明 / Privacy Policy — 灯下回信 · Letters Under the Lamp

最后更新 / Last updated: 2026-12-04（v0.1.0）

## 中文

灯下回信是一款**完全离线、本机存储**的空间写信应用：

- 应用不申请 `android.permission.INTERNET`，不包含任何网络请求、统计分析、崩溃上报、广告或账号系统。
- 你写的信件、草稿、阅读进度与设置只保存在设备的应用私有目录中：
  - `files/lampletters/user_letters.json`（信件）
  - `files/lampletters/draft.json`（未完成草稿）
  - `files/lampletters/reading_state.json`（已读时间与滚动位置）
  - `SharedPreferences/lamp_letters_settings`（语言、季节、灯光、字号行距与开关）
- 数据不会离开你的设备，除非你主动使用「导出文本 / 导出图片」：导出通过 Android 系统 Storage Access Framework 弹出系统文件选择器，由你选择保存位置；应用不申请存储权限，也无法访问你未选择的文件。
- 清除数据（设置 → 清除我的全部信件）会删除上述用户文档并重置内存状态；内置的三封公有领域经典书信随 APK 提供，不属于你的个人数据。
- 应用使用的 PICO Spatial SDK 与系统能力遵循 PICO 平台条款；本应用自身不收集任何个人信息。仓库公开代码中不包含真实姓名、手机号、邮箱、序列号或内网地址。

## English

Letters Under the Lamp is a fully offline, on-device spatial letter-writing app:

- It does not request `android.permission.INTERNET` and contains no networking, analytics, crash reporting, advertising or accounts.
- Your letters, drafts, reading progress and settings live only in the app-private storage on this device (`files/lampletters/*.json` and `SharedPreferences/lamp_letters_settings`).
- Data never leaves the device unless you explicitly export TXT/PNG. Export uses the Android Storage Access Framework system picker so you choose the destination; the app requests no storage permission and cannot touch files you did not select.
- "Delete all my letters" removes the user documents above and resets in-memory state. The three bundled public-domain classic letters ship inside the APK and are not personal data.
- PICO Spatial SDK and system capabilities are governed by the PICO platform terms; the app itself collects no personal information.

## 联系 / Contact

仓库与问题反馈：<https://github.com/Boulea7/lamp-letters-xr>（公开仓库；请勿在 issue 中提交密码、令牌或其他敏感信息）。
