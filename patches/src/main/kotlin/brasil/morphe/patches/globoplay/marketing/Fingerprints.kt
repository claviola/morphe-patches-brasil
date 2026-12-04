package brasil.morphe.patches.globoplay.marketing

import app.morphe.patcher.Fingerprint

/**
 * Salesforce Marketing Cloud SDK init. Called once inside the app's
 * MobileApplication init lambda with a fully built MarketingCloudConfig.
 */
object MarketingCloudInitFingerprint : Fingerprint(
    definingClass = "Lcom/salesforce/marketingcloud/MarketingCloudSdk;",
    name = "init",
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/salesforce/marketingcloud/MarketingCloudConfig;",
        "Lcom/salesforce/marketingcloud/MarketingCloudSdk\$InitializationListener;",
    ),
)

/**
 * Urban Airship's single request executor: every SDK request (channel
 * registration, named user, remote config, in-app messages, analytics) goes
 * through DefaultRequestSession.execute. Matched by signature only; the method
 * name is obfuscated and changes per release.
 */
object AirshipRequestSessionFingerprint : Fingerprint(
    definingClass = "Lcom/urbanairship/http/DefaultRequestSession;",
    custom = { method, _ ->
        method.returnType == "Ljava/lang/Object;" &&
            method.parameterTypes == listOf(
                "Lcom/urbanairship/http/Request;",
                "Lcom/urbanairship/http/ResponseParser;",
                "Lkotlin/coroutines/Continuation;",
            )
    },
)
