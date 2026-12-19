package com.example.patches.xeroxemployee

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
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
        // 1. 在 res/values/colors.xml 補上右邊箭頭的淺色模式染色（維持原灰色）
        val dayColorsFile: File = get("res/values/colors.xml")
        val dayColorsText = dayColorsFile.readText()
        if (!dayColorsText.contains("icon_next_tint")) {
            dayColorsFile.writeText(
                dayColorsText.replace(
                    "</resources>",
                    "    <color name=\"icon_next_tint\">#ff787878</color>\n</resources>"
                )
            )
        }

        // 2. 建立 res/values-night/colors.xml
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

                <!-- 右邊箭頭染色（深色模式改為純白以確保半透明圖示也清晰） -->
                <color name="icon_next_tint">#ffffffff</color>

                <!-- 分隔線與淡底色 -->
                <color name="line_gray">#ff424242</color>
                <color name="light_light_gray">#ff333333</color>
                <color name="silver">#ff2c2c2c</color>

                <!-- 主背景（改用深灰避免暗底大頭貼融入背景） -->
                <!-- <color name="white">#ff181818</color> -->

                <!-- 強調色 -->
                <color name="light_blue">#ff29b6f6</color>
                <color name="peach">#ffff5c93</color>
            </resources>
            """.trimIndent()
        )

        // 3. 建立 res/values-night/styles.xml（深色模式切換為 Theme.Holo）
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

        // 4. 掃描所有 res/layout*/*.xml：
        //    - 將 textColor="@color/white" 改為固定純白 #ffffffff
        //    - 將白底搜尋框 @id/edit_search 的文字顏色鎖定為深灰 #ff333333
        //    - 為 background="@drawable/icon_next" 補上 backgroundTint 與 backgroundTintMode="src_in"
        val textColorWhiteRegex = Regex("""(textColor\s*=\s*")@color/white(")""")
        val editSearchTagRegex = Regex("""<EditText\b[^>]*edit_search[^>]*>""")
        val textColorAttrRegex = Regex("""(textColor\s*=\s*")[^"]*(")""")
        val iconNextBgRegex = Regex("""(\b[a-zA-Z0-9_]+:)(background\s*=\s*"@drawable/icon_next")""")

        val resDir = get("res")
        resDir.listFiles { dir -> dir.isDirectory && dir.name.startsWith("layout") }?.forEach { layoutDir ->
            layoutDir.listFiles { file -> file.isFile && file.extension == "xml" }?.forEach { file ->
                val original = file.readText()
                var updated = textColorWhiteRegex.replace(original, "$1#ffffffff$2")

                // 鎖定搜尋框輸入字體為深色
                updated = editSearchTagRegex.replace(updated) { match ->
                    textColorAttrRegex.replace(match.value, "$1#ff333333$2")
                }

                // 強制以 src_in 模式對右邊箭頭染色
                if (!updated.contains("icon_next_tint")) {
                    updated = iconNextBgRegex.replace(
                        updated,
                        "$1$2 $1backgroundTint=\"@color/icon_next_tint\" $1backgroundTintMode=\"src_in\""
                    )
                }

                if (updated != original) {
                    file.writeText(updated)
                }
            }
        }
    }
}
