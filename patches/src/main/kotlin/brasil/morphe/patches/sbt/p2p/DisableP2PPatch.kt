package brasil.morphe.patches.sbt.p2p

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.bytecodePatch
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_MOBILE
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_TV
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyVoid
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableP2PPatch")

/**
 * `SBTLivePlayerViewModel.B0(String manifestUrl, ExoPlayer)` — the live
 * player's System73 PolyNet bootstrap. It builds a PolyNetConfiguration,
 * creates the PolyNet SDK, calls enableP2P + sharingContent(ONLY_ON_LAN)
 * and returns a local-proxy manifest URL for the player. The method name is
 * obfuscated, so the fingerprint anchors on the intact class name plus the
 * PolyNetConfiguration.builder call, which exists only in this method.
 *
 * The only caller wraps the result inside a try/catch that falls back to the
 * original stream URL, so returning the incoming manifest URL is exactly
 * the app's own "PolyNet unavailable" path: the player reads the CDN
 * manifest directly and no segment sharing ever starts.
 */
private val PolyNetInitFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/elevate/feature/sbtliveplayer/SBTLivePlayerViewModel;",
    filters = listOf(
        methodCall(
            smali = "Lcom/system73/polynet/android/sdk/PolyNetConfiguration;->" +
                "builder()Lcom/system73/polynet/android/sdk/PolyNetConfiguration\$Builder;",
        ),
    ),
)

/**
 * Phone build only. Stops the app from serving video segments to other
 * users' devices (System73 PolyNet P2P, which uploads on the user's
 * connection even on LAN sharing mode).
 */
@Suppress("unused")
val disableP2PSharingPatch = bytecodePatch(
    name = "Desativar compartilhamento P2P (celular)",
    description = "Impede que o app envie trechos do vídeo para outros " +
        "usuários pela sua conexão durante a reprodução ao vivo. O vídeo " +
        "continua vindo direto do servidor.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_MOBILE)

    execute {
        val method = PolyNetInitFingerprint.method
        // B0(String, ExoPlayer): instance method, so p0=this, p1=manifest URL.
        method.addInstructions(0, "return-object p1")
        PolyNetInitFingerprint.logResolved(logger, method)
    }
}

/**
 * TV build only. The TV P2P path is the NPAW balancer (Peer5 mirror):
 * `com.npaw.balancer` has no standalone init in app code — it rides inside
 * the NpawPlugin instance, and the webview "npaw-mirror" client only works
 * against that plugin. Stubbing `initNPAWPlugin` keeps the plugin (and its
 * balancer) from ever existing, the same choke point the TV analytics
 * patch uses. The player's own media path is unaffected — the web client
 * falls back to the plain CDN URL when no mirror is offered.
 */
private val TvInitNpawFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/xdk/ext/device/android/shared/BaseActivity;",
    name = "initNPAWPlugin",
    returnType = "V",
    parameters = listOf("Ltv/accedo/xdk/ext/device/android/shared/player/MediaSource;"),
)

@Suppress("unused")
val disableP2PSharingTvPatch = bytecodePatch(
    name = "Desativar compartilhamento P2P (Android TV)",
    description = "Impede que o app compartilhe trechos do vídeo com outros " +
        "usuários pela sua conexão. O vídeo continua vindo direto do servidor.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_TV)

    execute {
        val method = TvInitNpawFingerprint.method
        method.returnEarlyVoid()
        TvInitNpawFingerprint.logResolved(logger, method)
    }
}
