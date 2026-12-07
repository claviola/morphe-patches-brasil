package brasil.morphe.patches.sbt.security

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.mutableClassDefByOrNull
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.encodedValue.MutableStringEncodedValue
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_MOBILE
import brasil.morphe.patches.sbt.shared.Constants.COMPATIBILITY_SBT_TV
import brasil.morphe.patches.shared.logResolved
import brasil.morphe.patches.shared.returnEarlyNull
import brasil.morphe.patches.shared.returnEarlyVoid
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue
import java.util.function.Supplier
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("EnableModifiedBuildPatch")

/**
 * Pairip local signature check. Throws SignatureTamperedException when the
 * installed build's signing certificate does not match the hardcoded stock
 * hash, which kills the app in Application.attachBaseContext.
 */
private val PairipSignatureCheckFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

/**
 * Pairip Play Licensing check. Contacts Play's licensing service on every
 * launch (and on a repeating schedule) and finishes the app with
 * LicenseActivity when the build was not installed by Play.
 */
private val PairipLicenseCheckFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private val PairipStartupLauncherFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    name = "launch",
    returnType = "V",
    parameters = emptyList(),
)

private val PairipVmRunnerClinitFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    name = "<clinit>",
    returnType = "V",
    parameters = emptyList(),
)

private val PairipVmRunnerInvokeFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    name = "invoke",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/String;", "[Ljava/lang/Object;"),
)

private val NetworkReceiverFingerprint = Fingerprint(
    definingClass = "LT3/G\$e;",
    name = "onReceive",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;", "Landroid/content/Intent;"),
    strings = listOf("R9d15fyoOAGtEWkn"),
)

private val restoreDexStream = Supplier {
    checkNotNull(object {}.javaClass.getResourceAsStream("/sbt-phone-restore.dex")) {
        "sbt-phone-restore.dex is missing from patch bundle resources"
    }
}

private fun classConstant(type: String): String = when (type) {
    "Z" -> "sget-object v3, Ljava/lang/Boolean;->TYPE:Ljava/lang/Class;"
    "B" -> "sget-object v3, Ljava/lang/Byte;->TYPE:Ljava/lang/Class;"
    "S" -> "sget-object v3, Ljava/lang/Short;->TYPE:Ljava/lang/Class;"
    "C" -> "sget-object v3, Ljava/lang/Character;->TYPE:Ljava/lang/Class;"
    "I" -> "sget-object v3, Ljava/lang/Integer;->TYPE:Ljava/lang/Class;"
    "J" -> "sget-object v3, Ljava/lang/Long;->TYPE:Ljava/lang/Class;"
    "F" -> "sget-object v3, Ljava/lang/Float;->TYPE:Ljava/lang/Class;"
    "D" -> "sget-object v3, Ljava/lang/Double;->TYPE:Ljava/lang/Class;"
    else -> "const-class v3, $type"
}

private fun addClinit(type: String, registerCount: Int, body: String) {
    val cls = mutableClassDefBy(type)
    check(cls.methods.none { it.name == "<clinit>" }) { "Unexpected existing initializer: $type" }
    val method = MutableMethod(
        ImmutableMethod(
            type,
            "<clinit>",
            emptyList(),
            "V",
            AccessFlags.STATIC.value or AccessFlags.CONSTRUCTOR.value,
            null,
            null,
            ImmutableMethodImplementation(registerCount, emptyList(), emptyList(), emptyList()),
        ),
    )
    method.addInstructions(0, body)
    check(cls.methods.add(method)) { "Duplicate initializer: $type" }
}

private fun replaceMethod(
    definingClass: String,
    name: String,
    parameters: List<String>,
    returnType: String,
    accessFlags: Int,
    registerCount: Int,
    body: String,
) {
    val cls = mutableClassDefBy(definingClass)
    val oldMethod = cls.methods.first { it.name == name && it.parameterTypes == parameters }
    val newMethod = MutableMethod(
        ImmutableMethod(
            definingClass,
            name,
            oldMethod.parameters,
            returnType,
            accessFlags,
            null,
            null,
            ImmutableMethodImplementation(registerCount, emptyList(), emptyList(), emptyList()),
        ),
    )
    newMethod.addInstructions(0, body)
    check(cls.methods.remove(oldMethod))
    check(cls.methods.add(newMethod))
}

private const val DESCRIPTION = "Desativa a verificação local de integridade " +
    "do app (Pairip), que impede a execução de builds modificados. Sem este " +
    "patch, qualquer build do SBT+ com patches fecha ao abrir."

private const val DESCRIPTION_SUFFIX =
    "Não altera conteúdo, login nem streams; só permite que o app modificado execute."

/**
 * Enabling patch for the TV build. Neutralises Pairip's local signature and
 * license checks, startup launcher, and native VM runner so libpairipcore.so
 * is never loaded and does not fault on modified builds.
 */
