package com.example.patches.overlay

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val ACTIVITY_METER_CLICK = "Lcom/xerox/service/ui/home/ActivityMeter\$1;"

@Suppress("unused")
val meterAlertDialogPatch = bytecodePatch(
    name = "Meter Error AlertDialog",
    description = "將抄錶檢核失敗的 Toast 改為可完整顯示多行的 AlertDialog",
    default = true,
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        ),
    )

    execute {
        val clickClass = mutableClassDefBy(ACTIVITY_METER_CLICK)
        val onClickMethod = clickClass.methods.firstOrNull { it.name == "onClick" }
            ?: throw PatchException("找不到 ActivityMeter\$1.onClick")

        val impl = onClickMethod.implementation
            ?: throw PatchException("找不到 ActivityMeter\$1.onClick 實作")

        val instructions = impl.instructions.toList()

        // 定位最後一組 Toast.makeText(Context, CharSequence, int) 與對應的 Toast.show()
        var makeTextIndex = -1
        var msgReg = ""
        var showIndex = -1

        instructions.forEachIndexed { index, inst ->
            if (inst.opcode == Opcode.INVOKE_STATIC || inst.opcode == Opcode.INVOKE_STATIC_RANGE) {
                val ref = (inst as? ReferenceInstruction)?.reference as? MethodReference
                if (ref?.definingClass == "Landroid/widget/Toast;" && ref.name == "makeText") {
                    val five = inst as? FiveRegisterInstruction
                    if (five != null && five.registerCount >= 2) {
                        makeTextIndex = index
                        // makeText(ctx, msg, duration) -> registerD 為第 2 個參數 (msg)
                        msgReg = "v${five.registerD}"
                    }
                }
            }
            if (index > makeTextIndex && makeTextIndex != -1) {
                val ref = (inst as? ReferenceInstruction)?.reference as? MethodReference
                if (ref?.definingClass == "Landroid/widget/Toast;" && ref.name == "show") {
                    showIndex = index
                }
            }
        }

        if (makeTextIndex == -1 || showIndex == -1 || msgReg.isEmpty()) {
            throw PatchException("找不到 ActivityMeter\$1.onClick 的 Toast.makeText / show")
        }

        // 確保 locals 至少有 5 個（v0..v4），避免新指令用到未宣告暫存器
        if (impl.registerCount < 5) {
            throw PatchException("onClick 暫存器數量不足（目前 ${impl.registerCount}），請改用靜態 Helper")
        }

        // 將 Toast.makeText 改為無害的 const/4 佔位，再把 Toast.show() 替換為 AlertDialog
        onClickMethod.replaceInstruction(makeTextIndex, "const/4 v0, 0x0")
        onClickMethod.replaceInstruction(
            showIndex,
            """
            iget-object v0, p0, $ACTIVITY_METER_CLICK->this\$0:Lcom/xerox/service/ui/home/ActivityMeter;
            new-instance v1, Landroid/app/AlertDialog${'$'}Builder;
            invoke-direct {v1, v0}, Landroid/app/AlertDialog${'$'}Builder;-><init>(Landroid/content/Context;)V
            const-string v2, "抄錶檢核提醒"
            invoke-virtual {v1, v2}, Landroid/app/AlertDialog${'$'}Builder;->setTitle(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
            invoke-virtual {v1, $msgReg}, Landroid/app/AlertDialog${'$'}Builder;->setMessage(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
            const-string v2, "確定"
            const/4 v3, 0x0
            invoke-virtual {v1, v2, v3}, Landroid/app/AlertDialog${'$'}Builder;->setPositiveButton(Ljava/lang/CharSequence;Landroid/content/DialogInterface${'$'}OnClickListener;)Landroid/app/AlertDialog${'$'}Builder;
            const/4 v2, 0x0
            invoke-virtual {v1, v2}, Landroid/app/AlertDialog${'$'}Builder;->setCancelable(Z)Landroid/app/AlertDialog${'$'}Builder;
            invoke-virtual {v1}, Landroid/app/AlertDialog${'$'}Builder;->show()Landroid/app/AlertDialog;
            """.trimIndent(),
        )
    }
}
