package brasil.morphe.patches.sbt.marketing

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_MOBILE
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyVoid
import org.w3c.dom.Element
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisablePushNotificationsPatch")

private val COMPONENTS_TO_REMOVE = setOf(
    // The app's own FCM service — builds and shows the notifications.
    "tv.accedo.elevate.app.pushnotifications.PushNotificationService",
    // Firebase's FCM plumbing.
    "com.google.firebase.messaging.FirebaseMessagingService",
    "com.google.firebase.iid.FirebaseInstanceIdReceiver",
)

private val FIREBASE_REGISTRARS_TO_REMOVE = setOf(
    "com.google.firebase.components:com.google.firebase.messaging.ktx.FirebaseMessagingLegacyRegistrar",
    "com.google.firebase.components:com.google.firebase.messaging.FirebaseMessagingKtxRegistrar",
    "com.google.firebase.components:com.google.firebase.messaging.FirebaseMessagingRegistrar",
)

private val METADATA_TO_REMOVE_PREFIX = "com.google.firebase.messaging.default_notification_"

/**
 * Removes the FCM push surface from the manifest: the app's push service,
 * the Firebase messaging service/receiver, the three messaging registrars
 * and the default-notification meta-data.
 */
private val disablePushManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("<application> not found in AndroidManifest.xml")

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

            val metaDataNodes = application.getElementsByTagName("meta-data")
            var removed = 0
            for (i in metaDataNodes.length - 1 downTo 0) {
                val element = metaDataNodes.item(i) as Element
                val name = element.getAttribute("android:name") ?: continue
                if (name in FIREBASE_REGISTRARS_TO_REMOVE ||
                    name.startsWith(METADATA_TO_REMOVE_PREFIX)
                ) {
                    element.parentNode.removeChild(element)
                    removed++
                }
            }
            if (removed == 0) {
                throw PatchException("No FCM registrars/notification meta-data found")
            }
            logger.info("Removed $removed FCM registrars/notification meta-data entries")
        }
    }
}

/**
 * `ElevateViewModel.S(List)` — the only app call into FirebaseMessaging
 * (`subscribeToTopic` per topic). Once the messaging registrars are gone,
 * `getMessaging()` would throw MissingComponentException, which the
 * existing try/catch does not handle — so the method is stubbed instead.
 * Topics are notification channels; nothing else depends on them.
 */
private val TopicSubscribeFingerprint = Fingerprint(
    definingClass = "Ltv/accedo/elevate/app/ElevateViewModel;",
    name = "S",
    returnType = "V",
    parameters = listOf("Ljava/util/List;"),
)

/**
 * Phone build only. The app has no marketing SDK of its own (no Airship or
 * equivalent) — all push goes through Firebase Cloud Messaging, so this
 * removes the whole channel, marketing and otherwise. The TV build has no
 * push components.
 */
@Suppress("unused")
val disablePushNotificationsPatch = bytecodePatch(
    name = "Bloquear notificações por push (celular)",
    description = "O app deixa de receber notificações por push, incluindo " +
        "as promocionais e qualquer outra que o serviço envie.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_MOBILE)

    dependsOn(disablePushManifestPatch)

    execute {
        val method = TopicSubscribeFingerprint.method
        method.returnEarlyVoid()
        TopicSubscribeFingerprint.logResolved(logger, method)
    }
}
