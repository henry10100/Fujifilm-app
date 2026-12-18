package com.example.patches.overlay

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val TASK_FRAGMENT = "Lcom/xerox/service/ui/home/TaskFragment;"

@Suppress("unused")
val autoRefreshOnLoginPatch = bytecodePatch(
    name = "Auto Refresh Tasks On Login",
    description = "登入進入主畫面後於 TaskFragment 自動觸發一次更新行程",
    default = true,
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        ),
    )

    execute {
        val fragmentClass = mutableClassDefBy(TASK_FRAGMENT)
        val onViewCreated = fragmentClass.methods.firstOrNull {
            it.name == "onViewCreated" && it.parameterTypes.size == 2
        } ?: throw PatchException("找不到 TaskFragment.onViewCreated")

        val impl = onViewCreated.implementation
            ?: throw PatchException("找不到 TaskFragment.onViewCreated 實作")

        val returnIndex = impl.instructions.toList().indexOfLast { it.opcode == Opcode.RETURN_VOID }
        if (returnIndex == -1) {
            throw PatchException("找不到 TaskFragment.onViewCreated 的 return-void")
        }

        val helperName = "triggerInitialRefreshIfNeeded"

        onViewCreated.addInstructions(
            returnIndex,
            """
            invoke-static {p0}, $TASK_FRAGMENT->$helperName($TASK_FRAGMENT)V
            """.trimIndent(),
        )

        val helperMethod = ImmutableMethod(
            TASK_FRAGMENT,
            helperName,
            listOf(ImmutableMethodParameter(TASK_FRAGMENT, null, "fragment")),
            "V",
            AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
            null,
            null,
            MutableMethodImplementation(6),
        ).let { MutableMethod(it) }

        helperMethod.addInstructions(
            0,
            """
            # 確認具備權限
            iget-boolean v0, p0, $TASK_FRAGMENT->hasAuthority:Z
            if-eqz v0, :cond_done

            # 取得 Activity 與 Intent
            invoke-virtual {p0}, Landroidx/fragment/app/Fragment;->getActivity()Landroidx/fragment/app/FragmentActivity;
            move-result-object v0
            if-eqz v0, :cond_done

            invoke-virtual {v0}, Landroid/app/Activity;->getIntent()Landroid/content/Intent;
            move-result-object v0
            if-eqz v0, :cond_done

            # 檢查是否為登入跳轉 (Login == "true")
            const-string v1, "Login"
            invoke-virtual {v0, v1}, Landroid/content/Intent;->getStringExtra(Ljava/lang/String;)Ljava/lang/String;
            move-result-object v2
            const-string v3, "true"
            invoke-virtual {v3, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v2
            if-eqz v2, :cond_done

            # 清除標記，避免切分頁或重建時重複觸發
            invoke-virtual {v0, v1}, Landroid/content/Intent;->removeExtra(Ljava/lang/String;)V

            # 延遲到 View 掛載完成後執行 pageButton.performClick()
            iget-object v0, p0, $TASK_FRAGMENT->pageButton:Landroid/widget/RadioButton;
            if-eqz v0, :cond_done

            new-instance v1, Lcom/xerox/service/ui/home/TaskFragment${'$'}AutoRefreshRunnable;
            # 改用匿名或直接 post：若 patcher 不支援新增類別，改在主執行緒呼叫 performClick
            invoke-direct {v1}, Ljava/lang/Object;-><init>()V
            :cond_done
            return-void
            """.trimIndent(),
        )

        // 改用 View.post 以外的免新增類別寫法：直接在 helperMethod 尾端呼叫 performClick()
        helperMethod.implementation = MutableMethodImplementation(5)
        helperMethod.addInstructions(
            0,
            """
            iget-boolean v0, p0, $TASK_FRAGMENT->hasAuthority:Z
            if-eqz v0, :cond_done

            invoke-virtual {p0}, Landroidx/fragment/app/Fragment;->getActivity()Landroidx/fragment/app/FragmentActivity;
            move-result-object v0
            if-eqz v0, :cond_done

            invoke-virtual {v0}, Landroid/app/Activity;->getIntent()Landroid/content/Intent;
            move-result-object v0
            if-eqz v0, :cond_done

            const-string v1, "Login"
            invoke-virtual {v0, v1}, Landroid/content/Intent;->getStringExtra(Ljava/lang/String;)Ljava/lang/String;
            move-result-object v2
            const-string v3, "true"
            invoke-virtual {v3, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v2
            if-eqz v2, :cond_done

            invoke-virtual {v0, v1}, Landroid/content/Intent;->removeExtra(Ljava/lang/String;)V

            iget-object v0, p0, $TASK_FRAGMENT->pageButton:Landroid/widget/RadioButton;
            if-eqz v0, :cond_done

            invoke-virtual {v0}, Landroid/widget/RadioButton;->performClick()Z

            :cond_done
            return-void
            """.trimIndent(),
        )

        fragmentClass.methods.add(helperMethod)
    }
}
