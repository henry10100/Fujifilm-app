package com.example.patches.bytecode

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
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

        val returnIndex = getViewMethod.implementation!!.instructions.indexOfLast {
            it.opcode == Opcode.RETURN_OBJECT
        }
        val viewReg = (getViewMethod.getInstruction(returnIndex) as OneRegisterInstruction).registerA

        // 直接複用原本已經使用完畢的區域暫存器 v0, v1, v2, v3，絕不覆蓋 p0~p3 (v7~v10)
        getViewMethod.addInstructionsWithLabels(
            returnIndex,
            """
            # 1. 檢查系統目前是否為深色模式 (UI_MODE_NIGHT_YES = 0x20)
            invoke-virtual {v$viewReg}, Landroid/view/View;->getContext()Landroid/content/Context;
            move-result-object v0
            invoke-virtual {v0}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
            move-result-object v0
            invoke-virtual {v0}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
            move-result-object v0
            iget v0, v0, Landroid/content/res/Configuration;->uiMode:I
            and-int/lit8 v0, v0, 0x30
            const/16 v1, 0x20
            if-ne v0, v1, :skip_dark_theme

            # 2. 取得 view.getTag() (即 ViewHolder)
            invoke-virtual {v$viewReg}, Landroid/view/View;->getTag()Ljava/lang/Object;
            move-result-object v0
            if-eqz v0, :skip_dark_theme
            check-cast v0, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;

            # 3. 判斷是否為一般工單列 (srType != "--")
            iget-object v1, v0, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->srType:Landroid/widget/TextView;
            if-eqz v1, :skip_dark_theme
            invoke-virtual {v1}, Landroid/widget/TextView;->getText()Ljava/lang/CharSequence;
            move-result-object v2
            if-eqz v2, :skip_dark_theme
            invoke-interface {v2}, Ljava/lang/CharSequence;->toString()Ljava/lang/String;
            move-result-object v2
            const-string v3, "--"
            invoke-virtual {v2, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v2
            if-nez v2, :skip_dark_theme

            # 4. 將整列背景從寫死的淺灰 (#FFF0F0F0) 改為深灰卡片底色 (#FF252528)
            const v2, -0xdad9d8
            invoke-virtual {v$viewReg, v2}, Landroid/view/View;->setBackgroundColor(I)V

            # 5. 讀取目前文字顏色並依狀態提亮
            invoke-virtual {v1}, Landroid/widget/TextView;->getCurrentTextColor()I
            move-result v2

            # 若原本是低對比深藍 (-0xffaf4d / #FF0050B3) -> 改為高對比亮天藍 (-0x9b4a0a / #FF64B5F6)
            const v3, -0xffaf4d
            if-ne v2, v3, :check_closed_color
            const v2, -0x9b4a0a
            goto :apply_text_color

            :check_closed_color
            # 若原本是結案暗灰 (-0x7f7f80 / #FF808080) -> 改為較亮銀灰 (-0x5f5f5b / #FFA0A0A5)
            const v3, -0x7f7f80
            if-ne v2, v3, :skip_dark_theme
            const v2, -0x5f5f5b

            :apply_text_color
            iget-object v3, v0, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->custName:Landroid/widget/TextView;
            if-eqz v3, :skip_dark_theme
            invoke-virtual {v3, v2}, Landroid/widget/TextView;->setTextColor(I)V
            iget-object v3, v0, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->custAddr:Landroid/widget/TextView;
            if-eqz v3, :skip_dark_theme
            invoke-virtual {v3, v2}, Landroid/widget/TextView;->setTextColor(I)V
            invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

            :skip_dark_theme
            nop
            """.trimIndent(),
        )
    }
}
