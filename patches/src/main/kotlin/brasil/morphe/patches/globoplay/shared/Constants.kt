package brasil.morphe.patches.globoplay.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

internal object Constants {
    /**
     * Globoplay for Android TV (leanback build of com.globo.globotv).
     *
     * The phone app shares this package name; `formFactor` marks this entry as TV
     * so Manager narrows patches by the file's leanback manifest instead of the
     * name. `signatures` is Globo's signing certificate, identical in the
     * 2.358.0/2.359.0 TV bundles and the 3.567.0 phone bundles, so Manager can
     * warn on a file that is not Globo's.
     *
     * APKMirror distributes it as an APKM bundle, so the file type must stay APKM
     * or Morphe Manager will not send users to the right download.
     */
    val COMPATIBILITY_GLOBOPLAY_TV = Compatibility(
        name = "Globoplay",
        packageName = "com.globo.globotv",
        formFactor = FormFactor.TV,
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xF40034,
        signatures = setOf("b956b1481632b9d252b514e1a69bd4846f7eeaf7393d595560ada46b606adfe7"),
        targets = listOf(
            // Version the patches were developed and verified against.
            AppTarget(version = "2.358.0"),
            // Fingerprint and decoded-method re-check only; not yet run on a device.
            AppTarget(version = "2.359.0", isExperimental = true),
        ),
    )

    /**
     * Globoplay for phones and tablets (mobile build of com.globo.globotv).
     *
     * Same package and signing certificate as the TV build; `formFactor`
     * separates the entries. The manifest declares no leanback requirement, so
     * Manager shows this entry for phone files only.
     *
     * The 4-arch and 1-arch APKMirror bundles resolve the same fingerprint set,
     * so one entry covers both.
     */
    val COMPATIBILITY_GLOBOPLAY_MOBILE = Compatibility(
        name = "Globoplay",
        packageName = "com.globo.globotv",
        formFactor = FormFactor.MOBILE,
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xF40034,
        signatures = setOf("b956b1481632b9d252b514e1a69bd4846f7eeaf7393d595560ada46b606adfe7"),
        targets = listOf(
            // Decoded-method re-check only; not yet run on a device.
            AppTarget(version = "3.567.0", isExperimental = true),
        ),
    )
}
