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
        // 1. 在 res/values/colors.xml 補上次要按鈕專用色（淺色模式維持原色）
        document("res/values/colors.xml").use { doc ->
            val resources = doc.getElementsByTagName("resources").item(0) as Element
            val btnSecondaryBg = doc.createElement("color").apply {
                setAttribute("name", "btn_secondary_bg")
                textContent = "#fff5f5f5"
            }
            resources.appendChild(btnSecondaryBg)
        }

        // 2. 建立 res/values-night/colors.xml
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
                <color name="btn_secondary_bg">#ff383838</color>
            </resources>
            """.trimIndent()
        )

        // 3. 修正 res/values/styles.xml
        document("res/values/styles.xml").use { doc ->
            val styles = doc.getElementsByTagName("style")
            for (i in 0 until styles.length) {
                val style = styles.item(i) as Element
                val styleName = style.getAttribute("name")

                when {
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

                    styleName == "DialogCustom" -> {
                        style.setAttribute("parent", "@style/Theme.AppCompat.DayNight.Dialog.Alert")
                    }
                    styleName == "AppBottomSheetDialogTheme" -> {
                        style.setAttribute("parent", "@style/Theme.MaterialComponents.DayNight.BottomSheetDialog")
                    }
                }
            }
        }

        // 4. 修正 fragment_sign.xml（客戶簽名頁）
        document("res/layout/fragment_sign.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    "@id/ibtn_deleteSign" -> el.setAttribute("android:tint", "@android:color/white")
                    "@id/iv_sign" -> el.setAttribute("android:background", "@android:color/white")
                    "@id/iv_customerSign" -> el.setAttribute("android:tint", "@color/black")
                    "@id/tv_basicInfoTitle",
                    "@id/tv_meterInfoTitle",
                    "@id/tv_taskInfoTitle",
                    "@id/tv_otherTaskTitle" -> el.setAttribute("app:drawableTint", "@color/black")
                    "@id/btn_addOtherTask",
                    "@id/btn_addSign" -> el.setAttribute("app:backgroundTint", "@color/btn_secondary_bg")
                }
            }
        }

        // 5. 修正 activity_sign.xml（線上簽名頁）
        document("res/layout/activity_sign.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    "@id/cl_sign" -> {
                        el.setAttribute("android:background", "@android:color/white")
                        // 最大化簽名區域（原：左右 100dp、上 32dp、下 60dp）
                        el.setAttribute("android:layout_marginStart", "12.0dip")
                        el.setAttribute("android:layout_marginEnd", "12.0dip")
                        el.setAttribute("android:layout_marginTop", "8.0dip")
                        // 底部保留 44dp 給「清除簽名」按鈕，避免被遮擋
                        el.setAttribute("android:layout_marginBottom", "44.0dip")
                    }
                    "@id/iv_signClose" -> el.setAttribute("android:tint", "@color/black")
                    "@id/tv_signClear" -> el.setAttribute("app:drawableTint", "@color/black")
                }
            }
        }

        // 6. 修正 fragment_card_info.xml（保養卡資料輸入頁）
        document("res/layout/fragment_card_info.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    "@id/tv_cardInfoUserTitle",
                    "@id/tv_cardInfoNetworkSettingTitle",
                    "@id/tv_cardInfoAutoReadTypeTitle",
                    "@id/tv_cardInfoWorkStatusTitle" -> {
                        el.setAttribute("app:drawableTint", "@color/black")
                    }
                }
            }
        }

        // 7. 修正啟動頁 Logo（res/drawable/ic_logo.xml）
        //    保留富士紅 (e6002d)，其餘筆畫全部改為 @color/black 隨深淺色切換
        document("res/drawable/ic_logo.xml").use { doc ->
            val paths = doc.getElementsByTagName("path")
            for (i in 0 until paths.length) {
                val path = paths.item(i) as? Element ?: continue
                val fillColor = path.getAttribute("android:fillColor")
                if (fillColor.isNotEmpty() && !fillColor.contains("e6002d", ignoreCase = true)) {
                    path.setAttribute("android:fillColor", "@color/black")
                }
            }
        }

        // 8. 建立深淺模式切換圖示（淺色顯示月亮、深色顯示太陽）並加到主標題列右側
        val lightIconFile = get("res/drawable/ic_theme_toggle.xml")
        lightIconFile.parentFile?.mkdirs()
        lightIconFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="24dp"
                android:height="24dp"
                android:viewportWidth="24"
                android:viewportHeight="24">
                <path
                    android:fillColor="#ffffffff"
                    android:pathData="M12,3a9,9 0 1,0 9,9c0,-0.46 -0.04,-0.92 -0.1,-1.36a5.389,5.389 0 0,1 -4.4,2.26 5.403,5.403 0 0,1 -3.14,-9.8c-0.44,-0.06 -0.9,-0.1 -1.36,-0.1z" />
            </vector>
            """.trimIndent()
        )

        val darkIconFile = get("res/drawable-night/ic_theme_toggle.xml")
        darkIconFile.parentFile?.mkdirs()
        darkIconFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="24dp"
                android:height="24dp"
                android:viewportWidth="24"
                android:viewportHeight="24">
                <path
                    android:fillColor="#ffffffff"
                    android:pathData="M6.76,4.84l-1.8,-1.79 -1.41,1.41 1.79,1.79 1.42,-1.41zM4,10.5H1v2h3v-2zM13,0.55h-2V3.5h2V0.55zM20.45,4.46l-1.41,-1.41 -1.79,1.79 1.41,1.41 1.79,-1.79zM17.24,18.16l1.79,1.8 1.41,-1.41 -1.8,-1.79 -1.4,1.4zM20,10.5v2h3v-2h-3zM12,5.5c-3.31,0 -6,2.69 -6,6s2.69,6 6,6 6,-2.69 6,-6 -2.69,-6 -6,-6zM11,22.45h2V19.5h-2v2.95zM3.55,18.54l1.41,1.41 1.79,-1.8 -1.41,-1.41 -1.79,1.8z" />
            </vector>
            """.trimIndent()
        )

        document("res/layout/activity_main.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.getAttribute("android:id") == "@id/cl_mainTitleBar") {
                    val toggleBtn = doc.createElement("androidx.appcompat.widget.AppCompatImageView").apply {
                        setAttribute("android:tag", "theme_toggle")
                        setAttribute("android:padding", "16.0dip")
                        setAttribute("android:layout_width", "wrap_content")
                        setAttribute("android:layout_height", "wrap_content")
                        setAttribute("android:src", "@drawable/ic_theme_toggle")
                        setAttribute("app:layout_constraintBottom_toBottomOf", "parent")
                        setAttribute("app:layout_constraintEnd_toEndOf", "parent")
                        setAttribute("app:layout_constraintTop_toTopOf", "parent")
                    }
                    el.appendChild(toggleBtn)
                    break
                }
            }
        }
    }
}
