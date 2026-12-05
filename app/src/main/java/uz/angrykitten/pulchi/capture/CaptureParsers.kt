package uz.angrykitten.pulchi.capture

import uz.angrykitten.pulchi.data.fx.FxCurrencies
import java.util.Locale

/** What a parser extracted from one notification. [amountMinor] is major × 100. */
data class ParsedPayment(
    val amountMinor: Long,
    /** Wallet-style currency symbol: "UZS", "$", "€", "₽", "₸". */
    val currency: String,
    val merchant: String,
    val cardLast4: String?,
    val direction: CaptureDirection
)

/** One amount + currency found in the text. */
internal data class AmountHit(
    val start: Int,
    val end: Int,
    val minor: Long,
    val currency: String,
    /** '+' / '-' written right before the amount, if any. */
    val sign: Char?
)

/**
 * Pure, on-device parsers for Uzbek bank / payment-app notifications (RU / UZ / EN).
 *
 * The raw text only lives in memory for the duration of [parse]; callers store the returned
 * [ParsedPayment] fields and nothing else.
 */
object CaptureParsers {

    /**
     * Parses one notification of [source]. [title] / [text] are the notification's title and
     * (big) text. Returns null for anything that is not a completed card payment: OTP / codes,
     * declined payments, promos, balance-only messages, or no amount.
     */
    fun parse(source: CaptureSource, title: String, text: String): ParsedPayment? = when (source.kind) {
        SourceKind.PAYME -> parseApp(title, text, appWords = setOf("payme", "пейми"))
        SourceKind.CLICK -> parseApp(title, text, appWords = setOf("click", "клик", "click evolution", "click up"))
        SourceKind.UZUM -> parseApp(title, text, appWords = setOf("uzum", "uzum bank", "kapitalbank", "apelsin", "узум"))
        SourceKind.BANK -> parseGeneric(title, text, strict = false, appWords = setOf(entryWord(source.label)))
        SourceKind.SMS, SourceKind.CUSTOM -> parseGeneric(title, text, strict = true, appWords = emptySet())
    }

    /** Convenience for tests / unknown packages: generic, strict parsing. */
    fun parseGeneric(title: String, text: String): ParsedPayment? = parseGeneric(title, text, strict = true, appWords = emptySet())

    // ───────────────────────── Per-app ─────────────────────────

    /**
     * Payment apps (Payme / Click / Uzum) show short pushes: the title is often the app name, a
     * status ("Оплата прошла успешно") or the merchant; the text holds amount + merchant.
     */
    private fun parseApp(title: String, text: String, appWords: Set<String>): ParsedPayment? =
        parseGeneric(title, text, strict = false, appWords = appWords)

    // ───────────────────────── Generic core ─────────────────────────

    internal fun parseGeneric(title: String, text: String, strict: Boolean, appWords: Set<String>): ParsedPayment? {
        val full = listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
        if (full.isBlank()) return null
        val norm = normalize(full)
        if (Reject.containsMatchIn(norm)) return null

        val hits = findAmounts(full)
        if (hits.isEmpty()) return null
        val payment = pickPayment(full, hits) ?: return null

        val debitAt = firstIndex(norm, DebitWords)
        val creditAt = firstIndex(norm, CreditWords)
        val card = cardLast4(full)
        // SMS / unknown senders: must read like a bank message, not a chat ("50 000 so'm berdim").
        if (strict && debitAt < 0 && creditAt < 0 && payment.sign == null) return null
        if (strict && card == null && !BankMarkers.containsMatchIn(norm) && payment.sign == null) return null

        val direction = when {
            payment.sign == '+' -> CaptureDirection.CREDIT
            payment.sign == '-' || payment.sign == '−' -> CaptureDirection.DEBIT
            creditAt >= 0 && (debitAt < 0 || creditAt < debitAt) ->
                // "Пополнение баланса телефона" in a payment app is paying the operator.
                if (TopUpPayment.containsMatchIn(norm)) CaptureDirection.DEBIT else CaptureDirection.CREDIT
            else -> CaptureDirection.DEBIT
        }

        val merchant = merchantFrom(text, appWords).ifEmpty { merchantFrom(title, appWords) }
        return ParsedPayment(
            amountMinor = payment.minor,
            currency = payment.currency,
            merchant = merchant,
            cardLast4 = card,
            direction = direction
        )
    }

