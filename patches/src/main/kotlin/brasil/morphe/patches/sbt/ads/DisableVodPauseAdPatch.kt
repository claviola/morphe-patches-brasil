package brasil.morphe.patches.sbt.ads

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_MOBILE
import brasil.morphe.patches.shared.logResolved
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableVodPauseAdPatch")

/**
 * The `loadPauseAd` coroutine on the VOD player ViewModel: downloads a VAST
 * document from pubads.g.doubleclick.net and shows the pause-ad overlay.
 * Identified by its unique "Failed to load Pause Ad VAST" log string inside
 * invokeSuspend. Stubbing it returns the coroutine's completed result
 * (kotlin.Unit) immediately; the overlay is never fetched or shown.
 */
private val LoadPauseAdFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/elevate/feature/sbtvodplayer/SBTVODPlayerViewModel\$c;",
    name = "invokeSuspend",
    strings = listOf("Failed to load Pause Ad VAST"),
)

/**
 * Phone build only. The TV app has no equivalent pause-ad flow.
 */
@Suppress("unused")
val disableVodPauseAdPatch = bytecodePatch(
    name = "Remover anúncio de pausa nos vídeos (celular)",
    description = "Impede que um anúncio em tela cheia apareça ao pausar a " +
        "reprodução de vídeos sob demanda.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_MOBILE)

    execute {
        val method = LoadPauseAdFingerprint.method
        method.addInstructions(
            0,
            """
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
            """,
        )
        LoadPauseAdFingerprint.logResolved(logger, method)
    }
}
