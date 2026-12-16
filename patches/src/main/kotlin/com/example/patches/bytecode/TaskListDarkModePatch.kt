package com.example.patches.bytecode

import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstructionsWithLabels
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.example.patches.overlay.customResourceOverlayPatch

private const val TARGET_PACKAGE_NAME = "com.xerox.service"

private val listAdapterGetViewFingerprint = fingerprint {
    returns("Landroid/view/View;")
    parameters("I", "Landroid/view/View;", "Landroid/view/ViewGroup;")
    strings("SR_TASK_NUM", "TASK_STATUS_TW", "SS_SR_CUST_NAME")
    custom { method, classDef ->
        classDef.type == "Lcom/xerox/service/ui/home/TaskFragment\$ListAdapter;" &&
            method.name == "getView"
    }
}

@Suppress("unused")
val taskListDarkModePatch = bytecodePatch(
    name = "Task List Dark Mode",
    description = "修正工單列表 (TaskFragment\$ListAdapter) 在深色模式下寫死淺灰底色與低對比深藍字的問題",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    dependsOn(customResourceOverlayPatch)

    execute {
        val getViewMethod = listAdapterGetViewFingerprint.method
        val instructions = getViewMethod.implementation!!.instructions

        // 找出這三個寫死色碼的 const 指令索引（由後往前替換，避免索引偏移）
        val colorReplacements = mapOf(
            -0xf0f10 to -0xdad9d8,   // 列表背景：淺灰 (#FFF0F0F0) -> 深灰 (#FF252528)
            -0x7f7f80 to -0x5f5f5b,  // 結案文字：中灰 (#FF808080) -> 亮銀灰 (#FFA0A0A5)
            -0xffaf4d to -0x9b4a0a,  // 一般文字：深藍 (#FF0050B3) -> 亮天藍 (#FF64B5F6)
        )

        val targetIndices = instructions.mapIndexedNotNull { index, inst ->
            if (inst.opcode == Opcode.CONST && inst is WideLiteralInstruction) {
                val literal = inst.wideLiteral.toInt()
                if (literal in colorReplacements) index to literal else null
            } else {
                null
            }
        }.sortedByDescending { it.first }

        require(targetIndices.isNotEmpty()) {
            "在 ListAdapter.getView 中找不到預期的色碼常數"
        }

        // 將每一處原本寫死亮色常數的指令，替換為「透過 this$0 (TaskFragment) 判斷深淺色並給出對應色碼」
        targetIndices.forEachIndexed { idx, (instIndex, lightColor) ->
            val darkColor = colorReplacements.getValue(lightColor)
            val labelSuffix = "color_$idx"

            // 原始指令都是 const v0, <色碼>，此時 v0 是剛要賦值的新暫存器，可直接覆蓋使用
            getViewMethod.replaceInstructionsWithLabels(
                instIndex,
                """
                iget-object v0, p0, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter;->this${'$'}0:Lcom/xerox/service/ui/home/TaskFragment;
                invoke-virtual {v0}, Landroidx/fragment/app/Fragment;->getResources()Landroid/content/res/Resources;
                move-result-object v0
                invoke-virtual {v0}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
                move-result-object v0
                iget v0, v0, Landroid/content/res/Configuration;->uiMode:I
                and-int/lit8 v0, v0, 0x30
                const/16 v3, 0x20
                if-ne v0, v3, :use_light_$labelSuffix
                const v0, $darkColor
                goto :done_$labelSuffix
                :use_light_$labelSuffix
                const v0, $lightColor
                :done_$labelSuffix
                nop
                """.trimIndent(),
            )
        }
    }
}
