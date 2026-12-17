package com.example.patches.overlay

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val TASK_DETAIL_FRAGMENT = "Lcom/xerox/service/ui/home/TaskDetailFragment;"

@Suppress("unused")
val debugDebriefPatch = bytecodePatch(
    name = "Debug Debrief Entry",
    description = "除錯用：點擊「日報作業 (taskDebrief)」時無條件帶入假資料直接進入 DebriefActivity（含 fragment_labor）",
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        )
    )

    val enableDebugDebrief by booleanOption(
        key = "enableDebugDebrief",
        default = false,
        title = "啟用「日報作業」除錯入口",
        description = "開啟後，點擊任務詳情頁的「日報作業」按鈕將無條件使用假資料進入 DebriefActivity。正式使用時請關閉。",
    )

    execute {
        if (enableDebugDebrief != true) return@execute

        // 1. 確保無行程（masterVO == null）時，onCreateView 仍會初始化按鈕與點擊事件
        val fragmentClass = mutableClassDefBy(TASK_DETAIL_FRAGMENT)
        val onCreateViewMethod = fragmentClass.methods.firstOrNull { it.name == "onCreateView" }
            ?: throw PatchException("找不到 TaskDetailFragment.onCreateView")

        val onCreateInstructions = onCreateViewMethod.implementation?.instructions?.toList()
            ?: throw PatchException("無法讀取 onCreateView 指令")

        val returnIndex = onCreateInstructions.indexOfLast { it.opcode == Opcode.RETURN_OBJECT }
        if (returnIndex == -1) throw PatchException("找不到 onCreateView 的 return-object 指令")

        val returnReg = (onCreateInstructions[returnIndex] as OneRegisterInstruction).registerA

        onCreateViewMethod.addInstructions(
            returnIndex,
            """
            iget-object v$returnReg, p0, $TASK_DETAIL_FRAGMENT->taskDebrief:Landroid/widget/ImageView;
            if-nez v$returnReg, :cond_debug_debrief_ready
            invoke-direct {p0}, $TASK_DETAIL_FRAGMENT->findViews()V
            invoke-direct {p0}, $TASK_DETAIL_FRAGMENT->eventHandling()V
            :cond_debug_debrief_ready
            iget-object v$returnReg, p0, $TASK_DETAIL_FRAGMENT->view:Landroid/view/View;
            """.trimIndent(),
        )

        // 2. 找出 taskDebrief 對應的 OnClickListener 匿名類別（特徵：內部字串包含 "superTask"）
        var debriefClickClassDef: ClassDef? = null
        classDefForEach { cls ->
            if (debriefClickClassDef != null) return@classDefForEach
            if (cls.type.startsWith("Lcom/xerox/service/ui/home/TaskDetailFragment$")) {
                val hasSuperTask = cls.methods.any { method ->
                    method.name == "onClick" &&
                        method.implementation?.instructions?.any { inst ->
                            val ref = (inst as? ReferenceInstruction)?.reference as? StringReference
                            ref?.string == "superTask"
                        } == true
                }
                if (hasSuperTask) {
                    debriefClickClassDef = cls
                }
            }
        }

        val targetClassDef = debriefClickClassDef
            ?: throw PatchException("找不到 taskDebrief 的 OnClickListener 匿名類別")

        val debriefClickClass = mutableClassDefBy(targetClassDef)
        val onClickMethod = debriefClickClass.methods.first { it.name == "onClick" }
        val outerField = debriefClickClass.fields.firstOrNull { it.type == TASK_DETAIL_FRAGMENT }
            ?: throw PatchException("找不到 ${debriefClickClass.type} 的外部類別參照欄位")

        val dummyActionTaskJson =
            """{\"SR_TASK_NUM\":\"99999999\",\"SS_SR_TYPE\":\"01\",\"SS_SR_CUST_NO\":\"TW00000000\",\"SS_SR_CUST_NAME\":\"測試客戶\",\"SS_SR_ITEM_NUM\":\"TEST-ITEM\",\"SS_SR_SERIAL_NUM\":\"12345678\",\"SS_SR_PROB_SUMMARY\":\"測試日報除錯\",\"TIME_IN\":\"2026-01-01 09:00\",\"TIME_OUT\":\"2026-01-01 10:00\",\"SUPER\":\"0\",\"METER\":\"1\",\"DEBRIEF\":\"0\"}"""

        // 在 onClick 開頭直接以假資料啟動 DebriefActivity 並結束方法
        onClickMethod.addInstructions(
            0,
            """
            iget-object v0, p0, ${debriefClickClass.type}->${outerField.name}:$TASK_DETAIL_FRAGMENT
            invoke-virtual {v0}, Landroidx/fragment/app/Fragment;->getActivity()Landroidx/fragment/app/FragmentActivity;
            move-result-object v1

            const-string v2, "prefSet"
            const/4 v3, 0x0
            invoke-virtual {v1, v2, v3}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
            move-result-object v2
            invoke-interface {v2}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
            move-result-object v2
            const-string v3, "ACTION_TASK"
            const-string v4, "$dummyActionTaskJson"
            invoke-interface {v2, v3, v4}, Landroid/content/SharedPreferences${'$'}Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences${'$'}Editor;
            move-result-object v2
            invoke-interface {v2}, Landroid/content/SharedPreferences${'$'}Editor;->commit()Z

            new-instance v2, Landroid/os/Bundle;
            invoke-direct {v2}, Landroid/os/Bundle;-><init>()V

            const-string v3, "task_id"
            const-string v4, "99999999"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const-string v3, "user_id"
            const-string v4, "DEBUG"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const-string v3, "time_in"
            const-string v4, "0900"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const-string v3, "time_out"
            const-string v4, "1000"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const-string v3, "working_time"
            const-string v4, "60"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const-string v3, "srType"
            const-string v4, "01"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putString(Ljava/lang/String;Ljava/lang/String;)V

            const/4 v4, 0x0
            const-string v3, "superTask"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putBoolean(Ljava/lang/String;Z)V

            const-string v3, "epbbTask"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putBoolean(Ljava/lang/String;Z)V

            const-string v3, "itesTask"
            invoke-virtual {v2, v3, v4}, Landroid/os/Bundle;->putBoolean(Ljava/lang/String;Z)V

            new-instance v3, Landroid/content/Intent;
            const-class v4, Lcom/xerox/service/ui/debrief/DebriefActivity;
            invoke-direct {v3, v1, v4}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
            invoke-virtual {v3, v2}, Landroid/content/Intent;->putExtras(Landroid/os/Bundle;)Landroid/content/Intent;

            const/4 v4, 0x1
            invoke-virtual {v0, v3, v4}, Landroidx/fragment/app/Fragment;->startActivityForResult(Landroid/content/Intent;I)V
            return-void
            """.trimIndent(),
        )
    }
}
