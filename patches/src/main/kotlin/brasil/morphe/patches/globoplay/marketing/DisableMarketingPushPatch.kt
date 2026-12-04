package brasil.morphe.patches.globoplay.marketing

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_MOBILE
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyVoid
import org.w3c.dom.Element
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("DisableMarketingPushPatch")

private val MARKETING_COMPONENTS = setOf(
    // Urban Airship: push, message center and in-app message UI.
    "com.urbanairship.push.fcm.AirshipFirebaseMessagingService",
    "com.urbanairship.push.NotificationProxyReceiver",
    "com.urbanairship.push.NotificationProxyActivity",
    "com.urbanairship.locale.LocaleChangeReceiver",
    "com.urbanairship.messagecenter.ui.MessageCenterActivity",
    "com.urbanairship.messagecenter.ui.MessageActivity",
    "com.urbanairship.iam.adapter.html.HtmlActivity",
    "com.urbanairship.iam.adapter.fullscreen.FullscreenActivity",
    "com.urbanairship.iam.adapter.modal.ModalActivity",
    "com.urbanairship.android.layout.ui.ModalActivity",
    "com.urbanairship.google.PlayServicesErrorActivity",
    "com.urbanairship.actions.RateAppActivity",
    "com.urbanairship.actions.WalletLoadingActivity",
    // Salesforce Marketing Cloud: init providers, push, jobs and in-app
    // message UI.
    "com.salesforce.marketingcloud.MCInitContentProvider",
    "com.salesforce.marketingcloud.sfmcsdk.SFMCSdkInitContentProvider",
    "com.salesforce.marketingcloud.MCReceiver",
    "com.salesforce.marketingcloud.sfmcsdk.SFMCSdkReceiver",
    "com.salesforce.marketingcloud.MCService",
    "com.salesforce.marketingcloud.sfmcsdk.SFMCSdkJobIntentService",
    "com.salesforce.marketingcloud.NotificationOpenedService",
    "com.salesforce.marketingcloud.messages.push.MCFirebaseMessagingService",
    "com.salesforce.marketingcloud.location.LocationReceiver",
    "com.salesforce.marketingcloud.notifications.PushNotificationActionHandler",
    "com.salesforce.marketingcloud.notifications.NotificationOpenActivity",
    "com.salesforce.marketingcloud.messages.iam.IamModalActivity",
    "com.salesforce.marketingcloud.messages.iam.IamBannerActivity",
    "com.salesforce.marketingcloud.messages.iam.IamFullscreenActivity",
    "com.salesforce.marketingcloud.messages.iam.IamFullImageFillActivity",
    // Kept on purpose: com.salesforce.android.smi.ui.MessagingInappActivity and
    // its UIFileProvider are the app's customer-support chat (Ajuda → "Iniciar
    // atendimento" opens it through the SDK's launcher interface), not
    // marketing; and com.urbanairship.permission.PermissionsActivity is the
    // notification-permission prompt the app's own settings toggle can reach
    // through Airship's permission delegate.
)

private const val AIRSHIP_INITIALIZER_METADATA = "com.urbanairship.AirshipInitializer"

/**
 * Removes Urban Airship and Salesforce Marketing Cloud components from the
 * manifest: init providers, push receivers, job services and the in-app
 * message / message center activities.
 */
internal val marketingSdkManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("<application> not found in AndroidManifest.xml")

            listOf("service", "receiver", "provider", "activity").forEach { tag ->
                val nodes = application.getElementsByTagName(tag)
                var removed = false
                for (i in nodes.length - 1 downTo 0) {
                    val element = nodes.item(i) as Element
                    if (element.getAttribute("android:name") in MARKETING_COMPONENTS) {
                        application.removeChild(element)
                        removed = true
                        logger.info("Removed <$tag android:name=\"${element.getAttribute("android:name")}\"/>")
                    }
                }
                if (!removed) {
                    logger.warning("No marketing <$tag> elements found to remove")
                }
            }

            val metaDataNodes = application.getElementsByTagName("meta-data")
            var removedMetadata = false
            for (i in metaDataNodes.length - 1 downTo 0) {
                val element = metaDataNodes.item(i) as Element
                if (element.getAttribute("android:name") == AIRSHIP_INITIALIZER_METADATA) {
                    (element.parentNode as? Element)?.removeChild(element)
                    removedMetadata = true
                    logger.info("Removed <meta-data android:name=\"$AIRSHIP_INITIALIZER_METADATA\"/>")
                }
            }
            if (!removedMetadata) {
                logger.warning("$AIRSHIP_INITIALIZER_METADATA meta-data not found")
            }
        }
    }
}

/**
 * Stops the marketing push and in-app messaging SDKs (Urban Airship and
 * Salesforce Marketing Cloud).
 *
 * Airship takeOff is left intact: app code calls Airship.* getters that throw
 * "TakeOff must be called first" when it never ran. Instead, the SDK's single
 * request executor is stubbed to fail like an offline network, so the SDK
 * initialises but cannot register channels, fetch remote config, deliver push
 * or show in-app messages. MarketingCloudSdk.init is a no-op: every app-side
 * use goes through requestSdk, which only fires once the SDK is ready — those
 * callbacks are marketing-only (tags, contact keys, push display, in-app
 * messages), so starving them is the point.
 */
@Suppress("unused")
val disableMarketingPushPatch = bytecodePatch(
    name = "Bloquear marketing por push e mensagens no app",
    description = "Bloqueia notificações e mensagens promocionais da Globo dentro " +
        "do app. O app deixa de receber notificações por push, incluindo as que " +
        "não são de marketing.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GLOBOPLAY_MOBILE)

    dependsOn(marketingSdkManifestPatch)

    execute {
        MarketingCloudInitFingerprint.method.also {
            it.returnEarlyVoid()
            MarketingCloudInitFingerprint.logResolved(logger, it)
        }

        AirshipRequestSessionFingerprint.method.also {
            // Return an empty 503 Response — an ordinary server failure the SDK
            // handles with its normal retry path. Throwing instead escapes the
            // coroutine uncaught (RemoteDataRefreshManager crashes).
            it.addInstructions(
                0,
                """
                    new-instance v0, Lcom/urbanairship/http/Response;
                    new-instance v1, Ljava/util/LinkedHashMap;
                    invoke-direct {v1}, Ljava/util/LinkedHashMap;-><init>()V
                    const/4 v2, 0x0
                    const/16 v3, 0x1f7
                    invoke-direct {v0, v3, v2, v2, v1}, Lcom/urbanairship/http/Response;-><init>(ILjava/lang/Object;Ljava/lang/String;Ljava/util/LinkedHashMap;)V
                    new-instance v1, Lcom/urbanairship/http/RequestResult;
                    invoke-direct {v1, v0, v2}, Lcom/urbanairship/http/RequestResult;-><init>(Lcom/urbanairship/http/Response;Z)V
                    return-object v1
                """,
            )
            AirshipRequestSessionFingerprint.logResolved(logger, it)
        }
    }
}
