package brasil.morphe.patches.sbt.telemetry

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_TV
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyVoid
import org.w3c.dom.Element
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableAnalyticsTvPatch")

/**
 * Accedo's own analytics reporter: a manifest-declared ContentProvider that
 * auto-starts with the app and batches events to google-analytics.com under
 * Accedo's tracking id (not SBT's). Removing the provider disables it.
 */
private val disableVdkAnalyticsManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("<application> not found in AndroidManifest.xml")

            val providers = application.getElementsByTagName("provider")
            var removed = false
            for (i in providers.length - 1 downTo 0) {
                val element = providers.item(i) as Element
                if (element.getAttribute("android:name") == "hu.accedo.commons.logging.VdkAnalytics") {
                    application.removeChild(element)
                    removed = true
                    logger.info("Removed VdkAnalytics provider")
                }
            }
            if (!removed) {
                throw PatchException("VdkAnalytics provider not found in AndroidManifest.xml")
            }
        }
    }
}

/**
 * NPAW (Nice People At Work / Youbora) video analytics plugin creation.
 * Every playback start calls startNPAW, which calls this when the plugin is
 * not yet built. Stubbing it keeps npawPlugin null: attachVideoSessionIfPending
 * and the video/ad adapters all bail on the null check, and the NPAW
 * balancer (Peer5 P2P component) is never attached to a session.
 */
private val TvInitNpawFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/xdk/ext/device/android/shared/BaseActivity;",
    name = "initNPAWPlugin",
    returnType = "V",
    parameters = listOf("Ltv/accedo/xdk/ext/device/android/shared/player/MediaSource;"),
)

/**
 * TV build only. Kills both analytics pipelines found in the TV app:
 * Accedo's VdkAnalytics provider (manifest) and the NPAW video-analytics
 * plugin the native player creates per playback (bytecode). The webview UI
 * keeps working; only the native reporting layer is removed.
 */
@Suppress("unused")
val disableAnalyticsTvPatch = bytecodePatch(
    name = "Bloquear analíticos (Android TV)",
    description = "Remove o rastreamento de uso do app: o provedor de " +
        "analíticos da plataforma e o plugin NPAW que reporta a reprodução " +
        "de vídeo.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_TV)

    dependsOn(disableVdkAnalyticsManifestPatch)

    execute {
        val method = TvInitNpawFingerprint.method
        method.returnEarlyVoid()
        TvInitNpawFingerprint.logResolved(logger, method)
    }
}
