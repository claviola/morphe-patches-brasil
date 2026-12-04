package brasil.morphe.patches.globoplay.dev

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * The player's easter-egg detector plugin (TV build only). Its class is
 * obfuscated but registers itself under the stable plugin name
 * "easterEggDetectorPlugin".
 */
internal val EasterEggDetectorFingerprint = Fingerprint(
    strings = listOf("easterEggDetectorPlugin"),
)

/**
 * The hidden easter-egg menu plugin (TV build only), registered under the
 * stable name "EasterEggMenuPlugin". It re-checks the remote feature flags
 * before showing the Video-ID / NerdStats / Latency overlays.
 */
internal val EasterEggMenuPluginFingerprint = Fingerprint(
    strings = listOf("EasterEggMenuPlugin"),
)

/**
 * A method that reads one easter-egg InternalEvent field and calls the
 * obfuscated flag check `->a(L<flag enum>;)Z` right before it. Each of the
 * four events has exactly one such method in the detector plugin; the menu
 * plugin has one per overlay it can show. The InternalEvent class is not
 * obfuscated, so the field name is a stable anchor.
 */
internal fun easterEggCheckFingerprint(fieldName: String) = Fingerprint(
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: return@Fingerprint false
        var readsField = false
        var callsFlagCheck = false
        instructions.forEach { instruction ->
            (((instruction as? ReferenceInstruction)?.reference as? FieldReference)
                ?.takeIf {
                    it.definingClass == "Lcom/globo/video/player/base/InternalEvent;" &&
                        it.name == fieldName
                })?.let { readsField = true }
            (((instruction as? ReferenceInstruction)?.reference as? MethodReference)
                ?.takeIf {
                    it.name == "a" && it.parameterTypes.size == 1 && it.returnType == "Z"
                })?.let { callsFlagCheck = true }
        }
        readsField && callsFlagCheck
    },
)

internal val EASTER_EGG_EVENT_FIELDS = listOf(
    "DID_RECEIVE_VIDEOID_EASTER_EGG",
    "DID_RECEIVE_NERD_STATS_EASTER_EGG",
    "DID_RECEIVE_LATENCY_EASTER_EGG",
    "DID_RECEIVE_EASTER_EGG_MENU",
)

/**
 * Phone build only: the unobfuscated checks that decide whether the NerdStats
 * and Latency overlay plugins are enabled during playback.
 */
internal val NerdStatsEnabledFingerprint = Fingerprint(
    name = "isNerdStatsEnabled",
    returnType = "Z",
)

internal val LatencyPluginEnabledFingerprint = Fingerprint(
    name = "isLatencyPluginEnabled",
    returnType = "Z",
)
