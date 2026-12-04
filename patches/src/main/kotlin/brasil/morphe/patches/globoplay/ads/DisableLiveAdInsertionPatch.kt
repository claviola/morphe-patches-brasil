package brasil.morphe.patches.globoplay.ads

import app.morphe.patcher.patch.bytecodePatch
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_MOBILE
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_TV
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyFalse
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableLiveAdInsertionPatch")

@Suppress("unused")
val disableLiveAdInsertionPatch = bytecodePatch(
    name = "Impedir anúncios inseridos ao vivo",
    description = "Impede que anúncios personalizados sejam inseridos nos canais ao vivo. " +
        "Os comerciais que fazem parte da transmissão de TV continuam aparecendo. " +
        "Na cópia para celular, mantenha ativado para os canais ao vivo tocarem. " +
        "Desative se algum canal ao vivo parar de funcionar.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GLOBOPLAY_TV)
    compatibleWith(COMPATIBILITY_GLOBOPLAY_MOBILE)

    execute {
        // 4.1 Stream DAI flag: report every source as non-DAI.
        VideoResourceHasDaiFingerprint.method.also {
            it.returnEarlyFalse()
            VideoResourceHasDaiFingerprint.logResolved(logger, it)
        }
    }
}
