package com.example.patches.overlay

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val RESOURCE_PREFIX = "custom-overlay/res"

@Suppress("unused")
val customResourceOverlayPatch = resourcePatch(
    name = "Custom Resource Overlay",
    description = "覆蓋自訂圖示、App 名稱與色碼，支援系統深／淺色自動切換、自訂手機內 App 圖示並優化版面",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    val customIconPath by stringOption(
        key = "customIconPath",
        default = "",
        title = "自訂 App 圖示路徑",
        description = "輸入手機內 PNG 圖示的完整路徑（例如 /storage/emulated/0/Download/service_icon.png）。留空則使用內建預設圖示。",
    )

    val customAppName by stringOption(
        key = "customAppName",
        default = "",
        title = "自訂 App 名稱",
        description = "輸入要顯示在桌面與系統資訊的 App 名稱。留空則保留原本名稱。",
    )

    execute {
        // =================================================================
        // 步驟 1：覆蓋 drawable、暗黑版 textview_style 與 colors.xml
        // =================================================================
        val targetFiles = listOf(
            // drawable (明亮 / 共用)
            "drawable/service_icon.png",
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

            // drawable-night (暗黑模式專用輸入框)
            "drawable-night/textview_style.xml",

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

        // 若使用者有填寫手機內自訂圖示路徑，覆蓋內建預設的 service_icon.png
        val iconDestFile = get("res/drawable/service_icon.png")
        val userPath = customIconPath?.trim().orEmpty()
        if (userPath.isNotEmpty()) {
            val localIcon = File(userPath)
            if (!localIcon.exists() || !localIcon.isFile) {
                throw PatchException("找不到自訂圖示檔案，請確認路徑與存取權限：$userPath")
            }
            localIcon.copyTo(iconDestFile, overwrite = true)
        }

        // 同步覆蓋 APK 內所有解析度資料夾中的舊版 service_icon（例如 drawable-xxhdpi）
        val resDir = get("res")
        resDir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("drawable-") && it.name != "drawable-night" }
            ?.forEach { dir ->
                val existingIcon = dir.resolve("service_icon.png")
                if (existingIcon.exists()) {
                    iconDestFile.copyTo(existingIcon, overwrite = true)
                }
            }

        // =================================================================
        // 步驟 2：寫入明亮 (values) 與暗黑 (values-night) 字體與底色色碼
        // =================================================================
        fun Document.upsertColor(name: String, value: String) {
            val colors = getElementsByTagName("color")
            for (i in 0 until colors.length) {
                val node = colors.item(i) as? Element ?: continue
                if (node.getAttribute("name") == name) {
                    node.textContent = value
                    return
                }
            }
            val newColor = createElement("color").apply {
                setAttribute("name", name)
                textContent = value
            }
            documentElement.appendChild(newColor)
        }

        // 明亮模式字色與底色
        document("res/values/colors.xml").use { doc ->
            doc.upsertColor("custom_task_label_text", "#FF1C1C1E") // 深炭黑標籤
            doc.upsertColor("custom_task_value_text", "#FF000000") // 純黑內容字
            doc.upsertColor("custom_task_link_text", "#FF0066CC")  // 深藍行動日報字
            doc.upsertColor("custom_app_background", "#FFD5D9E0")  // 明亮模式全局淺灰底色
        }

        // 暗黑模式字色與底色
        val nightColorsFile = get("res/values-night/colors.xml")
        if (!nightColorsFile.exists()) {
            nightColorsFile.parentFile?.mkdirs()
            nightColorsFile.writeText(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <resources>
                    <color name="custom_task_label_text">#FFE5E5EA</color>
                    <color name="custom_task_value_text">#FFFFFFFF</color>
                    <color name="custom_task_link_text">#FF64B5F6</color>
                    <color name="custom_app_background">#FF121212</color>
                </resources>
                """.trimIndent(),
            )
        } else {
            document("res/values-night/colors.xml").use { doc ->
                doc.upsertColor("custom_task_label_text", "#FFE5E5EA") // 柔和淺灰白標籤
                doc.upsertColor("custom_task_value_text", "#FFFFFFFF") // 純白內容字
                doc.upsertColor("custom_task_link_text", "#FF64B5F6")  // 高對比亮藍行動日報字
                doc.upsertColor("custom_app_background", "#FF121212")  // 暗黑模式全局深色底色
            }
        }

        // =================================================================
        // 步驟 3：使用 DOM 局部優化 res/layout/task_detail.xml（保留原始字體大小）
        // =================================================================
        document("res/layout/task_detail.xml").use { doc ->
            val scrollView = doc.documentElement
            scrollView.setAttribute("android:background", "@color/custom_app_background")

            val rootLayout = scrollView.getElementsByTagName("LinearLayout").item(0) as? Element
            rootLayout?.apply {
                setAttribute("android:layout_height", "wrap_content")
                setAttribute("android:background", "@color/custom_app_background")
                setAttribute("android:paddingLeft", "10.0dip")
                setAttribute("android:paddingRight", "10.0dip")
                setAttribute("android:paddingTop", "6.0dip")
                setAttribute("android:paddingBottom", "80.0dip")
            }

            val textViews = doc.getElementsByTagName("TextView")
            for (i in 0 until textViews.length) {
                val tv = textViews.item(i) as? Element ?: continue
                val id = tv.getAttribute("android:id")

                if (id == "@id/gestureTextView") {
                    tv.setAttribute("android:visibility", "gone")
                }

                // 左側標籤改用動態色碼
                if (id.isEmpty() && tv.getAttribute("android:text").startsWith("@string/")) {
                    tv.setAttribute("android:textColor", "@color/custom_task_label_text")
                }

                // 資料顯示框改用動態色碼
                if (id.startsWith("@id/taskDetail_")) {
                    tv.setAttribute("android:paddingLeft", "8.0dip")
                    tv.setAttribute("android:paddingRight", "8.0dip")
                    tv.setAttribute("android:paddingTop", "4.0dip")
                    tv.setAttribute("android:paddingBottom", "4.0dip")
                    tv.setAttribute("android:textColor", "@color/custom_task_value_text")
                }

                // 「行動日報」欄位改用動態亮／深藍
                if (id == "@id/taskDetail_10") {
                    tv.setAttribute("android:textColor", "@color/custom_task_link_text")
                }
            }

            val rowFirstIds = setOf("@id/taskPlanning", "@id/taskCallAhead", "@id/taskSpareParts")
            val allButtonIds = setOf(
                "@id/taskPlanning", "@id/taskGoing", "@id/taskTimeIn", "@id/taskTimeOut",
                "@id/taskCallAhead", "@id/taskReject", "@id/taskCancel", "@id/cardHistory",
                "@id/taskSpareParts", "@id/taskMeter", "@id/taskMachineCard", "@id/taskDebrief",
            )

            val imageViews = doc.getElementsByTagName("ImageView")
            for (i in 0 until imageViews.length) {
                val iv = imageViews.item(i) as? Element ?: continue
                val id = iv.getAttribute("android:id")
                if (id !in allButtonIds) continue

                iv.setAttribute("android:layout_width", "65.0sp")
                iv.setAttribute("android:layout_height", "65.0sp")
                iv.setAttribute("android:layout_weight", "1.0")
                iv.setAttribute("android:layout_marginTop", "4.0dip")
                iv.setAttribute("android:layout_marginLeft", if (id in rowFirstIds) "0.0dip" else "4.0dip")
                iv.removeAttribute("android:layout_marginRight")

                val rowLayout = iv.parentNode as? Element
                if (rowLayout != null && rowLayout.tagName == "LinearLayout") {
                    rowLayout.setAttribute("android:layout_height", "wrap_content")
                    rowLayout.removeAttribute("android:layout_weight")
                    rowLayout.setAttribute("android:paddingTop", "0.0dip")
                    rowLayout.setAttribute("android:paddingBottom", "0.0dip")
                    rowLayout.setAttribute(
                        "android:layout_marginTop",
                        if (id == "@id/taskPlanning") "8.0dip" else "0.0dip",
                    )
                }
            }
        }

        // =================================================================
        // 步驟 4：優化 tab2.xml、main.xml 與 listview_item.xml
        // =================================================================
        listOf("res/layout/tab2.xml", "res/layout/main.xml").forEach { layoutPath ->
            val layoutFile = get(layoutPath)
            if (layoutFile.exists()) {
                document(layoutPath).use { doc ->
                    (doc.documentElement as? Element)?.setAttribute(
                        "android:background",
                        "@color/custom_app_background",
                    )

                    val radioButtons = doc.getElementsByTagName("RadioButton")
                    for (i in 0 until radioButtons.length) {
                        val rb = radioButtons.item(i) as? Element ?: continue
                        rb.setAttribute("android:textColor", "@color/custom_task_label_text")
                    }

                    val textViews = doc.getElementsByTagName("TextView")
                    for (i in 0 until textViews.length) {
                        val tv = textViews.item(i) as? Element ?: continue
                        if (tv.getAttribute("android:id") == "@id/loadingTime") {
                            tv.setAttribute("android:textColor", "@color/custom_task_value_text")
                        }
                    }
                }
            }
        }

        val listItemFile = get("res/layout/listview_item.xml")
        if (listItemFile.exists()) {
            document("res/layout/listview_item.xml").use { doc ->
                val itemTextIds = setOf("@id/custName", "@id/srType", "@id/custAddr")
                val textViews = doc.getElementsByTagName("TextView")
                for (i in 0 until textViews.length) {
                    val tv = textViews.item(i) as? Element ?: continue
                    if (tv.getAttribute("android:id") in itemTextIds) {
                        tv.setAttribute("android:textColor", "@color/custom_task_value_text")
                    }
                }
            }
        }

        val nightListStyleFile = get("res/drawable-night/listview_style.xml")
        if (!nightListStyleFile.exists()) {
            nightListStyleFile.parentFile?.mkdirs()
            nightListStyleFile.writeText(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <shape xmlns:android="http://schemas.android.com/apk/res/android">
                    <solid android:color="#ff252528" />
                    <corners android:radius="2.0dip" />
                    <padding
                        android:left="5.0dip"
                        android:right="5.0dip" />
                </shape>
                """.trimIndent(),
            )
        }

        // =================================================================
        // 步驟 5：修改全局主題底色（明亮淺灰／暗黑深灰）
        // =================================================================
        fun Element.upsertStyleItem(doc: Document, name: String, value: String) {
            val items = getElementsByTagName("item")
            for (j in 0 until items.length) {
                val item = items.item(j) as? Element ?: continue
                if (item.getAttribute("name") == name) {
                    item.textContent = value
                    return
                }
            }
            val newItem = doc.createElement("item").apply {
                setAttribute("name", name)
                textContent = value
            }
            appendChild(newItem)
        }

        val stylesFile = get("res/values/styles.xml")
        if (stylesFile.exists()) {
            document("res/values/styles.xml").use { doc ->
                val styles = doc.getElementsByTagName("style")
                for (i in 0 until styles.length) {
                    val style = styles.item(i) as? Element ?: continue
                    val name = style.getAttribute("name")
                    val parent = style.getAttribute("parent")
                    if (parent.contains("DayNight") || parent.contains("Theme.") || name.contains("Theme")) {
                        style.upsertStyleItem(doc, "android:windowBackground", "@color/custom_app_background")
                        style.upsertStyleItem(doc, "android:colorBackground", "@color/custom_app_background")
                    }
                }
            }
        }

        // =================================================================
        // 步驟 6：覆蓋自訂 App 名稱（若使用者有填寫）
        // =================================================================
        val userAppName = customAppName?.trim().orEmpty()
        if (userAppName.isNotEmpty()) {
            val targetNameKeys = setOf("app_name", "title_activity_activity_login")

            resDir.listFiles()
                ?.filter { it.isDirectory && (it.name == "values" || it.name.startsWith("values-")) }
                ?.forEach { dir ->
                    dir.listFiles()
                        ?.filter { f -> f.isFile && f.name.startsWith("strings") && f.name.endsWith(".xml") }
                        ?.forEach { stringsFile ->
                            document("res/${dir.name}/${stringsFile.name}").use { doc ->
                                val stringNodes = doc.getElementsByTagName("string")
                                for (i in 0 until stringNodes.length) {
                                    val item = stringNodes.item(i) as? Element ?: continue
                                    if (item.getAttribute("name") in targetNameKeys) {
                                        item.textContent = userAppName
                                    }
                                }
                            }
                        }
                }

            val manifestFile = get("AndroidManifest.xml")
            if (manifestFile.exists()) {
                document("AndroidManifest.xml").use { doc ->
                    val appNode = doc.getElementsByTagName("application").item(0) as? Element
                    if (appNode != null && appNode.hasAttribute("android:label")) {
                        val currentLabel = appNode.getAttribute("android:label")
                        if (!currentLabel.startsWith("@string/")) {
                            appNode.setAttribute("android:label", userAppName)
                        }
                    }
                }
            }
        }
    }
}
