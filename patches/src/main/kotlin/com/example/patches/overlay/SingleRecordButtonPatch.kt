package com.example.patches.overlay

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

private const val TARGET_PACKAGE_NAME = "com.xerox.service"

@Suppress("unused")
val singleRecordButtonPatch = resourcePatch(
    name = "Show Single Record Button",
    description = "在行程管理頁面上方顯示「單筆」按鈕（方便在無行程時進入詳細頁面除錯）",
    default = false,
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    dependsOn(customResourceOverlayPatch)

    execute {
        listOf("res/layout/tab2.xml", "res/layout/main.xml").forEach { layoutPath ->
            val layoutFile = get(layoutPath)
            if (!layoutFile.exists()) return@forEach

            document(layoutPath).use { doc ->
                val radioButtons = doc.getElementsByTagName("RadioButton")
                for (i in 0 until radioButtons.length) {
                    val rb = radioButtons.item(i) as? Element ?: continue
                    if (rb.getAttribute("android:id") == "@id/record") {
                        rb.setAttribute("android:visibility", "visible")
                        rb.setAttribute("android:button", "@null")
                        rb.setAttribute("android:text", "單筆")
                        rb.setAttribute("android:textSize", "16.0sp")
                        rb.setAttribute("android:textColor", "@color/custom_task_value_text")
                        rb.setAttribute("android:background", "@drawable/textview_style")
                        rb.setAttribute("android:gravity", "center")
                        rb.setAttribute("android:minHeight", "0.0dip")
                        rb.setAttribute("android:layout_height", "34.0dip")
                        rb.setAttribute("android:paddingLeft", "14.0dip")
                        rb.setAttribute("android:paddingRight", "14.0dip")
                        rb.setAttribute("android:paddingTop", "0.0dip")
                        rb.setAttribute("android:paddingBottom", "0.0dip")
                        rb.setAttribute("android:layout_marginLeft", "8.0dip")
                        rb.setAttribute("android:layout_marginTop", "4.0dip")
                        rb.setAttribute("android:layout_marginBottom", "4.0dip")
                    }
                }
            }
        }
    }
}
