package brasil.morphe.patches.sbt.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

internal object Constants {
    /**
     * SBT+ for Android TV (leanback build of br.com.sbt.mais, an Accedo One
     * white-label app).
     *
     * The phone app shares this package name; `formFactor` marks this entry
     * as TV so Manager narrows patches by the file's leanback manifest
     * instead of the name. `signatures` is SBT's signing certificate,
     * identical in the 1.27.42 TV bundle and the 1.8.27 phone bundle.
     *
     * The TV bundle ships arm-only splits, so it cannot install on an x86
     * emulator.
     */
    val COMPATIBILITY_SBT_TV = Compatibility(
        name = "SBT+",
        packageName = "br.com.sbt.mais",
        formFactor = FormFactor.TV,
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x0056A8,
        signatures = setOf("ef7da6ec54cdfb9fd407f5f664c0bf3bcd44978e23dda21ee2aeef041afe5c26"),
        targets = listOf(
            // Fingerprint and decoded-method re-check only; not run on a device.
            AppTarget(version = "1.27.42", isExperimental = true),
        ),
    )

    /**
     * SBT+ for phones and tablets (mobile build of br.com.sbt.mais, Accedo
     * "Elevate"). Same package and signing certificate as the TV build;
     * `formFactor` separates the entries.
     */
    val COMPATIBILITY_SBT_MOBILE = Compatibility(
        name = "SBT+",
        packageName = "br.com.sbt.mais",
        formFactor = FormFactor.MOBILE,
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x0056A8,
        signatures = setOf("ef7da6ec54cdfb9fd407f5f664c0bf3bcd44978e23dda21ee2aeef041afe5c26"),
        targets = listOf(
            // Fingerprint and decoded-method re-check only; not run on a device.
            AppTarget(version = "1.8.27", isExperimental = true),
        ),
    )
}
