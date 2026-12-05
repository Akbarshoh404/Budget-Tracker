package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.runtime.Immutable
import uz.angrykitten.pulchi.data.local.PayeeHistoryRow
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Locale

/**
 * What we remember about a payee / name the user has typed before: how often, how recently,
 * and what the last entry with that name looked like.
 */
@Immutable
data class PayeeMemory(
    /** The name as last typed ("Korzinka"). */
    val name: String,
    /** Normalised lookup key (see [entryKey]). */
    val key: String,
    val type: TransactionType,
    val categoryId: Long,
    val walletId: Long?,
    /** Currency the last amount was typed in; null = the wallet's own currency. */
    val entryCurrency: String?,
    /** Last amount as typed (in [entryCurrency], or the wallet currency when that is null). */
    val lastAmountMinor: Long,
    val uses: Int,
    val lastDate: Long
)

/** Lower-cased, apostrophe-normalised, single-spaced: "O‘zbekiston  Taksi" → "o'zbekiston taksi". */
fun entryKey(text: String): String = text
    .lowercase(Locale.ROOT)
    .replace('ё', 'е')
    .replace(Regex("[ʻʼ’‘`´]"), "'")
    .trim()
    .replace(Regex("\\s+"), " ")

object PayeeMemoryBuilder {

    /**
     * Folds raw history rows (newest first, as the DAO returns them) into one memory per
     * (name, type). The newest row decides category / wallet / amount.
     */
    fun build(rows: List<PayeeHistoryRow>): List<PayeeMemory> {
        val out = LinkedHashMap<Pair<String, TransactionType>, PayeeMemory>()
        rows.sortedWith(compareByDescending<PayeeHistoryRow> { it.date }.thenByDescending { it.id }).forEach { row ->
            val key = entryKey(row.payee)
            if (key.isEmpty() || row.type == TransactionType.TRANSFER) return@forEach
            val id = key to row.type
            val existing = out[id]
            if (existing == null) {
                val typedInOther = row.originalAmountMinor != null && row.originalCurrency != null
                out[id] = PayeeMemory(
                    name = row.payee.trim(),
                    key = key,
                    type = row.type,
                    categoryId = row.categoryId,
                    walletId = row.walletId,
                    entryCurrency = if (typedInOther) row.originalCurrency else null,
                    lastAmountMinor = if (typedInOther) row.originalAmountMinor else row.amountMinor,
                    uses = 1,
                    lastDate = row.date
                )
            } else {
                out[id] = existing.copy(uses = existing.uses + 1)
            }
        }
        return out.values.toList()
    }

    /** The memory whose name is exactly [name] (case / apostrophe-insensitive) for [type]. */
    fun exact(memories: List<PayeeMemory>, name: String, type: TransactionType): PayeeMemory? {
        val key = entryKey(name)
        if (key.isEmpty()) return null
        return memories.firstOrNull { it.type == type && it.key == key }
    }

    /**
     * Suggestions while typing [query]: names starting with it first, then names with a word
     * starting with it, then (3+ letters) names containing it. Within a tier: most used, then
     * most recent. The exact name itself is left out (it's already typed).
     */
    fun suggest(
        memories: List<PayeeMemory>,
        query: String,
        type: TransactionType,
        limit: Int = 6
    ): List<PayeeMemory> {
        val q = entryKey(query)
        if (q.isEmpty()) return emptyList()
        return memories.asSequence()
            .filter { it.type == type && it.key != q }
            .mapNotNull { m ->
                val score = when {
                    m.key.startsWith(q) -> 3
                    m.key.split(' ', '-', '.', ',').any { it.startsWith(q) } -> 2
                    q.length >= 3 && m.key.contains(q) -> 1
                    else -> 0
                }
                if (score == 0) null else score to m
            }
            .sortedWith(
                compareByDescending<Pair<Int, PayeeMemory>> { it.first }
                    .thenByDescending { it.second.uses }
                    .thenByDescending { it.second.lastDate }
            )
            .map { it.second }
            .take(limit)
            .toList()
    }
}

