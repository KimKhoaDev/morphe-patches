package app.template.patches.zalo

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch

@Suppress("unused")
val liquidGlassEverywherePatch = patch(
    name = "Liquid glass everywhere",
    description = "Glass dialogs, sheets and bars with springy buttons across the app.",
    default = true,
) {
    compatibleWith(Compatibility(
        name = "Zalo",
        packageName = "com.zing.zalo",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x0068FF,
        targets = listOf(AppTarget(version = "26.12.01")),
    ))

    dependsOn(nativeSignaturePatch)
    extendWith("extensions/extension.mpe")

    execute {
        registerApplied(PatchId.LIQUID_GLASS_EVERYWHERE, selfReportedHook = true)
        val attach = mainApplicationAttachBaseContext()
        val superIndex = attachBaseContextSuperIndex(attach)
        attach.addInstructions(
            superIndex + 1,
            "invoke-static {p0}, Lapp/template/extension/zalo/glass/GlassEverywhere;->install(Landroid/content/Context;)V",
        )
        registerTouched(PatchId.LIQUID_GLASS_EVERYWHERE, attach)
        attachNezumiSettings("attachGlassEverywhere")
    }
}

@Suppress("unused")
val screenExtrasPatch = patch(
    name = "Screen extras",
    description = "Optional privacy screen, keep screen on and highest refresh rate.",
    default = true,
) {
    compatibleWith(Compatibility(
        name = "Zalo",
        packageName = "com.zing.zalo",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x0068FF,
        targets = listOf(AppTarget(version = "26.12.01")),
    ))

    dependsOn(nativeSignaturePatch)
    extendWith("extensions/extension.mpe")

    execute {
        registerApplied(PatchId.SCREEN_EXTRAS, selfReportedHook = true)
        val attach = mainApplicationAttachBaseContext()
        val superIndex = attachBaseContextSuperIndex(attach)
        attach.addInstructions(
            superIndex + 1,
            "invoke-static {p0}, Lapp/template/extension/zalo/glass/ScreenExtras;->install(Landroid/content/Context;)V",
        )
        registerTouched(PatchId.SCREEN_EXTRAS, attach)
        attachNezumiSettings("attachScreenExtras")
    }
}
