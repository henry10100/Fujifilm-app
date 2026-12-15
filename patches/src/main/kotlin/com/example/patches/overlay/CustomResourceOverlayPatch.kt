package com.example.patches.overlay

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val RESOURCE_PREFIX = "custom-overlay/res"

@Suppress("unused")
val customResourceOverlayPatch = resourcePatch(
    name = "Custom Resource Overlay",
    description = "覆蓋自訂圖示、深色輸入框樣式與色碼，並局部優化 task_detail.xml 版面",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    execute {
        // =================================================================
        // 步驟 1：覆蓋 19 個 drawable 資源檔與 colors.xml
        // （已移除 layout/task_detail.xml，改由下方步驟 2 進行 DOM 局部修改）
        // =================================================================
        val targetFiles = listOf(
            // drawable
            "drawable/button03.png",
            "drawable/button05.png",
            "drawable/button_meter.png",
            "drawable/large02.png",
            "drawable/large03.png",
            "drawable/large04.png",
            "drawable/large05.png",
            "drawable/large06.png",
            "drawable/textview_style.xml",
            "drawable/t_call_ahead.png",
            "drawable/t_cancel.png",
            "drawable/t_debrief.png",
            "drawable/t_going.png",
            "drawable/t_history.png",
            "drawable/t_machine_card.png",
            "drawable/t_planning.png",
            "drawable/t_reject.png",
            "drawable/t_time_in.png",
            "drawable/t_time_out.png",

            // values
            "values/colors.xml",
        )

        val classLoader = object {}.javaClass.classLoader

        targetFiles.forEach { relativePath ->
            val resourcePath = "$RESOURCE_PREFIX/$relativePath"
            val inputStream = classLoader.getResourceAsStream(resourcePath)
                ?: throw PatchException("Patch 內部找不到資源檔: $resourcePath")

            val destination = get("res/$relativePath").toPath()
            Files.createDirectories(destination.parent)

            inputStream.use { stream ->
                Files.copy(stream, destination, StandardCopyOption.REPLACE_EXISTING)
            }
        }

        // =================================================================
        // 步驟 2：使用 DOM 局部優化 res/layout/task_detail.xml
        // =================================================================
        document("res/layout/task_detail.xml").use { doc ->
            // 1. 最外層容器加上左右與上方留白，避免元件貼齊螢幕邊緣
            val scrollView = doc.documentElement
            val rootLayout = scrollView.getElementsByTagName("LinearLayout").item(0) as? Element
            rootLayout?.apply {
                setAttribute("android:paddingLeft", "10.0dip")
                setAttribute("android:paddingRight", "10.0dip")
                setAttribute("android:paddingTop", "6.0dip")
            }

            // 2. 調整所有 TextView 欄位與標籤
            val textViews = doc.getElementsByTagName("TextView")
            for (i in 0 until textViews.length) {
                val tv = textViews.item(i) as? Element ?: continue
                val id = tv.getAttribute("android:id")

                // 隱藏最上方重複的「行程編號」標題
                if (id == "@id/gestureTextView") {
                    tv.setAttribute("android:visibility", "gone")
                }

                // 統一微調字體大小（從 20sp 改為 17sp，版面更俐落）
                if (tv.getAttribute("android:textSize") == "20.0sp") {
                    tv.setAttribute("android:textSize", "17.0sp")
                }

                // 左側標籤文字設為柔和淺灰白（#FFE5E5EA）
                if (id.isEmpty() && tv.getAttribute("android:text").startsWith("@string/")) {
                    tv.setAttribute("android:textColor", "#FFE5E5EA")
                }

                // 所有資料顯示框加上內距與純白文字，提升炭灰底色對比度
                if (id.startsWith("@id/taskDetail_")) {
                    tv.setAttribute("android:paddingLeft", "8.0dip")
                    tv.setAttribute("android:paddingRight", "8.0dip")
                    tv.setAttribute("android:paddingTop", "4.0dip")
                    tv.setAttribute("android:paddingBottom", "4.0dip")
                    tv.setAttribute("android:textColor", "#FFFFFFFF")
                }

                // 讓「問題描述」預設展開 3 行高度並靠左上對齊
                if (id == "@id/taskDetail_03") {
                    tv.setAttribute("android:minLines", "3")
                    tv.setAttribute("android:gravity", "top|left")
                }

                // 將「行動日報」原本看不清的純藍色改為高對比亮藍色
                if (id == "@id/taskDetail_10") {
                    tv.setAttribute("android:textColor", "#FF64B5F6")
                }
            }

            // 3. 拉開底部 12 顆功能按鈕的間距與高度
            val imageViews = doc.getElementsByTagName("ImageView")
            for (i in 0 until imageViews.length) {
                val iv = imageViews.item(i) as? Element ?: continue
                if (iv.getAttribute("android:layout_height") == "65.0sp") {
                    iv.setAttribute("android:layout_height", "68.0dip")
                    iv.setAttribute("android:layout_marginTop", "8.0dip")
                    iv.setAttribute("android:layout_marginLeft", "4.0dip")
                    iv.setAttribute("android:layout_marginRight", "4.0dip")
                }
            }
        }
    }
}
