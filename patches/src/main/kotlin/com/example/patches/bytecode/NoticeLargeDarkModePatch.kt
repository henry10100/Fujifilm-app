package com.example.patches.bytecode

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.example.patches.overlay.customResourceOverlayPatch

private const val TARGET_PACKAGE_NAME = "com.xerox.service"

private val noticeLargeGetViewFingerprint = fingerprint {
    returns("Landroid/view/View;")
    parameters("I", "Landroid/view/View;", "Landroid/view/ViewGroup;")
    strings("MESSAGE_TYPE", "FXTW_SR", "GCM_MESSAGE")
    custom { method, classDef ->
        classDef.type == "Lcom/xerox/service/ui/notifications/NoticeLargeFragment\$ListAdapter;" &&
            method.name == "getView"
    }
}

@Suppress("unused")
val noticeLargeDarkModePatch = bytecodePatch(
    name = "Notice Large Dark Mode",
    description = "修正大型零件通知列表 (NoticeLargeFragment\$ListAdapter) 的深／淺色背景與高對比文字配色",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    dependsOn(customResourceOverlayPatch)

    execute {
        val getViewMethod = noticeLargeGetViewFingerprint.method
        val implementation = getViewMethod.implementation!!

        // 原始色碼常數 -> Pair(明亮模式色碼, 暗黑模式色碼)
        val colorPairs = mapOf(
            -0xddddde to (-0x1 to -0xdad9d8),       // 卡片底色：純白 (#FFFFFFFF) / 深灰 (#FF252528)
            -0x111112 to (-0xe3e3e2 to -0x1),       // 一般通知字色：深炭黑 (#FF1C1C1E) / 純白 (#FFFFFFFF)
            -0xcb3004 to (-0xff9934 to -0x9b4a0a),  // FXTW_SR 字色：深藍 (#FF0066CC) / 亮天藍 (#FF64B5F6)
        )

        // 由後往前替換 3 處寫死的色碼常數，改用 Resources.getSystem() 讀取全局深淺色狀態
        val targets = implementation.instructions.mapIndexedNotNull { index, inst ->
            if (inst.opcode == Opcode.CONST &&
                inst is WideLiteralInstruction &&
                inst is OneRegisterInstruction
            ) {
                val literal = inst.wideLiteral.toInt()
                val pair = colorPairs[literal]
                if (pair != null) Triple(index, inst.registerA, pair) else null
            } else {
                null
            }
        }.sortedByDescending { it.first }

        require(targets.isNotEmpty()) {
            "在 NoticeLargeFragment\$ListAdapter.getView 中找不到預期的色碼常數"
        }

        targets.forEachIndexed { idx, (instIndex, targetReg, colors) ->
            val (lightColor, darkColor) = colors
            val tempReg = if (targetReg == 4) 5 else 2
            val labelSuffix = "notice_$idx"
            val beforeCount = implementation.instructions.size

            getViewMethod.addInstructionsWithLabels(
                instIndex,
                """
                invoke-static {}, Landroid/content/res/Resources;->getSystem()Landroid/content/res/Resources;
                move-result-object v$targetReg
                invoke-virtual {v$targetReg}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
                move-result-object v$targetReg
                iget v$targetReg, v$targetReg, Landroid/content/res/Configuration;->uiMode:I
                and-int/lit8 v$targetReg, v$targetReg, 0x30
                const/16 v$tempReg, 0x20
                if-ne v$targetReg, v$tempReg, :use_light_$labelSuffix
                const v$targetReg, $darkColor
                goto :done_$labelSuffix
                :use_light_$labelSuffix
                const v$targetReg, $lightColor
                :done_$labelSuffix
                nop
                """.trimIndent(),
            )

            val insertedCount = implementation.instructions.size - beforeCount
            getViewMethod.removeInstruction(instIndex + insertedCount)
        }

        // 在 return-object p2 前呼叫 setForceDarkAllowed(false)，防止 One UI 再次反轉整列卡片顏色
        val returnIndex = implementation.instructions.indexOfLast {
            it.opcode == Opcode.RETURN_OBJECT
        }
        getViewMethod.addInstructionsWithLabels(
            returnIndex,
            """
            sget v0, Landroid/os/Build${'$'}VERSION;->SDK_INT:I
            const/16 v1, 0x1d
            if-lt v0, v1, :skip_force_dark_off
            const/4 v0, 0x0
            invoke-virtual {p2, v0}, Landroid/view/View;->setForceDarkAllowed(Z)V
            :skip_force_dark_off
            nop
            """.trimIndent(),
        )
    }
}