@Suppress("unused")
val enableModifiedBuildTvPatch = bytecodePatch(
    name = "Permitir versão modificada (Android TV)",
    description = "$DESCRIPTION $DESCRIPTION_SUFFIX",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_TV)

    execute {
        listOf(
            PairipSignatureCheckFingerprint,
            PairipLicenseCheckFingerprint,
            PairipStartupLauncherFingerprint,
            PairipVmRunnerClinitFingerprint,
        ).forEach { fingerprint ->
            val method = fingerprint.method
            method.returnEarlyVoid()
            fingerprint.logResolved(logger, method)
        }
        PairipVmRunnerInvokeFingerprint.method.also {
            it.returnEarlyNull()
            PairipVmRunnerInvokeFingerprint.logResolved(logger, it)
        }
    }
}

/**
 * Enabling patch for the phone build. Restores stripped string constants into
 * static fields, injects the generated dispatcher DEX with reflective lifecycle
 * hooks, rewrites the network receiver callback, and stubs the native VM and
 * license checks so the app starts without libpairipcore.
 */
@Suppress("unused")
val enableModifiedBuildMobilePatch = bytecodePatch(
    name = "Permitir versão modificada (celular)",
    description = "$DESCRIPTION $DESCRIPTION_SUFFIX",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SBT_MOBILE)

    extendWithAll { listOf(restoreDexStream) }

    execute {
        // 1. Restore static String vault fields
        var restoredStrings = 0
        SbtStartupRestoreData.strings.forEach { (type, fields) ->
            val cls = mutableClassDefByOrNull(type) ?: return@forEach
            fields.forEach { (name, value) ->
                val field = cls.fields.firstOrNull { it.name == name }
                if (field != null) {
                    field.initialValue = MutableStringEncodedValue(ImmutableStringEncodedValue(value))
                    restoredStrings++
                }
            }
        }
        logger.info("Restored $restoredStrings static string fields across vault classes")

        // 2. Restore reflective Method dispatchers via <clinit> on holder classes
        SbtStartupRestoreData.methods.forEach { (holder, entries) ->
            val body = buildString {
                entries.forEach { entry ->
                    append("const-class v0, ${entry.targetClass}\n")
                    append("const-string v1, \"${entry.methodName}\"\n")
                    append("const/4 v2, 0x${entry.paramTypes.size.toString(16)}\n")
                    append("new-array v2, v2, [Ljava/lang/Class;\n")
                    entry.paramTypes.forEachIndexed { index, paramType ->
                        append(classConstant(paramType)).append('\n')
                        append("const/4 v4, 0x${index.toString(16)}\n")
                        append("aput-object v3, v2, v4\n")
                    }
                    append("invoke-virtual {v0, v1, v2}, Ljava/lang/Class;->getDeclaredMethod(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;\n")
                    append("move-result-object v0\n")
                    append("sput-object v0, $holder->${entry.field}:Ljava/lang/reflect/Method;\n")
                }
                append("return-void")
            }
            addClinit(holder, 5, body)
            logger.info("Added <clinit> method dispatcher to $holder (${entries.size} methods)")
        }

        // 3. Stub integrity, license and native VM runner
        PairipSignatureCheckFingerprint.method.also {
            it.returnEarlyVoid()
            PairipSignatureCheckFingerprint.logResolved(logger, it)
        }
        PairipLicenseCheckFingerprint.method.also {
            it.returnEarlyVoid()
            PairipLicenseCheckFingerprint.logResolved(logger, it)
        }
        PairipStartupLauncherFingerprint.method.also {
            it.returnEarlyVoid()
            PairipStartupLauncherFingerprint.logResolved(logger, it)
        }
        PairipVmRunnerClinitFingerprint.method.also {
            it.returnEarlyVoid()
            PairipVmRunnerClinitFingerprint.logResolved(logger, it)
        }
        PairipVmRunnerInvokeFingerprint.method.also {
            it.returnEarlyNull()
            PairipVmRunnerInvokeFingerprint.logResolved(logger, it)
        }

        // 4. Reconstruct network receiver callback (T3.G$e.onReceive) without VMRunner
        val netMethod = NetworkReceiverFingerprint.method
        replaceMethod(
            definingClass = "LT3/G\$e;",
            name = "onReceive",
            parameters = listOf("Landroid/content/Context;", "Landroid/content/Intent;"),
            returnType = "V",
            accessFlags = netMethod.accessFlags,
            registerCount = 5,
            body = """
                iget-object v0, p0, LT3/G${'$'}e;->a:LT3/G;
                invoke-static {v0}, LT3/G;->b(LT3/G;)Ljava/util/concurrent/Executor;
                move-result-object v0
                new-instance v1, LT3/L;
                invoke-direct {v1, p0, p1}, LT3/L;-><init>(LT3/G${'$'}e;Landroid/content/Context;)V
                invoke-interface {v0, v1}, Ljava/util/concurrent/Executor;->execute(Ljava/lang/Runnable;)V
                return-void
            """.trimIndent(),
        )
        NetworkReceiverFingerprint.logResolved(logger, netMethod)
    }
}

