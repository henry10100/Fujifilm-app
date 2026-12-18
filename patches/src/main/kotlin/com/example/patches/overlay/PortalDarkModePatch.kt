package com.example.patches.overlay

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.io.File

@Suppress("unused")
val portalDarkModePatch = resourcePatch(
    name = "Portal Dark Mode & Autofill",
    description = "為台灣富士軟片資訊 App 加上深淺色模式與密碼管理器自動填入支援",
) {
    compatibleWith(
        Compatibility(
            name = "台灣富士軟片資訊",
            packageName = "com.xerox.mobility.portal",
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
                <color name="white">#ff1e1e1e</color>
                <color name="black">#ffe6e6e6</color>
                <color name="charcoal_gray">#ffd0d0d0</color>
                <color name="oxford_gray">#ffd0d0d0</color>
                <color name="dark_gray">#ffb0b0b0</color>
                <color name="light_gray">#ffb0b0b0</color>
                <color name="pale_gray">#ff999999</color>
                <color name="light_light_gray">#ff444444</color>
                <color name="line_gray">#ff333333</color>
                <color name="silver">#ff333333</color>
                <color name="background_material_light">#ff121212</color>
            </resources>
            """.trimIndent()
        )

        // 2. 建立深色模式登入頁背景 (res/drawable-night/login_bg.xml)
        val nightLoginBgFile: File = get("res/drawable-night/login_bg.xml")
        nightLoginBgFile.parentFile?.mkdirs()
        nightLoginBgFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <shape xmlns:android="http://schemas.android.com/apk/res/android">
                <solid android:color="#ff121212" />
            </shape>
            """.trimIndent()
        )

        // 3. 修正 res/values/styles.xml，將 AppBaseTheme 改為 DayNight
        document("res/values/styles.xml").use { doc ->
            val styles = doc.getElementsByTagName("style")
            for (i in 0 until styles.length) {
                val style = styles.item(i) as Element
                if (style.getAttribute("name") == "AppBaseTheme") {
                    style.setAttribute("parent", "@style/Theme.AppCompat.DayNight.DarkActionBar")
                }
            }
        }

        // 4. 修正 res/layout/activity_main.xml（密碼管理器 Autofill + 深色模式適配）
        document("res/layout/activity_main.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    "@id/iv_logo" -> {
                        // 淺色維持黑字、深色隨 @color/black 自動變淺灰白字
                        el.setAttribute("android:tint", "@color/black")
                    }
                    "@id/edittext_account" -> {
                        el.setAttribute("android:autofillHints", "username")
                        el.setAttribute("android:importantForAutofill", "yes")
                        el.setAttribute("android:textColorHint", "@color/light_gray")
                    }
                    "@id/edittext_password" -> {
                        el.setAttribute("android:autofillHints", "password")
                        el.setAttribute("android:importantForAutofill", "yes")
                        el.setAttribute("android:textColorHint", "@color/light_gray")
                    }
                    "@id/button_login" -> {
                        el.setAttribute("android:textColor", "@android:color/white")
                    }
                }
            }
        }

        // 5. 保護 main_page.xml 內藍色標題列、個人背景與刪除按鈕上的白色文字
        document("res/layout/main_page.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.getAttribute("android:textColor") == "@color/white") {
                    el.setAttribute("android:textColor", "@android:color/white")
                }
            }
        }

        // 6. 保護 item_app_list.xml 內按鈕上的白色文字
        document("res/layout/item_app_list.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.getAttribute("android:id") == "@id/status_button") {
                    el.setAttribute("android:textColor", "@android:color/white")
                }
            }
        }
    }
}