/**
 * Category ordering and "confident guess" for the add sheet.
 *
 * Ordering is computed once per sheet / type from how often each category was used, so the
 * chips never reshuffle under the finger while typing. The guess ([suggest]) only changes the
 * SELECTION: an exact known payee wins, then RU / UZ / EN keyword seeds, then a category whose
 * own name appears in the text.
 */
object CategoryRanker {

    /** Categories of [type], most used first; ties keep their stored order. */
    fun order(categories: List<Category>, type: TransactionType, usage: Map<Long, Int>): List<Category> =
        categories.filter { it.type == type }
            .withIndex()
            .sortedWith(compareByDescending<IndexedValue<Category>> { usage[it.value.id] ?: 0 }.thenBy { it.index })
            .map { it.value }

    /** Category id to auto-select for [text] (payee + note), or null when nothing is confident. */
    fun suggest(
        text: String,
        type: TransactionType,
        categories: List<Category>,
        memories: List<PayeeMemory> = emptyList(),
        payee: String = text
    ): Long? {
        val ofType = categories.filter { it.type == type }
        if (ofType.isEmpty()) return null
        PayeeMemoryBuilder.exact(memories, payee, type)?.let { m ->
            if (ofType.any { it.id == m.categoryId }) return m.categoryId
        }
        val norm = entryKey(text)
        if (norm.isEmpty()) return null
        val tokens = tokenize(norm)
        // Every matching seed in order; the first that maps onto one of the user's categories wins.
        Seeds.asSequence()
            .filter { seed -> seed.type == type && seed.keywords.any { kw -> matches(kw, norm, tokens) } }
            .firstNotNullOfOrNull { seed -> resolve(seed.targets, ofType) }
            ?.let { return it.id }
        // A user category whose own name is in the text ("Taksi" category, "taksi uyga").
        ofType.firstOrNull { cat ->
            val name = entryKey(cat.name)
            name.length >= 3 && (if (' ' in name) norm.contains(name) else tokens.any { it.startsWith(name) })
        }?.let { return it.id }
        return null
    }

    private fun matches(keyword: String, norm: String, tokens: List<String>): Boolean = when {
        ' ' in keyword -> norm.contains(keyword)
        // Short / ambiguous words must be the whole word ("gaz" ≠ "gazeta", "svet" ≠ "svetlana").
        keyword.length <= 3 || keyword in ExactOnly -> tokens.any { it == keyword }
        // Longer ones may carry a suffix ("bozorga", "taksiga", "аптеке").
        else -> tokens.any { it.startsWith(keyword) }
    }

