package brasil.morphe.patches.globoplay.dev

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_MOBILE
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_TV
import brasil.morphe.patches.shared.logResolved
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("EnablePlayerDevOptionsPatch")

/**
 * TV build only. The player ships a hidden "easter egg" menu (Video ID, Nerd
 * Stats and Latency switches) plus three standalone overlays, each opened by
 * an 8-press DPAD sequence during playback. The detector plugin matches the
 * sequences but checks a remote feature flag before firing — and the flags
 * default to false. This patch forces the flag check result to true inside
 * the detector's fire methods, so the stock sequences work:
 *
 *   Video ID   ← ↑ → → ↑ ← ↓ ←
 *   Nerd Stats → ↓ ← ← ↑ → ↑ →
 *   Latency    ← ↓ → → ↓ ← ↑ ←
 *   Menu       ↓ ← ← ↑ ↓ → ← ↑
 *
 * The sequences are listed in docs/globoplay/hook-map.md.
 * Only the four easter-egg fire methods in the detector class call a
 * `->a(L<enum>;)Z` flag lookup; other flags (ads, DAI, background playback)
 * are not touched.
 */
@Suppress("unused")
val enablePlayerDebugMenuPatch = bytecodePatch(
    name = "Menu secreto de depuração do player (para desenvolvedores)",
    description = "Desativa a trava que esconde o menu de depuração do player. " +
        "Com o patch, sequências de botões do controle remoto inspiradas no " +
        "código Konami abrem o menu durante a reprodução. " +
        "Desativado por padrão.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_GLOBOPLAY_TV)

    execute {
        val classDefs = listOf(
            EasterEggDetectorFingerprint.originalClassDef,
            EasterEggMenuPluginFingerprint.originalClassDef,
        )
        // Each easter-egg site is found by its obfuscated flag-check call
        // `->a(L<flag enum>;)Z` together with the unobfuscated InternalEvent
        // field the method triggers. The detector checks once per sequence and
        // the menu plugin re-checks per overlay: exactly 7 sites today. The
        // exact-count guard makes a future layout change fail loudly instead
        // of silently touching a different flag (ads, DAI, background play).
        var patched = 0
        EASTER_EGG_EVENT_FIELDS.forEach { fieldName ->
            classDefs.forEach { classDef ->
                val match = easterEggCheckFingerprint(fieldName).matchOrNull(classDef)
                    ?: return@forEach
                val mutableMethod = match.method
                val instructions = mutableMethod.implementation!!.instructions.toList()
                var patchedThisMethod = false
                instructions.forEachIndexed { i, instruction ->
                    if (!instruction.opcode.name.startsWith("invoke")) return@forEachIndexed
                    val reference = (instruction as? ReferenceInstruction)?.reference
                        as? MethodReference ?: return@forEachIndexed
                    if (reference.name != "a" || reference.parameterTypes.size != 1 ||
                        reference.returnType != "Z" || i + 1 >= instructions.size ||
                        instructions[i + 1].opcode != Opcode.MOVE_RESULT
                    ) {
                        return@forEachIndexed
                    }
                    val register = (instructions[i + 1] as OneRegisterInstruction).registerA
                    mutableMethod.replaceInstruction(i + 1, "const/4 v$register, 0x1")
                    patchedThisMethod = true
                    patched++
                }
                if (!patchedThisMethod) {
                    throw PatchException(
                        "No easter-egg flag check in ${match.originalMethod.definingClass}->${match.originalMethod.name}",
                    )
                }
            }
        }
        if (patched != 7) {
            throw PatchException("Expected 7 easter-egg flag checks, patched $patched")
        }
    }
}

/**
 * Phone build only. The phone app ships the NerdStats and Latency plugins but
 * not the detector plugin or the hidden menu — no input path ever fires the
 * easter-egg events there. This patch forces the plugins' enabled checks to
 * true so their overlays are shown during playback. There is no in-app
 * toggle: the overlays are always on while this patch is applied.
 */
@Suppress("unused")
val showPlayerStatsOverlayPatch = bytecodePatch(
    name = "Estatísticas do player (para desenvolvedores)",
    description = "Mostra o painel de estatísticas e/ou o indicador de " +
        "latência durante a reprodução. Não há botão para desligar dentro " +
        "do app. Desativado por padrão.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_GLOBOPLAY_MOBILE)

    val overlayOption = stringOption(
        key = "overlay",
        default = "both",
        values = mapOf(
            "Painel de estatísticas" to "stats",
            "Indicador de latência" to "latency",
            "Os dois" to "both",
        ),
        title = "O que mostrar",
        description = "Escolha o que aparece durante a reprodução: o painel " +
            "de estatísticas, o indicador de latência ou os dois.",
        required = true,
    ) { it in setOf("stats", "latency", "both") }

    execute {
        val fingerprints = mutableListOf<Fingerprint>()
        if (overlayOption.value != "latency") fingerprints += NerdStatsEnabledFingerprint
        if (overlayOption.value != "stats") fingerprints += LatencyPluginEnabledFingerprint
        fingerprints.forEach { fingerprint ->
            val method = fingerprint.method
            method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
            fingerprint.logResolved(logger, method)
        }
    }
}
