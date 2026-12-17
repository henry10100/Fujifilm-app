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

        // 3. 修正 fragment_sign.xml 中不應反轉的元件與標題圖示著色
        document("res/layout/fragment_sign.xml").use { doc ->
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                when (el.getAttribute("android:id")) {
                    // 刪除簽名圖示維持純白
                    "@id/ibtn_deleteSign" -> {
                        el.setAttribute("android:tint", "@android:color/white")
                    }
                    // 簽名區維持純白底，避免黑色簽名筆跡看不見
                    "@id/iv_sign" -> {
                        el.setAttribute("android:background", "@android:color/white")
                    }
                    // 客戶簽名旁的筆圖示，確保深色模式自動變亮（兼容 PNG 與 XML）
                    "@id/iv_customerSign" -> {
                        el.setAttribute("android:tint", "@color/black")
                    }
                    // 各區塊標題左側圖示，確保深色模式自動變亮
                    "@id/tv_basicInfoTitle",
                    "@id/tv_meterInfoTitle",
                    "@id/tv_taskInfoTitle",
                    "@id/tv_otherTaskTitle" -> {
                        el.setAttribute("app:drawableTint", "@color/black")
                    }
                }
            }
        }

        // 4. 自動掃描 res/drawable/ 下的 ic_*.xml 向量圖示，將寫死的純黑改為 @color/black
        val drawableDir = get("res/drawable")
        if (drawableDir.exists() && drawableDir.isDirectory) {
            drawableDir.listFiles { file ->
                file.isFile && file.name.startsWith("ic_") && file.name.endsWith(".xml")
            }?.forEach { iconFile ->
                val content = iconFile.readText()
                if (content.contains("#ff000000", ignoreCase = true) ||
                    content.contains("#000000", ignoreCase = true)
                ) {
                    val updated = content
                        .replace("\"#ff000000\"", "\"@color/black\"", ignoreCase = true)
                        .replace("\"#000000\"", "\"@color/black\"", ignoreCase = true)
                    iconFile.writeText(updated)
                }
            }
        }
    }
}
