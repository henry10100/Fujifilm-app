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

        // 3. 自動掃描所有 res/layout* 資料夾內的 XML（包含 layout-hdpi、layout-xhdpi 等）：
        //    - 強制將 @id/title_text 及 @id/layout_title 內的所有 TextView 鎖定為純白
        val resDir = get("res")
        resDir.listFiles { dir -> dir.isDirectory && dir.name.startsWith("layout") }?.forEach { layoutDir ->
            layoutDir.listFiles { file -> file.isFile && file.extension == "xml" }?.forEach { file ->
                val content = file.readText()
                if (!content.contains("title_text") && !content.contains("layout_title")) {
                    return@forEach
                }

                document("res/${layoutDir.name}/${file.name}").use { doc ->
                    val nodes = doc.getElementsByTagName("*")
                    for (i in 0 until nodes.length) {
                        val el = nodes.item(i) as? Element ?: continue
                        val id = el.getAttribute("android:id")

                        when {
                            id.endsWith("/title_text") -> {
                                el.setAttribute("android:textColor", "@android:color/white")
                            }
                            id.endsWith("/layout_title") -> {
                                val textViews = el.getElementsByTagName("TextView")
                                for (j in 0 until textViews.length) {
                                    val tv = textViews.item(j) as? Element ?: continue
                                    tv.setAttribute("android:textColor", "@android:color/white")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
