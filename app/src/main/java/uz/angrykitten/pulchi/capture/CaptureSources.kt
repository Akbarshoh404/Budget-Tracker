package uz.angrykitten.pulchi.capture

/** How a source's notifications are parsed. */
enum class SourceKind {
    /** Payme wallet app. */
    PAYME,
    /** Click (CLICK Evolution) app. */
    CLICK,
    /** Uzum Bank (formerly Kapitalbank / Apelsin) app variants. */
    UZUM,
    /** Another bank app: Humo / Uzcard style push texts. */
    BANK,
    /** An SMS app showing a bank's SMS (Humo / Uzcard SMS-informing). Strict: needs bank-style wording. */
    SMS,
    /** A package the user added by hand: the generic parser, strict like SMS. */
    CUSTOM
}

/** One app whose notifications auto-capture may read (only when the user left it switched on). */
data class CaptureSource(
    val packageName: String,
    val label: String,
    val kind: SourceKind,
    val enabledByDefault: Boolean = true
)

/**
 * The allow-list. Notifications from any other package are ignored before their text is even
 * looked at. Package ids of bank apps change over time (rebrands, regional builds), so the list
 * is configurable: every entry can be switched off and the user can add more packages.
 */
object CaptureSources {

    val known: List<CaptureSource> = listOf(
        CaptureSource("uz.dida.payme", "Payme", SourceKind.PAYME),
        CaptureSource("air.com.ssdsoftwaregroup.clickuz", "Click", SourceKind.CLICK),
        CaptureSource("uz.uzum.bank", "Uzum Bank", SourceKind.UZUM),
        CaptureSource("uz.kapitalbank.android", "Uzum Bank (Kapitalbank)", SourceKind.UZUM),
        CaptureSource("uz.kapitalbank.apelsin", "Apelsin", SourceKind.UZUM),
        CaptureSource("uz.nbu.mobile", "NBU Milliy", SourceKind.BANK),
        CaptureSource("uz.agrobank.mobile", "Agrobank", SourceKind.BANK),
        CaptureSource("uz.hamkorbank.mobile", "Hamkorbank", SourceKind.BANK),
        CaptureSource("uz.tbcbank.mobile", "TBC Bank", SourceKind.BANK),
        CaptureSource("uz.anorbank.mobile", "Anorbank", SourceKind.BANK),
        // Bank SMS (Humo / Uzcard SMS-informing) arrive through the phone's messaging app.
        CaptureSource("com.google.android.apps.messaging", "Messages (bank SMS)", SourceKind.SMS),
        CaptureSource("com.samsung.android.messaging", "Samsung Messages (bank SMS)", SourceKind.SMS),
        CaptureSource("com.android.mms", "Messaging (bank SMS)", SourceKind.SMS)
    )

    private val byPackage = known.associateBy { it.packageName }

    fun find(packageName: String): CaptureSource? = byPackage[packageName]

    /** The source for [packageName] as seen with the user's [disabled] / [custom] settings, or null when not allowed. */
    fun allowed(packageName: String, disabled: Set<String>, custom: Set<String>): CaptureSource? {
        if (packageName in disabled) return null
        byPackage[packageName]?.let { return it }
        return if (packageName in custom) CaptureSource(packageName, packageName, SourceKind.CUSTOM) else null
    }

    /** A plausible Android package id ("uz.bank.app"), for the "add app" field. */
    fun isValidPackageName(text: String): Boolean =
        Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$").matches(text.trim())
}
