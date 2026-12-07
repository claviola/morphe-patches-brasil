package brasil.morphe.patches.sbt.telemetry

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_MOBILE
import brasil.morphe.patches.shared.logResolved
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableTelemetryPatch")

/**
 * Firebase components that exist only to collect telemetry. Kept on purpose:
 * remoteconfig (product feature flags), auth (login), messaging (push),
 * installations/common/datatransport (shared Firebase plumbing other
 * components need).
 */
private val FIREBASE_REGISTRARS_TO_REMOVE = setOf(
    "com.google.firebase.components:com.google.firebase.crashlytics.ktx.FirebaseCrashlyticsKtxRegistrar",
    "com.google.firebase.components:com.google.firebase.crashlytics.FirebaseCrashlyticsKtxRegistrar",
    "com.google.firebase.components:com.google.firebase.crashlytics.CrashlyticsRegistrar",
    "com.google.firebase.components:com.google.firebase.analytics.ktx.FirebaseAnalyticsLegacyRegistrar",
    "com.google.firebase.components:com.google.firebase.analytics.connector.internal.AnalyticsConnectorRegistrar",
    "com.google.firebase.components:com.google.firebase.perf.ktx.FirebasePerfLegacyRegistrar",
    "com.google.firebase.components:com.google.firebase.perf.FirebasePerfKtxRegistrar",
    "com.google.firebase.components:com.google.firebase.perf.FirebasePerfRegistrar",
    "com.google.firebase.components:com.google.firebase.sessions.FirebaseSessionsRegistrar",
    "com.google.firebase.components:com.google.firebase.abt.component.AbtRegistrar",
)

private val COMPONENTS_TO_REMOVE = setOf(
    "com.google.android.gms.measurement.AppMeasurementService",
    "com.google.android.gms.measurement.AppMeasurementJobService",
    "com.google.android.gms.measurement.AppMeasurementReceiver",
)

private val PERMISSIONS_TO_REMOVE = setOf(
    "com.google.android.gms.permission.AD_ID",
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
    "android.permission.ACCESS_ADSERVICES_AD_ID",
    "android.permission.ACCESS_ADSERVICES_TOPICS",
    "android.permission.AD_SERVICES_CONFIG",
)

/**
 * Manifest edits for the phone build:
 *  - strips every `io.sentry.*` meta-data entry, which disables Sentry's
 *    auto-init (no DSN, no init);
 *  - drops the telemetry-only Firebase registrars from
 *    ComponentDiscoveryService, so Crashlytics/Analytics/Perf/Sessions never
 *    start;
 *  - removes the Google Analytics measurement service/receiver/job service;
 *  - removes the ad-id / adservices permissions.
 */
private val disableTelemetryManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("<application> not found in AndroidManifest.xml")

            // Sentry meta-data (any io.sentry.* name) and telemetry Firebase
            // registrars live under <application> and under the
            // ComponentDiscoveryService <service>.
            val metaDataNodes = application.getElementsByTagName("meta-data")
            var sentryRemoved = 0
            var registrarRemoved = 0
            for (i in metaDataNodes.length - 1 downTo 0) {
                val element = metaDataNodes.item(i) as Element
                val name = element.getAttribute("android:name") ?: continue
                when {
                    name.startsWith("io.sentry.") -> {
                        element.parentNode.removeChild(element)
                        sentryRemoved++
                    }
                    name in FIREBASE_REGISTRARS_TO_REMOVE -> {
                        element.parentNode.removeChild(element)
                        registrarRemoved++
                    }
                }
            }
            if (sentryRemoved == 0) {
                throw PatchException("No io.sentry.* meta-data found in AndroidManifest.xml")
            }
            logger.info("Removed $sentryRemoved io.sentry.* meta-data entries")
            if (registrarRemoved != FIREBASE_REGISTRARS_TO_REMOVE.size) {
                throw PatchException(
                    "Expected ${FIREBASE_REGISTRARS_TO_REMOVE.size} telemetry Firebase " +
                        "registrars, removed $registrarRemoved",
                )
            }
            logger.info("Removed $registrarRemoved telemetry Firebase registrars")

            listOf("service", "receiver").forEach { tag ->
                val nodes = application.getElementsByTagName(tag)
                for (i in nodes.length - 1 downTo 0) {
                    val element = nodes.item(i) as Element
                    if (element.getAttribute("android:name") in COMPONENTS_TO_REMOVE) {
                        application.removeChild(element)
                        logger.info("Removed <$tag android:name=\"${element.getAttribute("android:name")}\"/>")
                    }
                }
            }

            val manifest = document.documentElement
            val permissions = manifest.getElementsByTagName("uses-permission")
            var removedCount = 0
            for (i in permissions.length - 1 downTo 0) {
                val element = permissions.item(i) as Element
                if (element.getAttribute("android:name") in PERMISSIONS_TO_REMOVE) {
                    manifest.removeChild(element)
                    removedCount++
                }
            }
            logger.info("Removed $removedCount ad/adservices permissions")
        }
    }
}

