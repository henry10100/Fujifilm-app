# Patches

> Generated from `patches-list.json` — **v1.7.72** (`main`) · **10 patches** across **2 apps** · back to [README](README.md)

---

## Xerox Service (com.xerox.service)

| Patch | Details |
|---|---|
| **Bottom Nav Theme Toggle** | 將底部導覽列中間的「行動日報」改為深／淺色模式即時切換鍵，並自動記憶上次選擇的模式 |
| **Custom Resource Overlay** | 覆蓋自訂圖示並以 DOM 修改色碼與版面，支援系統深／淺色自動切換、自訂手機內 App 圖示<br><sub>Options: 自訂 App 圖示路徑</sub> |
| **Debrief Back Button** | 在日報作業畫面左上角顯示返回箭頭，點箭頭或按手機返回鍵皆直接回到行程管理詳情頁 |
| **Debug Debrief Entry** | 除錯用：顯示「單筆」按鈕，並繞過前置檢查直接進入日報作業、保養卡、備品 (Spare) 與抄錶 (Meter) 畫面<br><sub>Options: 顯示「單筆」按鈕, 啟用日報作業除錯, 啟用保養卡除錯, +3 more</sub> |
| **Meter Error AlertDialog** | 將抄錶檢核失敗的 Toast 改為可完整顯示多行的 AlertDialog |
| **Notice Large Dark Mode** | 修正大型零件通知列表 (NotificationsFragment$ListAdapter) 深／淺色字色並移除客戶名稱前多餘冒號 |
| **Task List Dark Mode** | 修正工單列表 (TaskFragment$ListAdapter) 在深色模式下寫死淺灰底色與低對比深藍字的問題 |

---

## 台灣富士軟片資訊保養卡 (com.fujifilm.machineCard)

| Patch | Details |
|---|---|
| **In-App Dark Mode Toggle** | 在主標題列右上角新增淺色／深色兩段切換按鈕並記憶設定 |
| **Support Dark Mode** | 為保養卡 App 加上深淺色模式支援 |
| **Unsigned Send Button Hint** | 未簽名時點擊灰色的送出資料按鈕會跳出提示 |

---
