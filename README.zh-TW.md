# 燈下回信 · Letters Under the Lamp

[简体中文](README.md) · 繁體中文 · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

在 PICO Space Pro 上，書桌、信紙和寫信桌各有一扇空間視窗。你可以在燈下讀一段傅雷、朱生豪或林覺民的家書與情書，也可以寫封信給一年後的自己。

![檯燈下的信匣](store/poster-2560x1440.jpg)

## 讀第一封信

1. 在歡迎畫面選擇簡體中文（預設）或英文。點選「Start reading」就能打開第一封可讀的信。想再看一次導覽，可從設定開啟。
2. 回到書桌，滑動信匣或點選箭頭、頁面指示點來翻頁。注視信封約一秒，進度環跑完即開信，移開視線就能取消。也可以捏合手指、扣下控制器扳機、點選「Open」，或將焦點移到按鈕後按 Enter。
3. 在信紙視窗調整 Noto Serif SC 的字級（18–34 sp）和行距（1.5–2.2 倍）。底部箭頭可切換已能開啟的信。再次開信時會回到上次閱讀的位置。系統返回鍵或控制器 B/Y 會先關閉最上層的面板或子視窗。
4. 點選季節標籤，在自動模式和四季之間切換。設定裡可調整亮度與色溫（2200–4000 K）、降低透明度、減少動態效果，以及開關音效和觸覺回饋。

## 寫給未來的自己

點選「Write」並輸入內文。標題和收件人可以留白。一般信件可直接儲存。選擇「To my future self」時，開信日期最早是明天，也可從今天起算一週、一個月或三個月。點選「Seal the envelope」後再確認。

書桌上會顯示倒數計時。到期開信時，信紙上方會列出寫信日、約定開信日和相隔天數。

> **封存只限制一般開信流程。** 任何使用這個應用程式的人都能透過「Details → Preview the unlocked view (temporary)」提前閱讀。預覽會保留原訂日期。應用程式的處理程序重新啟動後，未到期的信會再次鎖定。

## 隱私與匯出

應用程式離線運作，無須帳號，也不要求 `INTERNET` 權限。信件、草稿、閱讀進度和設定都存放在本機的應用程式私有空間。從信紙視窗匯出 UTF-8 純文字或 PNG 時，透過系統檔案選擇器指定位置，無須儲存空間權限。未到期的信可個別刪除。在設定中確認刪除全部個人信件後，三封內建書信仍會保留。[隱私權說明](PRIVACY.md)

## 建置與驗證

專案使用 Kotlin 和 PICO Spatial SDK 6.3.4 Spatial Compose，僅支援 `arm64-v8a`，最低 API 等級為 32。將 `JAVA_HOME` 指向 JDK 17（與 CI 相同）或 21，`ANDROID_HOME` 指向已安裝 API 35 和 Build Tools 35.0.0 的 Android SDK。在儲存庫根目錄建置並執行 JVM 測試。第二行需要 adb，並須連接已授權偵錯的頭戴裝置。

```sh
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

初次建置須下載相依套件，快取齊全後可加上 `--offline`。在頭戴裝置上封存一封明天開啟的測試信，預覽後重新啟動應用程式的處理程序，確認倒數計時恢復。

[貢獻指南](CONTRIBUTING.md)涵蓋原始碼目錄、資料檔案、Python 測試、素材製作和未簽署 APK 檢查。另見[產品規格](docs/SPEC.md)、[實機穩定性測試](docs/SOAK_CHECKLIST.md)和 [Vibe Lab 提交規則](docs/VIBELAB_RULES.md)。

## 畫面預覽

海報與展示圖採用 Roborazzi 和 Robolectric 在 JVM 上繪製的 Compose 畫面，未包含空間視窗外框和背景模糊效果。詳見[商店素材與實機擷取指南](store/README.md)。

![書桌與檯燈控制項](store/detail-1.jpg)

![信紙與匯出工具列](store/detail-2.jpg)

![寫信桌與日期選擇器](store/detail-3.jpg)

![未來信開啟時的橫幅](store/detail-4.jpg)

## 授權與致謝

程式碼採用 [MIT 授權](LICENSE)，© 2026 Boulea7。[素材來源](ASSET_CREDITS.md)列出字型、鈴聲與圖示的出處。[書信來源](docs/LETTER_SOURCES.md)記錄三段節選的版本及在中國進入公有領域的依據。