    private fun tokenize(norm: String): List<String> =
        norm.split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotEmpty() }

    /** First category matching any target (iconKey / icon / English default name), in target order. */
    private fun resolve(targets: List<String>, categories: List<Category>): Category? {
        for (t in targets) {
            categories.firstOrNull { c ->
                c.iconKey.equals(t, ignoreCase = true) || c.icon.equals(t, ignoreCase = true) ||
                    c.name.equals(t, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    internal class Seed(val type: TransactionType, val targets: List<String>, val keywords: List<String>)

    private val ExactOnly = setOf("svet", "свет", "kino", "sut", "suv", "dori", "zal", "kurs", "avia", "plov", "rent", "bus")

    private val E = TransactionType.EXPENSE
    private val I = TransactionType.INCOME

    /** Default categories: Food(restaurant) Transport(directions_car) Shopping(shopping_bag) Bills(bolt)
     *  Health(medical_services) Entertainment(sports_esports) Education(menu_book) Fitness(fitness_center)
     *  Travel(flight) Other(category); income Salary(work) Freelance(laptop) Gift(card_giftcard) Other(payments). */
    private val Seeds: List<Seed> = listOf(
        Seed(E, listOf("directions_car", "Transport"), listOf(
            "taksi", "taxi", "такси", "yandex go", "yandex", "яндекс", "uber", "mytaxi", "metro", "метро",
            "avtobus", "автобус", "bus", "marshrutka", "маршрутка", "benzin", "бензин", "propan", "metan", "метан",
            "zapravka", "заправка", "parkovka", "парковка", "fuel", "petrol"
        )),
        Seed(E, listOf("bolt", "Bills"), listOf(
            "kommunal", "коммунал", "коммуналка", "svet", "свет", "elektr", "электр", "electric", "gaz", "газ",
            "internet", "интернет", "связь", "aloqa", "telefon", "телефон", "mobil", "ucell", "beeline", "uzmobile",
            "mobiuz", "suv", "вода", "ijara", "аренда", "rent", "kvartira", "квартир", "utilities", "wifi"
        )),
        Seed(E, listOf("medical_services", "Health"), listOf(
            "apteka", "аптек", "pharmacy", "dori", "лекарств", "doctor", "shifokor", "врач", "klinika",
            "клиник", "clinic", "stomatolog", "стоматолог", "kasalxona", "больниц", "hospital", "analiz", "анализ"
        )),
        Seed(E, listOf("child_care", "Kids", "Bolalar", "Дети", "menu_book", "Education"), listOf(
            "kids", "bolalar", "bola", "дети", "детск", "ребен", "bog'cha", "bogcha", "садик", "детсад", "pampers",
            "подгузник", "toys", "igrushka", "игрушк"
        )),
        Seed(E, listOf("menu_book", "Education"), listOf(
            "kurs", "курс", "course", "kitob", "книг", "book", "maktab", "школ", "school", "universitet",
            "университет", "kontrakt", "контракт", "repetitor", "репетитор", "tuition"
        )),
        Seed(E, listOf("restaurant", "Food"), listOf(
            "non", "хлеб", "bozor", "базар", "kafe", "кафе", "cafe", "coffee", "кофе", "osh", "плов", "palov",
            "plov", "restoran", "ресторан", "restaurant", "ovqat", "еда", "продукт", "oziq", "mahsulot", "korzinka",
            "корзинка", "makro", "макро", "havas", "lunch", "dinner", "обед", "ужин", "tushlik", "kechki",
            "nonushta", "завтрак", "choyxona", "чайхана", "somsa", "самса", "lavash", "лаваш", "burger", "pizza",
            "пицца", "evos", "oqtepa", "sut", "молоко", "go'sht", "мясо", "grocer", "food"
        )),
        Seed(E, listOf("shopping_bag", "Shopping"), listOf(
            "kiyim", "одежд", "clothes", "poyabzal", "обувь", "uzum", "wildberries", "ozon", "магазин",
            "do'kon", "dokon", "shopping", "texnika", "техник"
        )),
        Seed(E, listOf("sports_esports", "Entertainment"), listOf(
            "kino", "кино", "cinema", "netflix", "spotify", "youtube", "o'yin", "игра", "игры", "game", "konsert", "концерт",
            "steam", "playstation"
        )),
        Seed(E, listOf("fitness_center", "Fitness"), listOf(
            "gym", "sport", "спорт", "fitnes", "фитнес", "zal", "basseyn", "бассейн", "yoga", "йога"
        )),
        Seed(E, listOf("flight", "Travel"), listOf(
            "flight", "avia", "авиа", "samolyot", "самолет", "mehmonxona", "гостиниц", "hotel", "отель",
            "poyezd", "поезд", "afrosiyob", "bilet", "билет", "travel", "sayohat", "путешеств"
        )),
        // Weddings / charity: an explicit Gift / Charity category if the user has one, else Other.
        Seed(E, listOf("card_giftcard", "Gift", "Gifts", "Sovg'a", "Подарки", "volunteer_activism", "Charity", "category", "Other"), listOf(
            "to'y", "toy", "свадьб", "wedding", "sovg'a", "sovga", "подар", "gift", "tug'ilgan", "день рождения",
            "sadaqa", "садака", "xayriya", "благотвор", "charity", "ehson", "fitr"
        )),
        Seed(I, listOf("work", "Salary"), listOf(
            "maosh", "oylik", "зарплат", "зп", "salary", "avans", "аванс", "bonus", "бонус", "premiya", "премия"
        )),
        Seed(I, listOf("laptop", "Freelance"), listOf(
            "freelance", "фриланс", "loyiha", "проект", "project", "upwork", "zakaz", "заказ", "client", "mijoz"
        )),
        Seed(I, listOf("card_giftcard", "Gift"), listOf(
            "sovg'a", "sovga", "подар", "gift", "to'y", "свадьб", "tug'ilgan"
        ))
    )
}
