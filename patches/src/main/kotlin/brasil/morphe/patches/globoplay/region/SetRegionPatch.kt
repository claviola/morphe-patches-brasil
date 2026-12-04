package brasil.morphe.patches.globoplay.region

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Option
import app.morphe.patcher.patch.OptionException
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_MOBILE
import brasil.morphe.patches.globoplay.shared.Constants.COMPATIBILITY_GLOBOPLAY_TV
import brasil.morphe.patches.shared.logResolved
import com.android.tools.smali.dexlib2.AccessFlags
import java.util.logging.Logger

private val logger: Logger = Logger.getLogger("SetRegionPatch")

/**
 * Hook map 10.1 — repository method that chooses between the coordinate-aware
 * affiliates endpoint and the by-IP fallback.
 */
object SecurityRepositoryAffiliateFingerprint : Fingerprint(
    definingClass = "Lcom/globo/globotv/repository/security/SecurityRepository;",
    name = "affiliate",
    returnType = "Lio/reactivex/rxjava3/core/m;",
    parameters = listOf("Ljava/lang/Double;", "Ljava/lang/Double;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

/**
 * Hook map 10.2 — player-plugin method whose result is serialized as lat/long
 * in the playback video-session request.
 */
object IdPluginGetLocationFingerprint : Fingerprint(
    definingClass = "Lcom/globo/video/player/plugin/container/IdPlugin;",
    name = "getLocation",
    returnType = "Lcom/globo/video/sdk/service/params/Location;",
    parameters = listOf(),
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
)

/**
 * Formats the raw IEEE754 bits of a double as a smali long literal. For negative
 * long values this uses the canonical sign-plus-magnitude hexadecimal form emitted
 * by baksmali (for example -0x3fc917dbf487fcb9L), because an unsigned hexadecimal
 * long above 0x7fffffffffffffff is not accepted as a positive decimal/hex literal.
 */
private fun Double.toSmaliWideLiteral(): String {
    val bits = java.lang.Double.doubleToRawLongBits(this)
    return when {
        bits >= 0L -> "0x${java.lang.Long.toHexString(bits)}L"
        bits == Long.MIN_VALUE -> "-0x8000000000000000L"
        else -> "-0x${java.lang.Long.toHexString(-bits)}L"
    }
}

private fun isValidCoordinatePair(value: String): Boolean {
    val parts = value.split(',')
    if (parts.size != 2) return false
    val latitude = parts[0].toDoubleOrNull()
    val longitude = parts[1].toDoubleOrNull()
    return latitude != null && latitude in -90.0..90.0 &&
        longitude != null && longitude in -180.0..180.0
}

private fun parseRegionCoordinates(value: String, option: Option<String>): Pair<Double, Double> {
    val parts = value.split(',')
    if (parts.size != 2) {
        throw OptionException.ValueValidationException(value, option)
    }

    val latitude = parts[0].toDoubleOrNull()
    val longitude = parts[1].toDoubleOrNull()
    if (latitude == null || latitude !in -90.0..90.0 ||
        longitude == null || longitude !in -180.0..180.0
    ) {
        throw OptionException.ValueValidationException(value, option)
    }

    return latitude to longitude
}

/**
 * SecurityRepository.affiliate has .locals 2 in the target build, so v0/v1 are
 * free at method entry. Box the latitude and longitude as java.lang.Double and
 * overwrite both reference parameters before the original null checks run.
 */
private fun MutableMethod.overwriteAffiliateCoordinateParameters(latitude: Double, longitude: Double) {
    if ((implementation?.registerCount ?: 0) < 5) {
        throw PatchException("SecurityRepository.affiliate does not have the expected v0/v1 free registers")
    }

    addInstructions(
        0,
        """
            const-wide v0, ${latitude.toSmaliWideLiteral()}
            invoke-static {v0, v1}, Ljava/lang/Double;->valueOf(D)Ljava/lang/Double;
            move-result-object p1
            const-wide v0, ${longitude.toSmaliWideLiteral()}
            invoke-static {v0, v1}, Ljava/lang/Double;->valueOf(D)Ljava/lang/Double;
            move-result-object p2
        """,
    )
}

/**
 * IdPlugin.getLocation has .locals 6 in the target build, so v0..v5 are free at
 * method entry. Construct and return Location(latitude, longitude) directly.
 * Both doubles are wide values, so the invoke-direct register list must include
 * v2/v3 and v4/v5, not only their low halves.
 */
private fun MutableMethod.returnFixedPlayerLocation(latitude: Double, longitude: Double) {
    if ((implementation?.registerCount ?: 0) < 7) {
        throw PatchException("IdPlugin.getLocation does not have the expected v0..v5 free registers")
    }

    addInstructions(
        0,
        """
            new-instance v0, Lcom/globo/video/sdk/service/params/Location;
            const-wide v2, ${latitude.toSmaliWideLiteral()}
            const-wide v4, ${longitude.toSmaliWideLiteral()}
            invoke-direct {v0, v2, v3, v4, v5}, Lcom/globo/video/sdk/service/params/Location;-><init>(DD)V
            return-object v0
        """,
    )
}

@Suppress("unused")
val setRegionPatch = bytecodePatch(
    name = "Escolher região",
    description = "Escolhe qual afiliada regional da Globo você recebe, com o canal local, " +
        "as notícias e a programação dela, em vez da que a Globo escolheria pela sua conexão.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_GLOBOPLAY_TV)
    compatibleWith(COMPATIBILITY_GLOBOPLAY_MOBILE)

    val regionOption = stringOption(
        key = "region",
        default = DEFAULT_REGION_VALUE,
        values = REGION_OPTION_VALUES,
        title = "Afiliada regional",
        description = "Escolha uma afiliada da lista ou digite a localização como latitude,longitude.",
        required = true,
    ) {
        it != null && (it in REGION_OPTION_VALUES.values || isValidCoordinatePair(it))
    }

    execute {
        val (latitude, longitude) = parseRegionCoordinates(regionOption.value!!, regionOption)

        logger.info("Set region using latitude=$latitude longitude=$longitude")

        // 10.1 Affiliate lookup used by EPG, broadcast, search, offers and other callers.
        SecurityRepositoryAffiliateFingerprint.method.also {
            it.overwriteAffiliateCoordinateParameters(latitude, longitude)
            SecurityRepositoryAffiliateFingerprint.logResolved(logger, it)
        }

        // 10.2 Location sent in the playback video-session request.
        IdPluginGetLocationFingerprint.method.also {
            it.returnFixedPlayerLocation(latitude, longitude)
            IdPluginGetLocationFingerprint.logResolved(logger, it)
        }
    }
}
