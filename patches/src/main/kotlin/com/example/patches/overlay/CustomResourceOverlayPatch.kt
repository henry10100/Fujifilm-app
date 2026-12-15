package com.example.patches.overlay

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val RESOURCE_PREFIX = "custom-overlay/res"

@Suppress("unused")
val customResourceOverlayPatch = resourcePatch(
    name = "Custom Resource Overlay",
    description = "固定覆蓋指定的 drawable 圖示、task_detail.xml 與 colors.xml",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )


    execute {
        val targetFiles = listOf(
            // drawable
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

            // layout
            "layout/task_detail.xml",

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
    }
}