    /** The paid amount: the first hit that is not a balance / fee / cashback-limit figure. */
    private fun pickPayment(full: String, hits: List<AmountHit>): AmountHit? {
        var prevEnd = 0
        for (hit in hits) {
            val from = maxOf(prevEnd, lastBoundary(full, hit.start))
            val before = normalize(full.substring(from.coerceAtMost(hit.start), hit.start))
            prevEnd = hit.end
            val isBalance = BalanceWords.containsMatchIn(before) && !TopUpWords.containsMatchIn(before)
            val isFee = FeeWords.containsMatchIn(before)
            if (!isBalance && !isFee && hit.minor > 0L) return hit
        }
        return null
    }

    /** Start of the clause [index] is in: after the last ',' ';' newline or sentence-ending ". ". */
    private fun lastBoundary(text: String, index: Int): Int {
        var i = index - 1
        while (i >= 0) {
            val c = text[i]
            if (c == ',' || c == ';' || c == '\n' || c == '|') {
                // A comma inside a number ("45,000") is not a boundary.
                val digitBefore = i > 0 && text[i - 1].isDigit()
                val digitAfter = i + 1 < text.length && text[i + 1].isDigit()
                if (!(c == ',' && digitBefore && digitAfter)) return i + 1
            }
            if (c == '.' && i + 1 < text.length && text[i + 1] == ' ' && i > 0 && !text[i - 1].isDigit()) return i + 1
            i--
        }
        return 0
    }

    // ───────────────────────── Amounts ─────────────────────────

    private const val NUM = """(\d{1,3}(?:[   .,'’]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)"""
    private const val CUR =
        """(UZS|uzs|so['‘’ʻʼ`]?m(?:ga|dan|lik)?|сўм|сум|sum|som|USD|usd|US\$|\$|долл(?:\.|ар[а-я]*)?|dollar[s]?|EUR|eur|€|евро|RUB|rub|₽|руб(?:\.|л[а-я]*)?|KZT|₸)"""
    // A sign only counts when written right against the amount ("-45 000"), not a dash separator.
    private val NumThenCur = Regex("""(?u)([+\-−])?(?<![\d.,])$NUM\s?$CUR(?![\p{L}])""", RegexOption.IGNORE_CASE)
    private val CurThenNum = Regex("""(?u)([+\-−])?(?<![\p{L}])$CUR\s?([+\-−])?$NUM(?![\d])""", RegexOption.IGNORE_CASE)

    internal fun findAmounts(text: String): List<AmountHit> {
        val out = mutableListOf<AmountHit>()
        NumThenCur.findAll(text).forEach { m ->
            val minor = parseNumber(m.groupValues[2]) ?: return@forEach
            val cur = currencyOf(m.groupValues[3]) ?: return@forEach
            out += AmountHit(m.range.first, m.range.last + 1, minor, cur, m.groupValues[1].firstOrNull())
        }
        CurThenNum.findAll(text).forEach { m ->
            val minor = parseNumber(m.groupValues[4]) ?: return@forEach
            val cur = currencyOf(m.groupValues[2]) ?: return@forEach
            val sign = m.groupValues[1].firstOrNull() ?: m.groupValues[3].firstOrNull()
            out += AmountHit(m.range.first, m.range.last + 1, minor, cur, sign)
        }
        // Overlapping hits ("UZS 45 000 UZS"): keep the earliest, then the longest.
        val sorted = out.sortedWith(compareBy<AmountHit> { it.start }.thenByDescending { it.end })
        val result = mutableListOf<AmountHit>()
        for (h in sorted) if (result.none { h.start < it.end && it.start < h.end }) result += h
        return result
    }

