package com.example.patches.bytecode

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.example.patches.overlay.customResourceOverlayPatch

private const val TARGET_PACKAGE_NAME = "com.xerox.service"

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
        val adapterClass = classes.find {
            it.type == "Lcom/xerox/service/ui/home/TaskFragment\$ListAdapter;"
        } ?: error("找不到 TaskFragment\$ListAdapter 類別")

        val getViewMethod = adapterClass.methods.find {
            it.name == "getView" &&
                it.parameterTypes == listOf("I", "Landroid/view/View;", "Landroid/view/ViewGroup;")
        } ?: error("找不到 ListAdapter.getView 方法")

        val implementation = getViewMethod.implementation
            ?: error("getView 方法沒有指令實作")

        val returnIndex = implementation.instructions.indexOfLast {
            it.opcode == Opcode.RETURN_OBJECT
        }
        val viewReg = (getViewMethod.getInstruction(returnIndex) as OneRegisterInstruction).registerA

        // 原始 getView 宣告了 .locals 7，加上 4 個參數 (p0~p3) 共 11 個暫存器
        // 將暫存器總數擴充到 15 個，安全使用 v7, v8, v9, v10 不會蓋掉原有變數
        val currentRegisterCount = implementation.registerCount
        val neededRegisters = maxOf(currentRegisterCount, 15)
        if (neededRegisters > currentRegisterCount) {
            val field = implementation.javaClass.getDeclaredField("registerCount").apply {
                isAccessible = true
            }
            field.setInt(implementation, neededRegisters)
        }

        // 在 return-object 之前注入深色模式判斷與動態上色邏輯
        getViewMethod.addInstructionsWithLabels(
            returnIndex,
            """
            # 1. 檢查系統目前是否為深色模式 (UI_MODE_NIGHT_YES = 0x20)
            invoke-virtual {v$viewReg}, Landroid/view/View;->getContext()Landroid/content/Context;
            move-result-object v7
            invoke-virtual {v7}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
            move-result-object v7
            invoke-virtual {v7}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
            move-result-object v7
            iget v7, v7, Landroid/content/res/Configuration;->uiMode:I
            and-int/lit8 v7, v7, 0x30
            const/16 v8, 0x20
            if-ne v7, v8, :skip_dark_theme

            # 2. 取得 view.getTag() (即 ViewHolder)
            invoke-virtual {v$viewReg}, Landroid/view/View;->getTag()Ljava/lang/Object;
            move-result-object v7
            if-eqz v7, :skip_dark_theme
            check-cast v7, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;

            # 3. 判斷是否為一般工單列 (srType != "--")
            iget-object v8, v7, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->srType:Landroid/widget/TextView;
            invoke-virtual {v8}, Landroid/widget/TextView;->getText()Ljava/lang/CharSequence;
            move-result-object v9
            invoke-interface {v9}, Ljava/lang/CharSequence;->toString()Ljava/lang/String;
            move-result-object v9
            const-string v10, "--"
            invoke-virtual {v9, v10}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v9
            if-nez v9, :skip_dark_theme

            # 4. 將整列背景從寫死的淺灰 (#FFF0F0F0) 改為深灰卡片底色 (#FF252528)
            const v9, -0xdad9d8
            invoke-virtual {v$viewReg, v9}, Landroid/view/View;->setBackgroundColor(I)V

            # 5. 讀取目前文字顏色並依狀態提亮
            invoke-virtual {v8}, Landroid/widget/TextView;->getCurrentTextColor()I
            move-result v9

            # 若原本是低對比深藍 (-0xffaf4d / #FF0050B3) -> 改為高對比亮天藍 (-0x9b4a0a / #FF64B5F6)
            const v10, -0xffaf4d
            if-ne v9, v10, :check_closed_color
            const v9, -0x9b4a0a
            goto :apply_text_color

            :check_closed_color
            # 若原本是結案暗灰 (-0x7f7f80 / #FF808080) -> 改為較亮銀灰 (-0x5f5f5b / #FFA0A0A5)
            const v10, -0x7f7f80
            if-ne v9, v10, :skip_dark_theme
            const v9, -0x5f5f5b

            :apply_text_color
            iget-object v10, v7, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->custName:Landroid/widget/TextView;
            invoke-virtual {v10, v9}, Landroid/widget/TextView;->setTextColor(I)V
            iget-object v10, v7, Lcom/xerox/service/ui/home/TaskFragment${'$'}ListAdapter${'$'}ViewHolder;->custAddr:Landroid/widget/TextView;
            invoke-virtual {v10, v9}, Landroid/widget/TextView;->setTextColor(I)V
            invoke-virtual {v8, v9}, Landroid/widget/TextView;->setTextColor(I)V

            :skip_dark_theme
            nop
            """.trimIndent(),
        )
    }
}
