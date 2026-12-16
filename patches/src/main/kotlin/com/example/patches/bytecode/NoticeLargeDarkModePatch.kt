package com.example.patches.bytecode

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.example.patches.overlay.customResourceOverlayPatch

private const val TARGET_PACKAGE_NAME = "com.xerox.service"

private val notificationsListAdapterGetViewFingerprint = fingerprint {
    returns("Landroid/view/View;")
    parameters("I", "Landroid/view/View;", "Landroid/view/ViewGroup;")
    strings("MESSAGE_TYPE", "FXTW_SR", "GCM_MESSAGE")
    custom { method, classDef ->
        classDef.type == "Lcom/xerox/service/ui/notifications/NotificationsFragment\$ListAdapter;" &&
            method.name == "getView"
    }
}

@Suppress("unused")
val noticeLargeDarkModePatch = bytecodePatch(
    name = "Notice Large Dark Mode",
    description = "修正大型零件通知列表 (NotificationsFragment\$ListAdapter) 在深／淺色模式下的文字對比度",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    dependsOn(customResourceOverlayPatch)

    execute {
        val getViewMethod = notificationsListAdapterGetViewFingerprint.method
        val implementation = getViewMethod.implementation!!

        // 原始色碼常數 -> Pair(明亮模式色碼, 暗黑模式色碼)
        val colorPairs = mapOf(
            -0xbfbfc0 to (-0xe3e3e2 to -0x1),       // 一般通知：深灰 (#FF404040) -> 深炭黑 (#FF1C1C1E) / 純白 (#FFFFFFFF)
            -0xcb3004 to (-0xff9934 to -0x9b4a0a),  // FXTW_SR 通知：亮青藍 (#FF34CFFC) -> 深藍 (#FF0066CC) / 亮天藍 (#FF64B5F6)
        )

        // 由後往前替換，避免前方插入指令造成索引偏移
        val targets = implementation.instructions.mapIndexedNotNull { index, inst ->
            if (inst.opcode == Opcode.CONST && inst is WideLiteralInstruction) {
                val literal = inst.wideLiteral.toInt()
                val pair = colorPairs[literal]
                if (pair != null) index to pair else null
            } else {
                null
            }
        }.sortedByDescending { it.first }

        require(targets.isNotEmpty()) {
            "在 NotificationsFragment\$ListAdapter.getView 中找不到預期的色碼常數"
        }

        targets.forEachIndexed { idx, (instIndex, colors) ->
            val (lightColor, darkColor) = colors
            val labelSuffix = "notif_$idx"
            val beforeCount = implementation.instructions.size

            // 原始兩處指令皆為 const v1, <色碼>，此時 v2 已使用完畢，安全復用 v1 與 v2
            getViewMethod.addInstructionsWithLabels(
                instIndex,
                """
                iget-object v1, p0, Lcom/xerox/service/ui/notifications/NotificationsFragment${'$'}ListAdapter;->this${'$'}0:Lcom/xerox/service/ui/notifications/NotificationsFragment;
                invoke-virtual {v1}, Landroidx/fragment/app/Fragment;->getResources()Landroid/content/res/Resources;
                move-result-object v1
                invoke-virtual {v1}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
                move-result-object v1
                iget v1, v1, Landroid/content/res/Configuration;->uiMode:I
                and-int/lit8 v1, v1, 0x30
                const/16 v2, 0x20
                if-ne v1, v2, :use_light_$labelSuffix
                const v1, $darkColor
                goto :done_$labelSuffix
                :use_light_$labelSuffix
                const v1, $lightColor
                :done_$labelSuffix
                nop
                """.trimIndent(),
            )

            val insertedCount = implementation.instructions.size - beforeCount
            getViewMethod.removeInstruction(instIndex + insertedCount)
        }
    }
}
