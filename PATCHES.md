# Patches

> Generated from `patches-list.json` — **v1.7.62** (`main`) · **8 patches** across **2 apps** · back to [README](README.md)

---

## Xerox Service (com.xerox.service)

| Patch | Details |
|---|---|
| **Custom Resource Overlay** | 覆蓋自訂圖示並以 DOM 修改色碼與版面，支援系統深／淺色自動切換、自訂手機內 App 圖示<br><sub>Options: 自訂 App 圖示路徑</sub> |
| **Debrief Back Button** | 在日報作業畫面左上角顯示返回箭頭，點箭頭或按手機返回鍵皆直接回到行程管理詳情頁 |
| **Debug Debrief Entry** | 除錯用：繞過前置檢查，點擊「日報作業」直接進入 DebriefActivity、點擊「保養卡」直接開啟保養卡 App<br><sub>Options: 啟用日報作業除錯, 啟用保養卡除錯, 保養卡除錯單號</sub> |
| **Notice Large Dark Mode** | 修正大型零件通知列表 (NotificationsFragment$ListAdapter) 深／淺色字色並移除客戶名稱前多餘冒號 |
| **Show Single Record Button** | 在行程管理頁面上方顯示「單筆」按鈕（方便在無行程時進入詳細頁面除錯） |
| **Task List Dark Mode** | 修正工單列表 (TaskFragment$ListAdapter) 在深色模式下寫死淺灰底色與低對比深藍字的問題 |

---

## 台灣富士軟片資訊保養卡 (com.fujifilm.machineCard)

| Patch | Details |
|---|---|
| **Support Dark Mode** | 為保養卡 App 加上深淺色模式支援 |
| **Unsigned Send Button Hint** | 未簽名時點擊灰色的送出資料按鈕會跳出提示 |

---
