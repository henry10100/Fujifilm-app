package com.example.patches.machinecard

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.io.File

val machineCardDarkModePatch = resourcePatch(
    name = "Support Dark Mode",
    description = "為保養卡 App 加上深淺色模式支援",
) {
    compatibleWith(
        Compatibility(
            name = "台灣富士軟片資訊保養卡",
            packageName = "com.fujifilm.machineCard",
        )
    )

    execute {
        // 1. 建立 res/values-night/colors.xml
        val nightColorsFile: File = get("res/values-night/colors.xml")
        nightColorsFile.parentFile?.mkdirs()
        nightColorsFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <color name="white_f5f5f5">#ff121212</color>
                <color name="white_fafafa">#ff181818</color>
                <color name="white">#ff1e1e1e</color>
                <color name="black">#ffe6e6e6</color>
                <color name="black_66000000">#99ffffff</color>
                <color name="black_99000000">#ccffffff</color>
                <color name="gray_565656">#ffb0b0b0</color>
                <color name="gray_aaaaaa">#ff888888</color>
                <color name="gray_dddddd">#ff333333</color>
            </resources>
            """.trimIndent()
        )

        // 2. 修正 res/values/styles.xml
        document("res/values/styles.xml").use { doc ->
            val styles = doc.getElementsByTagName("style")
            for (i in 0 until styles.length) {
                val style = styles.item(i) as Element
                val styleName = style.getAttribute("name")

                when {
                    // 將寫死的 @android:color/black 改為 @color/black，才能跟著 values-night 切換
                    styleName.startsWith("black_") -> {
                        val items = style.getElementsByTagName("item")
                        for (j in 0 until items.length) {
                            val item = items.item(j) as Element
                            if (item.getAttribute("name") == "android:textColor" &&
                                item.textContent == "@android:color/black"
                            ) {
                                item.textContent = "@color/black"
                            }
                        }
                    }

                    // 修正主主題：固定白字與黑色狀態列，避免狀態列變淺灰導致白字看不見
                    styleName == "Theme.MachineCard" -> {
                        val items = style.getElementsByTagName("item")
                        for (j in 0 until items.length) {
                            val item = items.item(j) as Element
                            when (item.getAttribute("name")) {
                                "colorOnPrimary" -> item.textContent = "@android:color/white"
                                "colorPrimaryVariant" -> item.textContent = "@android:color/black"
                            }
                        }
                    }

                    // 讓彈窗與底部選單也支援深淺色
                    styleName == "DialogCustom" -> {
                        style.setAttribute("parent", "@style/Theme.AppCompat.DayNight.Dialog.Alert")
                    }
                    styleName == "AppBottomSheetDialogTheme" -> {
                        style.setAttribute("parent", "@style/Theme.MaterialComponents.DayNight.BottomSheetDialog")
                    }
                }
            }
        }

        // 3. 修正 fragment_sign.xml 中不應反轉的元件與圖示
        document("res/layout/fragment_sign.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    "@id/ibtn_deleteSign" -> el.setAttribute("android:tint", "@android:color/white")
                    "@id/iv_sign" -> el.setAttribute("android:background", "@android:color/white")
                    "@id/iv_customerSign" -> el.setAttribute("android:tint", "@color/black")
                }
            }
        }

        // 4. 讓「線上簽名」畫布與簽名框維持純白底（避免黑色簽名筆跡看不見）
        // 4-1. 若簽名框使用共用的圓角框 Drawable，將其底色改為固定純白
        val signBorderDrawable = get("res/drawable/bg_border_gray_dddddd_radius_4.xml")
        if (signBorderDrawable.exists()) {
            val content = signBorderDrawable.readText()
            if (content.contains("@color/white")) {
                signBorderDrawable.writeText(
                    content.replace("@color/white", "@android:color/white")
                )
            }
        }

        // 4-2. 處理 activity_sign.xml 裡的簽名區域（若元件底色直接寫 @color/white 或為簽名畫布）
        val activitySignFile = get("res/layout/activity_sign.xml")
        if (activitySignFile.exists()) {
            document("res/layout/activity_sign.xml").use { doc ->
                val nodes = doc.getElementsByTagName("*")
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    val id = el.getAttribute("android:id")
                    val bg = el.getAttribute("android:background")
                    val tag = el.tagName

                    val isSignArea = id.contains("sign", ignoreCase = true) ||
                        tag.contains("sign", ignoreCase = true) ||
                        tag.contains("paint", ignoreCase = true)

                    if (isSignArea && bg == "@color/white") {
                        el.setAttribute("android:background", "@android:color/white")
                    }
                }
            }
        }

        // 5. 自動掃描所有 layout XML，替帶有 ic_ 圖示的 TextView 加上 drawableTint（支援 PNG 圖示）
        val layoutDir = get("res/layout")
        if (layoutDir.exists() && layoutDir.isDirectory) {
            layoutDir.listFiles { file ->
                file.isFile && file.name.endsWith(".xml")
            }?.forEach { layoutFile ->
                document("res/layout/${layoutFile.name}").use { doc ->
                    var modified = false
                    val textViews = doc.getElementsByTagName("TextView")
                    for (i in 0 until textViews.length) {
                        val tv = textViews.item(i) as? Element ?: continue
                        val startIcon = tv.getAttribute("app:drawableStartCompat")
                            .ifEmpty { tv.getAttribute("android:drawableStart") }
                            .ifEmpty { tv.getAttribute("android:drawableLeft") }

                        if (startIcon.startsWith("@drawable/ic_") &&
                            !tv.hasAttribute("app:drawableTint") &&
                            !tv.hasAttribute("android:drawableTint")
                        ) {
                            tv.setAttribute("app:drawableTint", "@color/black")
                            modified = true
                        }
                    }

                    // 確保根節點有宣告 xmlns:app，避免編譯報錯
                    if (modified && !doc.documentElement.hasAttribute("xmlns:app")) {
                        doc.documentElement.setAttribute(
                            "xmlns:app",
                            "http://schemas.android.com/apk/res-auto"
                        )
                    }
                }
            }
        }
    }
}
