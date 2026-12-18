package com.example.patches.machinecard

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private val mainActivityOnCreateFingerprint = fingerprint {
    returns("V")
    parameters("Landroid/os/Bundle;")
    custom { method, classDef ->
        classDef.type == "Lcom/fujifilm/machineCard/main/MainActivity;" &&
            method.name == "onCreate"
    }
}

val themeTogglePatch = bytecodePatch(
    name = "In-App Dark Mode Toggle",
    description = "在主標題列右上角新增淺色／深色兩段切換按鈕並記憶設定",
) {
    compatibleWith(
        Compatibility(
            name = "台灣富士軟片資訊保養卡",
            packageName = "com.fujifilm.machineCard",
        )
    )

    execute {
        val mainClass = mainActivityOnCreateFingerprint.classDef
        val onCreateMethod = mainActivityOnCreateFingerprint.method
        val classType = mainClass.type

        // 1. 讓 MainActivity 實作 View.OnClickListener
        if (!mainClass.interfaces.contains("Landroid/view/View\$OnClickListener;")) {
            mainClass.interfaces.add("Landroid/view/View\$OnClickListener;")
        }

        // 2. 新增輔助方法：applySavedTheme()（讀取 SharedPreferences 並套用上次模式）
        val applySavedThemeMethod = ImmutableMethod(
            classType,
            "applySavedTheme",
            emptyList(),
            "V",
            AccessFlags.PRIVATE.value,
            null,
            null,
            ImmutableMethodImplementation(4, emptyList(), null, null),
        ).toMutable().apply {
            addInstructions(
                0,
                """
                    const-string v0, "dark_mode_prefs"
                    const/4 v1, 0x0
                    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                    move-result-object v0
                    const-string v1, "night_mode"
                    const/4 v2, -0x1
                    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getInt(Ljava/lang/String;I)I
                    move-result v0
                    if-eq v0, v2, :done
                    invoke-static {v0}, Landroidx/appcompat/app/AppCompatDelegate;->setDefaultNightMode(I)V
                    :done
                    return-void
                """.trimIndent()
            )
        }
        mainClass.methods.add(applySavedThemeMethod)

        // 3. 新增輔助方法：setupThemeToggle()（找到右上角按鈕並綁定點擊事件）
        val setupThemeToggleMethod = ImmutableMethod(
            classType,
            "setupThemeToggle",
            emptyList(),
            "V",
            AccessFlags.PRIVATE.value,
            null,
            null,
            ImmutableMethodImplementation(3, emptyList(), null, null),
        ).toMutable().apply {
            addInstructions(
                0,
                """
                    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;
                    move-result-object v0
                    invoke-virtual {v0}, Landroid/view/Window;->getDecorView()Landroid/view/View;
                    move-result-object v0
                    const-string v1, "theme_toggle"
                    invoke-virtual {v0, v1}, Landroid/view/View;->findViewWithTag(Ljava/lang/Object;)Landroid/view/View;
                    move-result-object v0
                    if-eqz v0, :done
                    invoke-virtual {v0, p0}, Landroid/view/View;->setOnClickListener(Landroid/view/View${'$'}OnClickListener;)V
                    :done
                    return-void
                """.trimIndent()
            )
        }
        mainClass.methods.add(setupThemeToggleMethod)

        // 4. 新增 onClick(View)：偵測目前是否為深色模式，進行兩段切換（淺色=1 ↔ 深色=2）並存檔
        val onClickMethod = ImmutableMethod(
            classType,
            "onClick",
            listOf(ImmutableMethodParameter("Landroid/view/View;", null, "v")),
            "V",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(4, emptyList(), null, null),
        ).toMutable().apply {
            addInstructions(
                0,
                """
                    invoke-virtual {p0}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
                    move-result-object v0
                    invoke-virtual {v0}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
                    move-result-object v0
                    iget v0, v0, Landroid/content/res/Configuration;->uiMode:I
                    and-int/lit8 v0, v0, 0x30
                    const/16 v1, 0x20
                    if-ne v0, v1, :set_dark
                    const/4 v0, 0x1
                    goto :apply
                    :set_dark
                    const/4 v0, 0x2
                    :apply
                    const-string v1, "dark_mode_prefs"
                    const/4 v2, 0x0
                    invoke-virtual {p0, v1, v2}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                    move-result-object v1
                    invoke-interface {v1}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                    move-result-object v1
                    const-string v2, "night_mode"
                    invoke-interface {v1, v2, v0}, Landroid/content/SharedPreferences${'$'}Editor;->putInt(Ljava/lang/String;I)Landroid/content/SharedPreferences${'$'}Editor;
                    move-result-object v1
                    invoke-interface {v1}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V
                    invoke-static {v0}, Landroidx/appcompat/app/AppCompatDelegate;->setDefaultNightMode(I)V
                    return-void
                """.trimIndent()
            )
        }
        mainClass.methods.add(onClickMethod)

        // 5. 在 MainActivity.onCreate 開頭套用已儲存的主題，結尾綁定切換按鈕
        onCreateMethod.addInstructions(
            0,
            """
                invoke-direct {p0}, $classType->applySavedTheme()V
            """.trimIndent()
        )

        val instructions = onCreateMethod.implementation!!.instructions
        val returnIndex = instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
        onCreateMethod.addInstructions(
            returnIndex,
            """
                invoke-direct {p0}, $classType->setupThemeToggle()V
            """.trimIndent()
        )
    }
}
