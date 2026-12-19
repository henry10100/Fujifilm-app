package com.example.patches.xeroxemployee

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.io.File

val xeroxEmployeeDarkModePatch = resourcePatch(
    name = "Support Dark Mode",
    description = "為員工資料查詢 App 加上深淺色模式支援與大頭貼深色邊框",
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
                <color name="light_gray">#ffa8a8a8</color>
                <color name="dark_gray">#ff9e9e9e</color>
                <color name="pale_gray">#ff888888</color>
                <color name="white_gray">#ff757575</color>

                <!-- 分隔線與淡底色 -->
                <color name="line_gray">#ff424242</color>
                <color name="light_light_gray">#ff333333</color>
                <color name="silver">#ff2c2c2c</color>

                <!-- 主背景（改用深灰避免暗底大頭貼融入背景） -->
                <color name="white">#ff181818</color>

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

        // 3. 建立大頭貼圓形邊框 Drawable（淺色透明、深色顯示 1dp 淡白框）
        val dayBorderFile: File = get("res/drawable/bg_avatar_border.xml")
        dayBorderFile.parentFile?.mkdirs()
        dayBorderFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <shape xmlns:android="http://schemas.android.com/apk/res/android"
                android:shape="oval">
                <solid android:color="@android:color/transparent" />
            </shape>
            """.trimIndent()
        )

        val nightBorderFile: File = get("res/drawable-night/bg_avatar_border.xml")
        nightBorderFile.parentFile?.mkdirs()
        nightBorderFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <shape xmlns:android="http://schemas.android.com/apk/res/android"
                android:shape="oval">
                <solid android:color="@android:color/transparent" />
                <stroke
                    android:width="1dp"
                    android:color="#40ffffff" />
            </shape>
            """.trimIndent()
        )

        // 4. 自動掃描 res/layout/*.xml：
        //    - 為 @id/comment_from_image 加上深色模式大頭貼細框
        //    - 將 @id/title_text 鎖定為純白，避免深色模式下標題列文字變暗
        val layoutDir = get("res/layout")
        layoutDir.listFiles { file -> file.isFile && file.extension == "xml" }?.forEach { file ->
            val content = file.readText()
            if (!content.contains("comment_from_image") && !content.contains("title_text")) {
                return@forEach
            }

            document("res/layout/${file.name}").use { doc ->
                val nodes = doc.getElementsByTagName("*")
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    when (el.getAttribute("android:id")) {
                        "@id/comment_from_image" -> {
                            el.setAttribute("android:background", "@drawable/bg_avatar_border")
                            el.setAttribute("android:padding", "1.0dip")
                        }
                        "@id/title_text" -> {
                            if (el.getAttribute("android:textColor") == "@color/white") {
                                el.setAttribute("android:textColor", "@android:color/white")
                            }
                        }
                    }
                }
            }
        }
    }
}
