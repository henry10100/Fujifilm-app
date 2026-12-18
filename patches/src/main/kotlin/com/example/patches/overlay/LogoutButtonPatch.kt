package com.example.patches.overlay

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableField
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val MAIN_ACTIVITY = "Lcom/xerox/service/MainActivity;"
private const val LISTENER_CLASS = "Lcom/xerox/service/MainActivity\$LogoutClickListener;"

@Suppress("unused")
val logoutButtonPatch = bytecodePatch(
    name = "MainActivity Logout Button",
    description = "在 MainActivity 右上角狀態列下方加入「登出」按鈕，點擊後彈出確認視窗並清除登入狀態返回登入頁",
    default = true,
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        ),
    )

    execute {
        val mainClass = mutableClassDefBy(MAIN_ACTIVITY)
        val onCreateMethod = mainClass.methods.firstOrNull {
            it.name == "onCreate" && it.parameterTypes.size == 1
        } ?: throw PatchException("找不到 MainActivity.onCreate")

        val impl = onCreateMethod.implementation
            ?: throw PatchException("找不到 MainActivity.onCreate 實作")

        val instructions = impl.instructions.toList()
        val returnIndex = instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
        if (returnIndex == -1) {
            throw PatchException("找不到 MainActivity.onCreate 的 return-void")
        }

        val helperMethodName = "attachLogoutButton"

        // 1. 在 MainActivity.onCreate 結束前呼叫 attachLogoutButton(this)
        onCreateMethod.addInstructions(
            returnIndex,
            """
            invoke-static {p0}, $MAIN_ACTIVITY->$helperMethodName(Landroid/app/Activity;)V
            """.trimIndent(),
        )

        // 2. 在 MainActivity 注入 attachLogoutButton(Activity)
        //    使用 v0..v8（9 個局部暫存器）+ p0（1 個參數）= 共 10 個暫存器
        val attachMethod = ImmutableMethod(
            MAIN_ACTIVITY,
            helperMethodName,
            listOf(ImmutableMethodParameter("Landroid/app/Activity;", null, "activity")),
            "V",
            AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
            null,
            null,
            MutableMethodImplementation(10),
        ).let { MutableMethod(it) }

        attachMethod.addInstructions(
            0,
            """
            # 取得 android.R.id.content (0x01020002)
            const v0, 0x01020002
            invoke-virtual {p0, v0}, Landroid/app/Activity;->findViewById(I)Landroid/view/View;
            move-result-object v0
            check-cast v0, Landroid/view/ViewGroup;
            if-nez v0, :cond_root_ok
            return-void

            :cond_root_ok
            # 避免重複加入（tag = "xerox_logout_btn"）
            const-string v1, "xerox_logout_btn"
            invoke-virtual {v0, v1}, Landroid/view/ViewGroup;->findViewWithTag(Ljava/lang/Object;)Landroid/view/View;
            move-result-object v2
            if-eqz v2, :cond_not_added
            return-void

            :cond_not_added
            # 取得螢幕密度 density 用於 dp -> px 換算
            invoke-virtual {p0}, Landroid/app/Activity;->getResources()Landroid/content/res/Resources;
            move-result-object v2
            invoke-virtual {v2}, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;
            move-result-object v2
            iget v2, v2, Landroid/util/DisplayMetrics;->density:F

            # 建立圓角膠囊 TextView 作為「登出」按鈕
            new-instance v3, Landroid/widget/TextView;
            invoke-direct {v3, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setTag(Ljava/lang/Object;)V
            const-string v1, "登出"
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
            const/high16 v1, 0x41500000    # 13.0f sp
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setTextSize(F)V
            const/4 v1, -0x1                 # 純白字 Color.WHITE
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setTextColor(I)V
            const/16 v1, 0x11                # Gravity.CENTER
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setGravity(I)V

            # 內距：左右 12dp、上下 6dp
            const/high16 v1, 0x41400000    # 12.0f
            mul-float/2addr v1, v2
            float-to-int v1, v1
            const/high16 v4, 0x40c00000    # 6.0f
            mul-float/2addr v4, v2
            float-to-int v4, v4
            invoke-virtual {v3, v1, v4, v1, v4}, Landroid/widget/TextView;->setPadding(IIII)V

            # 背景：半透明深灰圓角 (GradientDrawable)
            new-instance v1, Landroid/graphics/drawable/GradientDrawable;
            invoke-direct {v1}, Landroid/graphics/drawable/GradientDrawable;-><init>()V
            const v4, -0x55d0d0d1            # #AA2F2F2F
            invoke-virtual {v1, v4}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V
            const/high16 v4, 0x41800000    # 16.0f dp 圓角
            mul-float/2addr v4, v2
            invoke-virtual {v1, v4}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V
            const/high16 v4, 0x3f800000    # 1.0f dp 邊框
            mul-float/2addr v4, v2
            float-to-int v4, v4
            const v5, -0x66000001            # #99FFFFFF
            invoke-virtual {v1, v4, v5}, Landroid/graphics/drawable/GradientDrawable;->setStroke(II)V
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setBackground(Landroid/graphics/drawable/Drawable;)V

            # 取得狀態列高度 (status_bar_height)，若讀不到預設 28dp
            invoke-virtual {p0}, Landroid/app/Activity;->getResources()Landroid/content/res/Resources;
            move-result-object v4
            const-string v5, "status_bar_height"
            const-string v6, "dimen"
            const-string v7, "android"
            invoke-virtual {v4, v5, v6, v7}, Landroid/content/res/Resources;->getIdentifier(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)I
            move-result v5
            if-lez v5, :cond_default_status
            invoke-virtual {v4, v5}, Landroid/content/res/Resources;->getDimensionPixelSize(I)I
            move-result v4
            goto :goto_status_done

            :cond_default_status
            const/high16 v4, 0x41e00000    # 28.0f
            mul-float/2addr v4, v2
            float-to-int v4, v4

            :goto_status_done
            # topMargin = statusBarHeight + 8dp
            const/high16 v5, 0x41000000    # 8.0f
            mul-float/2addr v5, v2
            float-to-int v5, v5
            add-int/2addr v4, v5

            # rightMargin = 12dp
            const/high16 v5, 0x41400000    # 12.0f
            mul-float/2addr v5, v2
            float-to-int v5, v5

            # FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP | Gravity.END)
            new-instance v6, Landroid/widget/FrameLayout${'$'}LayoutParams;
            const/4 v7, -0x2
            const v8, 0x800035             # Gravity.TOP | Gravity.END
            invoke-direct {v6, v7, v7, v8}, Landroid/widget/FrameLayout${'$'}LayoutParams;-><init>(III)V
            iput v4, v6, Landroid/widget/FrameLayout${'$'}LayoutParams;->topMargin:I
            iput v5, v6, Landroid/widget/FrameLayout${'$'}LayoutParams;->rightMargin:I
            iput v5, v6, Landroid/widget/FrameLayout${'$'}LayoutParams;->bottomMargin:I

            # 提高 Z 軸層級避免被頁面內容蓋住
            const/high16 v4, 0x41200000    # 10.0f dp
            mul-float/2addr v4, v2
            invoke-virtual {v3, v4}, Landroid/widget/TextView;->setElevation(F)V

            # 綁定點擊事件 -> 彈出「確定要登出嗎？」確認對話框
            new-instance v1, $LISTENER_CLASS
            invoke-direct {v1, p0}, $LISTENER_CLASS-><init>(Landroid/app/Activity;)V
            invoke-virtual {v3, v1}, Landroid/widget/TextView;->setOnClickListener(Landroid/view/View${'$'}OnClickListener;)V

            # 加入根容器
            invoke-virtual {v0, v3, v6}, Landroid/view/ViewGroup;->addView(Landroid/view/View;Landroid/view/ViewGroup${'$'}LayoutParams;)V
            return-void
            """.trimIndent(),
        )

        mainClass.methods.add(attachMethod)

        // 3. 建立同時實作 View.OnClickListener 與 DialogInterface.OnClickListener 的類別
        //    - 點按鈕：跳出「確定要登出嗎？」對話框
        //    - 按確定：清除 prefSet 登入狀態並跳回 ActivityLogin
        val listenerClass = ImmutableClassDef(
            LISTENER_CLASS,
            AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
            "Ljava/lang/Object;",
            listOf(
                "Landroid/view/View\$OnClickListener;",
                "Landroid/content/DialogInterface\$OnClickListener;",
            ),
            "LogoutButtonPatch.kt",
            null,
            listOf(
                ImmutableField(
                    LISTENER_CLASS,
                    "activity",
                    "Landroid/app/Activity;",
                    AccessFlags.PRIVATE.value or AccessFlags.FINAL.value,
                    null,
                    null,
                    null,
                ),
            ),
            listOf(
                // 建構子 <init>(Activity)
                ImmutableMethod(
                    LISTENER_CLASS,
                    "<init>",
                    listOf(ImmutableMethodParameter("Landroid/app/Activity;", null, "activity")),
                    "V",
                    AccessFlags.PUBLIC.value or AccessFlags.CONSTRUCTOR.value,
                    null,
                    null,
                    MutableMethodImplementation(2),
                ).let { m ->
                    MutableMethod(m).apply {
                        addInstructions(
                            0,
                            """
                            invoke-direct {p0}, Ljava/lang/Object;-><init>()V
                            iput-object p1, p0, $LISTENER_CLASS->activity:Landroid/app/Activity;
                            return-void
                            """.trimIndent(),
                        )
                    }
                },
                // 按下「登出」按鈕：顯示確認對話框
                ImmutableMethod(
                    LISTENER_CLASS,
                    "onClick",
                    listOf(ImmutableMethodParameter("Landroid/view/View;", null, "view")),
                    "V",
                    AccessFlags.PUBLIC.value,
                    null,
                    null,
                    MutableMethodImplementation(6),
                ).let { m ->
                    MutableMethod(m).apply {
                        addInstructions(
                            0,
                            """
                            iget-object v0, p0, $LISTENER_CLASS->activity:Landroid/app/Activity;
                            new-instance v1, Landroid/app/AlertDialog${'$'}Builder;
                            invoke-direct {v1, v0}, Landroid/app/AlertDialog${'$'}Builder;-><init>(Landroid/content/Context;)V
                            const-string v2, "登出確認"
                            invoke-virtual {v1, v2}, Landroid/app/AlertDialog${'$'}Builder;->setTitle(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
                            const-string v2, "確定要登出嗎？"
                            invoke-virtual {v1, v2}, Landroid/app/AlertDialog${'$'}Builder;->setMessage(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
                            const-string v2, "確定"
                            invoke-virtual {v1, v2, p0}, Landroid/app/AlertDialog${'$'}Builder;->setPositiveButton(Ljava/lang/CharSequence;Landroid/content/DialogInterface${'$'}OnClickListener;)Landroid/app/AlertDialog${'$'}Builder;
                            const-string v2, "取消"
                            const/4 v3, 0x0
                            invoke-virtual {v1, v2, v3}, Landroid/app/AlertDialog${'$'}Builder;->setNegativeButton(Ljava/lang/CharSequence;Landroid/content/DialogInterface${'$'}OnClickListener;)Landroid/app/AlertDialog${'$'}Builder;
                            invoke-virtual {v1}, Landroid/app/AlertDialog${'$'}Builder;->show()Landroid/app/AlertDialog;
                            return-void
                            """.trimIndent(),
                        )
                    }
                },
                // 按下對話框「確定」：清除登入狀態並返回 ActivityLogin
                ImmutableMethod(
                    LISTENER_CLASS,
                    "onClick",
                    listOf(
                        ImmutableMethodParameter("Landroid/content/DialogInterface;", null, "dialog"),
                        ImmutableMethodParameter("I", null, "which"),
                    ),
                    "V",
                    AccessFlags.PUBLIC.value,
                    null,
                    null,
                    MutableMethodImplementation(7),
                ).let { m ->
                    MutableMethod(m).apply {
                        addInstructions(
                            0,
                            """
                            iget-object v0, p0, $LISTENER_CLASS->activity:Landroid/app/Activity;

                            # 清除 prefSet 內的登入狀態
                            const-string v1, "prefSet"
                            const/4 v2, 0x0
                            invoke-virtual {v0, v1, v2}, Landroid/app/Activity;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                            move-result-object v1
                            invoke-interface {v1}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                            move-result-object v1
                            const-string v3, "IS_LOGIN"
                            invoke-interface {v1, v3, v2}, Landroid/content/SharedPreferences${'$'}Editor;->putBoolean(Ljava/lang/String;Z)Landroid/content/SharedPreferences${'$'}Editor;
                            const-string v3, "LEVEL_ID"
                            invoke-interface {v1, v3}, Landroid/content/SharedPreferences${'$'}Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences${'$'}Editor;
                            invoke-interface {v1}, Landroid/content/SharedPreferences${'$'}Editor;->commit()Z

                            # 重設 Constant.isLogin = false
                            sput-boolean v2, Lcom/xerox/service/util/Constant;->isLogin:Z

                            # 跳回 ActivityLogin 並清除堆疊
                            new-instance v1, Landroid/content/Intent;
                            const-class v2, Lcom/xerox/service/ActivityLogin;
                            invoke-direct {v1, v0, v2}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
                            const v2, 0x10008000    # FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK
                            invoke-virtual {v1, v2}, Landroid/content/Intent;->addFlags(I)Landroid/content/Intent;
                            invoke-virtual {v0, v1}, Landroid/app/Activity;->startActivity(Landroid/content/Intent;)V
                            invoke-virtual {v0}, Landroid/app/Activity;->finish()V
                            return-void
                            """.trimIndent(),
                        )
                    }
                },
            ),
        )

        classes.add(listenerClass)
    }
}
