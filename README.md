<img src="docs/icon.png" width="96" alt="側門圖示">

# 側門

前門管得嚴，就走側門。

在 Android 手機上，透過 [Shizuku](https://shizuku.rikka.app/) 以 adb（shell）權限安裝 APK，不需要 root。

<p>
  <img src="docs/setup.png" width="200" alt="連線步驟">
  <img src="docs/ready.png" width="200" alt="安裝清單">
  <img src="docs/installing-dark.png" width="200" alt="深色模式安裝中">
</p>

## 功能

- 支援 `.apk`、`.apks`、`.xapk`、`.apkm`，可一次選多個
- 自動挑選符合手機 CPU 與螢幕密度的 split APK
- 可從檔案管理員直接開啟或分享 APK 給本 App
- 檔案會先排進清單，顯示名稱、套件與版本變化，按下安裝才會動作
- 顯示安裝進度，支援深色模式
- 常見安裝錯誤附中文說明

## 使用方式

需要 Android 8 以上；免電腦啟動 Shizuku 需要 Android 11 以上。

1. 安裝 Shizuku，依它的說明用「無線偵錯」配對並啟動。
2. 開啟本 App，照畫面上的步驟完成授權。
3. 按「選擇安裝檔」，確認清單後按「安裝」。

手機重新開機後，通常要再啟動一次 Shizuku。

## 限制

- 不會複製 XAPK 內的 OBB 資料。
- 不支援 bundletool 產生的 `.apks`（用 `--mode=universal` 匯出的可以）。
- 不能略過簽章檢查，也不能略過 Play 安全防護或廠商的限制。
- Google 的開發者驗證 FAQ 說明 adb 安裝不需驗證，但沒有明文提到手機自連 adb 或 Shizuku，日後可能改變。
  備案是用電腦執行 `adb install -r app.apk`。

## 自行編譯

需要 JDK 17 與 Android SDK 35：

```
./gradlew assembleRelease
```

APK 會在 `app/build/outputs/apk/release/`。推送到 `main` 時，GitHub Actions 也會編譯，可在該次執行的 Artifacts 下載。

## 固定簽章

沒有設定金鑰時會用臨時的 debug 簽章，每次 CI 產生的 APK 簽章都不同，無法互相覆蓋更新。要發布前請建立自己的金鑰並妥善備份：

```
keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks
```

再到 GitHub 的 Settings → Secrets and variables → Actions 新增 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。
