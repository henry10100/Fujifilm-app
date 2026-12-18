package com.example.patches.overlay

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

private const val TARGET_PACKAGE_NAME = "com.xerox.service"
private const val MAIN_ACTIVITY = "Lcom/xerox/service/MainActivity;"
private const val NAVIGATION_UI = "Landroidx/navigation/ui/NavigationUI;"

@Suppress("unused")
val themeTogglePatch = bytecodePatch(
    name = "Bottom Nav Theme Toggle",
    description = "將底部導覽列中間的「行動日報」改為深／淺色模式即時切換鍵，並自動記憶上次選擇的模式",
    default = true,
) {
    compatibleWith(
        Compatibility(
            packageName = TARGET_PACKAGE_NAME,
            name = "Xerox Service",
        ),
    )

    execute {
        // 1. 啟動時在 MainActivity.onCreate 最開頭還原上次儲存的深／淺色設定
        val mainActivityClass = mutableClassDefBy(MAIN_ACTIVITY)
        val onCreateMethod = mainActivityClass.methods.firstOrNull { it.name == "onCreate" }
            ?: throw PatchException("找不到 MainActivity.onCreate")

        onCreateMethod.addInstructions(
            0,
            """
            const-string v0, "prefSet"
            const/4 v1, 0x0
            invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
            move-result-object v0
            const-string v1, "custom_night_mode"
            const/4 v2, -0x1
            invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getInt(Ljava/lang/String;I)I
            move-result v0
            const/4 v1, 0x1
            if-eq v0, v1, :cond_apply_saved_theme
            const/4 v1, 0x2
            if-ne v0, v1, :cond_skip_saved_theme
            :cond_apply_saved_theme
            invoke-static {v0}, Landroidx/appcompat/app/AppCompatDelegate;->setDefaultNightMode(I)V
            :cond_skip_saved_theme
            """.trimIndent(),
        )

        // 2. 攔截底部導覽列點擊：點到 navigation_dashboard 時切換深／淺色並回傳 false（不切換分頁）
        val navUiClass = mutableClassDefBy(NAVIGATION_UI)
        val onNavSelectedMethod = navUiClass.methods.firstOrNull {
            it.name == "onNavDestinationSelected" &&
                it.parameterTypes.size == 2 &&
                it.parameterTypes[0] == "Landroid/view/MenuItem;" &&
                it.parameterTypes[1] == "Landroidx/navigation/NavController;"
        } ?: throw PatchException("找不到 NavigationUI.onNavDestinationSelected")

        onNavSelectedMethod.addInstructions(
            0,
            """
            sget v0, Lcom/xerox/service/R${'$'}id;->navigation_dashboard:I
            invoke-interface {p0}, Landroid/view/MenuItem;->getItemId()I
            move-result v1
            if-ne v0, v1, :cond_normal_nav

            invoke-virtual {p1}, Landroidx/navigation/NavController;->getContext()Landroid/content/Context;
            move-result-object v0

            invoke-virtual {v0}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
            move-result-object v1
            invoke-virtual {v1}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
            move-result-object v1
            iget v1, v1, Landroid/content/res/Configuration;->uiMode:I
            and-int/lit8 v1, v1, 0x30
            const/16 v2, 0x20
            if-ne v1, v2, :cond_switch_to_dark
            const/4 v2, 0x1
            goto :cond_save_and_apply_theme

            :cond_switch_to_dark
            const/4 v2, 0x2

            :cond_save_and_apply_theme
            const-string v1, "prefSet"
            const/4 v3, 0x0
            invoke-virtual {v0, v1, v3}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
            move-result-object v1
            invoke-interface {v1}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
            move-result-object v1
            const-string v3, "custom_night_mode"
            invoke-interface {v1, v3, v2}, Landroid/content/SharedPreferences${'$'}Editor;->putInt(Ljava/lang/String;I)Landroid/content/SharedPreferences${'$'}Editor;
            move-result-object v1
            invoke-interface {v1}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V

            invoke-static {v2}, Landroidx/appcompat/app/AppCompatDelegate;->setDefaultNightMode(I)V
            const/4 v0, 0x0
            return v0

            :cond_normal_nav
            """.trimIndent(),
        )
    }
}