    /**
     * "45 000,00" / "45,000" / "45.000,50" / "12.50" / "1 250 000" → minor units (× 100).
     * A final '.' or ',' followed by 1–2 digits is the decimal point; every other separator groups.
     */
    internal fun parseNumber(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val lastSep = s.indexOfLast { it == '.' || it == ',' }
        val (intPart, frac) = if (lastSep >= 0 && s.length - lastSep - 1 in 1..2) {
            s.substring(0, lastSep) to s.substring(lastSep + 1)
        } else s to ""
        val digits = intPart.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 13) return null
        val major = digits.toLong()
        val minor = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 10
            else -> frac.toLong()
        }
        return major * 100 + minor
    }

    internal fun currencyOf(token: String): String? {
        val t = token.lowercase(Locale.ROOT).replace(Regex("[‘’ʻʼ`]"), "'")
        FxCurrencies.find(t)?.let { return it.symbol }
        return when {
            t.startsWith("so") || t == "сум" || t == "сўм" || t == "sum" -> "UZS"
            t == "us$" || t.startsWith("долл") || t.startsWith("dollar") -> "$"
            t == "евро" -> "€"
            t.startsWith("руб") -> "₽"
            else -> null
        }
    }

    // ───────────────────────── Card ─────────────────────────

    private val MaskedCard = Regex("""(?:[*•]+|[xX]{2,}|\.{2,}|…)\s?(\d{4})(?!\d)""")
    private val NamedCard = Regex(
        """(?:karta|kartasi|карт[аеыу]|card|humo|uzcard|visa|mastercard)\s*[:№#]?\s*(\d{4})(?![\d*•])""",
        RegexOption.IGNORE_CASE
    )

    internal fun cardLast4(text: String): String? =
        MaskedCard.find(text)?.groupValues?.get(1) ?: NamedCard.find(text)?.groupValues?.get(1)

    // ───────────────────────── Merchant ─────────────────────────

    private val LabeledMerchant = Regex(
        """(?:merchant|продавец|получатель|магазин|место|торговая точка|mag(?:azin)?|do['‘’ʻ]?kon|qabul qiluvchi|oluvchi|recipient|payee|at|pokupka|oplata|spisanie|xarid|to['‘’ʻ]?lov|покупка|оплата|списание|platezh|платеж|платёж|perevod|перевод|popolnenie|пополнение|zachislenie|зачисление|o['‘’ʻ]?tkazma|otpravitel|отправитель|from|ot|от)\s*[:\-–—]\s*([^\n,;|]+)""",
        RegexOption.IGNORE_CASE
    )
    /** "в Korzinka", "at KFC", "на Beeline" — the place starts with a capital or a quote. */
    private val PrepositionMerchant = Regex("""(?:^|\s)(?:в|at|на|in)\s+(["«“]?[A-ZА-ЯЁЎҚҒҲ][^\n,;|]*)""")
    private val UpperRun = Regex("""[A-ZА-ЯЁЎҚҒҲ0-9][A-ZА-ЯЁЎҚҒҲ0-9&'’.\-]*(?:[ >/][A-ZА-ЯЁЎҚҒҲ0-9&'’.\-]+)*""")

    private val DateTime = Regex("""\d{1,2}[./-]\d{1,2}(?:[./-]\d{2,4})?|\d{1,2}:\d{2}(?::\d{2})?|\d{4}-\d{2}-\d{2}""")

    private fun merchantFrom(text: String, appWords: Set<String>): String {
        if (text.isBlank()) return ""
        LabeledMerchant.findAll(text).forEach { m ->
            clean(m.groupValues[1], appWords)?.let { return it }
        }
        PrepositionMerchant.findAll(text).forEach { m ->
            clean(m.groupValues[1], appWords)?.let { return it }
        }
        UpperRun.findAll(text).forEach { m ->
            clean(m.value, appWords)?.let { return it }
        }
        segments(text).forEach { seg -> clean(seg, appWords)?.let { return it } }
        return ""
    }

    private fun segments(text: String): List<String> =
        text.split(Regex("""[\n;|]|,(?!\d)|(?<!\d)\.\s|—|–|\s-\s""")).map { it.trim() }.filter { it.isNotEmpty() }

    /** Strips amounts, cards, dates, keywords and the app's own name; null when nothing name-like is left. */
    private fun clean(raw: String, appWords: Set<String>): String? {
        var s = raw
        // Humo style "KORZINKA SUPERMARKET>TASHKENT UZ": the city part goes.
        s = s.substringBefore('>')
        findAmounts(s).sortedByDescending { it.start }.forEach { s = s.removeRange(it.start, it.end) }
        s = MaskedCard.replace(s, " ")
        s = DateTime.replace(s, " ")
        s = Regex("""\b\d+\b""").replace(s, " ")
        val words = s.split(Regex("""\s+""")).map { it.trim(' ', ':', '.', ',', '-', '–', '—', '"', '«', '»', '“', '”', '!', '(', ')', '*') }
            .filter { it.isNotEmpty() }
        val kept = words.filter { w ->
            val k = entryWord(w)
            k !in StopWords && StopPrefixes.none { k.startsWith(it) }
        }
        // Drop a trailing country code ("... UZ").
        val trimmed = if (kept.size > 1 && entryWord(kept.last()) in setOf("uz", "uzb", "tashkent", "toshkent", "ташкент")) kept.dropLast(1) else kept
        val name = trimmed.joinToString(" ").trim()
        if (name.count { it.isLetter() } < 3) return null
        // The app's own name ("Payme", "Uzum Bank") is not a merchant.
        if (appWords.contains(entryWord(name))) return null
        return name.take(40).trim()
    }

    // ───────────────────────── Vocabulary ─────────────────────────

    /** Lower-case, apostrophes unified, ё → е. */
    internal fun normalize(text: String): String = text.lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(Regex("[ʻʼ’‘`´]"), "'")

    private fun entryWord(w: String): String = normalize(w).trim()

    private fun firstIndex(norm: String, words: Regex): Int = words.find(norm)?.range?.first ?: -1

    private val DebitWords = Regex(
        """покупк|оплат|списан|снят|pokupk|oplat|spisan|snyat|xarid|to'lov|tolov|to'landi|yechil|yechib|purchase|payment|paid|debit|withdraw|perevod s|перевод с|o'tkazma yubor|отправлен|chiqim|расход"""
    )
    private val CreditWords = Regex(
        """пополн|зачисл|поступ|popoln|zachisl|postupl|to'ldiril|toldiril|to'ldirish|kirim|tushum|tushdi|qabul qilindi|received|credited|credit\b|incoming|top[- ]?up|refund|возврат|vozvrat|qaytaril|cashback|кешбэк|кэшбэк|keshbek|перевод на|perevod na|o'tkazma qabul|kelib tushdi|приход"""
    )
    /** Words that make a "top-up" a payment (phone operator / e-wallet top-up from a payment app). */
    private val TopUpPayment = Regex("""телефон|telefon|mobil|ucell|beeline|uzmobile|mobiuz|perfectum|humans|оператор|operator""")
    private val BalanceWords = Regex("""balans|баланс|остаток|ostatok|qoldiq|доступно|dostupno|available|balance|mavjud""")
    private val TopUpWords = Regex("""пополн|popoln|to'ldir|toldir|top[- ]?up""")
    private val FeeWords = Regex("""комисс|komis|fee|commission|xizmat haqi""")
    /** Bank-message markers for strict (SMS / custom) sources. */
    private val BankMarkers = Regex("""humo|uzcard|karta|карт|card|visa|mastercard|hisob|счет|счёт""")
    /** Not a completed payment: codes, declines, promos. */
    private val Reject = Regex(
        """(?<![\p{L}])(kod|код|code|otp|parol|пароль|password|sms-kod)(?![\p{L}])|отклон|rad etil|declin|недостаточно|yetarli emas|не прошл|ne proshl|amalga oshmadi|ошибк|xatolik|failed|акци|aksiya|скидк|chegirma|promo|получите|розыгрыш|конкурс|yutib|выиграй"""
    )

    private val StopWords: Set<String> = setOf(
        "pokupka", "oplata", "spisanie", "popolnenie", "zachislenie", "perevod", "platezh", "uspeshno", "proshla",
        "покупка", "оплата", "списание", "пополнение", "зачисление", "перевод", "платеж", "платёж", "успешно",
        "прошла", "проведена", "выполнен", "выполнена", "совершена", "по", "на", "в", "с", "со", "от", "для", "карте",
        "карта", "карты", "картой", "сумма", "сумму", "сумме", "суммой", "счет", "счёт", "баланс", "остаток", "доступно",
        "xarid", "to'lov", "tolov", "to'landi", "muvaffaqiyatli", "amalga", "oshirildi", "karta", "kartasi", "kartadan",
        "kartaga", "summa", "summasi", "balans", "qoldiq", "hisob", "hisobiga", "o'tkazma", "qabul", "qilindi",
        "yechildi", "to'ldirildi", "kirim", "chiqim", "tushdi", "kelib", "dan", "ga", "va",
        "payment", "purchase", "paid", "successful", "successfully", "debit", "credit", "credited", "received",
        "card", "amount", "balance", "available", "at", "to", "from", "of", "the", "for", "in", "on", "your", "you",
        "humo", "uzcard", "visa", "mastercard", "uzs", "usd", "eur", "rub", "sum", "som", "so'm", "сум", "сўм",
        "merchant", "продавец", "получатель", "магазин", "место", "mag", "magazin", "do'kon", "oluvchi",
        "recipient", "payee", "ot", "от", "from", "otpravitel", "отправитель", "date", "дата", "sana", "vaqt", "время",
        "time", "status", "статус", "pul", "mablag'", "mablag", "uz", "id", "chek", "чек", "tranzaksiya", "транзакция",
        "operatsiya", "операция", "operation", "transaction", "new", "новая", "yangi", "списано", "зачислено",
        "of"
    )
    private val StopPrefixes = listOf("покупк", "оплат", "списан", "пополн", "зачисл", "поступ", "pokupk", "oplat", "to'ldir")
}