/**
 * The lambda that registers every analytics adapter (log, Firebase
 * Analytics, comScore, AppsFlyer and the NPAW adapter) into the app's
 * analytics dispatcher during ElevateApplication.onCreate. The method name
 * is obfuscated (`b`), so the fingerprint anchors on the intact class name
 * plus the intact `->i()`/`->k()` AppInfo/DeviceInfo calls it makes to
 * configure the dispatcher. Stubbing it means no adapter is ever created,
 * so AppsFlyer.start and comScore's publisher config are never called
 * either.
 */
private val AnalyticsAdaptersFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/elevate/app/ElevateApplication\$b;",
    name = "b",
    returnType = "Lkotlin/Unit;",
    parameters = listOf("L", "L"),
    filters = listOf(
        methodCall(
            smali = "Ltv/accedo/elevate/app/ElevateApplication;->" +
                "i()Ltv/accedo/elevate/domain/model/device/AppInfo;",
        ),
        methodCall(
            smali = "Ltv/accedo/elevate/app/ElevateApplication;->" +
                "k()Ltv/accedo/elevate/domain/model/device/DeviceInfo;",
        ),
    ),
)

/**
 * `p190jf.a.a(AnalyticsOptions)` — the NPAW options builder the players use.
 * Its first statement is `analyticsOptions.setEnabled(true)`. The class and
 * method names are obfuscated, so the fingerprint anchors on the intact
 * `AnalyticsOptions.setEnabled` call and the "[NPAW] deviceId=" log string
 * present only in this method. The execute step rewrites the boolean
 * argument to false, leaving the plugin built but permanently disabled —
 * the safest kill, since adapter classes hold references to the built
 * plugin.
 */
private val NpawOptionsFingerprint = Fingerprint(
    strings = listOf("[NPAW] deviceId="),
    filters = listOf(
        methodCall(
            smali = "Lcom/npaw/core/options/AnalyticsOptions;->setEnabled(Z)V",
        ),
    ),
)

private const val NPAW_SET_ENABLED =
    "Lcom/npaw/core/options/AnalyticsOptions;->setEnabled(Z)V"

/**
 * Phone build only. Disables the full telemetry surface found in the mobile
 * app: Firebase (Crashlytics, Analytics, Perf, Sessions, A/B) and Sentry via
 * the manifest, and the Accedo analytics-adapter layer plus the NPAW video
 * plugin via bytecode.
 */
@Suppress("unused")
val disableTelemetryPatch = bytecodePatch(
    name = "Bloquear telemetria e rastreadores (celular)",
    description = "Desativa o envio de dados de uso e erro: Firebase, " +
        "Sentry, AppsFlyer, comScore e o plugin NPAW de analíticos de vídeo.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_MOBILE)

    dependsOn(disableTelemetryManifestPatch)

    execute {
        val adapterMethod = AnalyticsAdaptersFingerprint.method
        adapterMethod.addInstructions(
            0,
            """
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
            """,
        )
        AnalyticsAdaptersFingerprint.logResolved(logger, adapterMethod)

        val npawMethod = NpawOptionsFingerprint.method
        val instructions = npawMethod.implementation!!.instructions.toList()
        val setEnabledIndex = instructions.indexOfFirst { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? MethodReference)
                ?.toString() == NPAW_SET_ENABLED
        }
        if (setEnabledIndex < 0) {
            throw PatchException("AnalyticsOptions.setEnabled not found in ${npawMethod.definingClass}->${npawMethod.name}")
        }
        val boolRegister = (instructions[setEnabledIndex] as FiveRegisterInstruction).registerD
        val constIndex = instructions.subList(0, setEnabledIndex).indexOfLast { instruction ->
            instruction.opcode.name.startsWith("const") &&
                (instruction as? OneRegisterInstruction)?.registerA == boolRegister
        }
        if (constIndex < 0) {
            throw PatchException("const writing the setEnabled argument not found")
        }
        npawMethod.replaceInstruction(
            constIndex,
            if (boolRegister < 16) "const/4 v$boolRegister, 0x0" else "const/16 v$boolRegister, 0x0",
        )
        NpawOptionsFingerprint.logResolved(logger, npawMethod)
    }
}
