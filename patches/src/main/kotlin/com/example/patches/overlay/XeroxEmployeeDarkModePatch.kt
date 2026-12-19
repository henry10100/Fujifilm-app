package com.example.patches.xeroxemployee

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.io.File

val xeroxEmployeeDarkModePatch = resourcePatch(
    name = "Support Dark Mode",
    description = "為員工資料查詢 App 加上深淺色模式支援",
) {
    compatibleWith(
        Compatibility(
            name = "員工資料查詢",
            packageName = "com.xerox.mobility.employee",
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
                <!-- 主文字（原 #ff000000） -->
                <color name="black">#ffe6e6e6</color>
                <!-- 次要與輔助文字 -->
                <color name="gray">#ffd4d4d4</color>
                <color name="oxford_gray">#ffd0d0d0</color>
                <color name="charcoal_gray">#ffc8c8c8</color>
                <color name="black_gray">#ffbdbdbd</color>
                <color name="light_gray">#ffb0b0b0</color>
                <color name="dark_gray">#ffa8a8a8</color>
                <!-- 單位名稱 -->
                <color name="pale_gray">#ffc2c2c2</color>
                <color name="white_gray">#ff9e9e9e</color>

                <!-- 分隔線與淡底色 -->
                <color name="line_gray">#ff424242</color>
                <color name="light_light_gray">#ff333333</color>
                <color name="silver">#ff2c2c2c</color>

                <!-- 強調色 -->
                <color name="light_blue">#ff29b6f6</color>
                <color name="peach">#ffff5c93</color>
            </resources>
            """.trimIndent()
        )

        // 2. 建立 res/values-night/styles.xml（深色模式切換為 Theme.Holo）
        val nightStylesFile: File = get("res/values-night/styles.xml")
        nightStylesFile.parentFile?.mkdirs()
        nightStylesFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <style name="AppBaseTheme" parent="@android:style/Theme.Holo" />
                <style name="AppTheme" parent="@style/AppBaseTheme" />
            </resources>
            """.trimIndent()
        )

        // 3. 建立深色模式專用的右邊箭頭圖示（res/drawable-night/icon_next.xml）
        //    深色模式自動顯示亮灰色箭頭，淺色模式維持原本的 icon_next 圖片
        val nightArrowFile: File = get("res/drawable-night/icon_next.xml")
        nightArrowFile.parentFile?.mkdirs()
        nightArrowFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="24dp"
                android:height="24dp"
                android:viewportWidth="24"
                android:viewportHeight="24">
                <path
                    android:fillColor="#ffd0d0d0"
                    android:pathData="M8.59,16.59L13.17,12L8.59,7.41L10,6l6,6l-6,6L8.59,16.59z" />
            </vector>
            """.trimIndent()
        )

        // 4. 用 Morphe 的 document() API 修改 res/layout/activity_main.xml：
        //    將白底搜尋框 @id/edit_search 的文字顏色鎖定為深灰 #ff333333
        document("res/layout/activity_main.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.getAttribute("android:id") == "@id/edit_search") {
                    el.setAttribute("android:textColor", "#ff333333")
                    el.setAttribute("android:textColorHint", "#ff787878")
                }
            }
        }
    }
}
