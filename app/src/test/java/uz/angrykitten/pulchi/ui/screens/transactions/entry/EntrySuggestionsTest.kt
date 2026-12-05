package uz.angrykitten.pulchi.ui.screens.transactions.entry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.angrykitten.pulchi.data.local.PayeeHistoryRow
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType

class EntrySuggestionsTest {

    private val E = TransactionType.EXPENSE
    private val I = TransactionType.INCOME

    private var nextId = 1L
    private fun row(payee: String, date: Long, cat: Long = 10, wallet: Long? = 1, amount: Long = 1_000_00, type: TransactionType = E,
                    origAmount: Long? = null, origCur: String? = null) =
        PayeeHistoryRow(nextId++, payee, type, cat, wallet, amount, origAmount, origCur, date)

    private val food = Category(id = 10, name = "Food", icon = "x", colorHex = "#0", type = E, iconKey = "restaurant")
    private val transport = Category(id = 11, name = "Transport", icon = "x", colorHex = "#0", type = E, iconKey = "directions_car")
    private val bills = Category(id = 12, name = "Bills", icon = "x", colorHex = "#0", type = E, iconKey = "bolt")
    private val health = Category(id = 13, name = "Health", icon = "x", colorHex = "#0", type = E, iconKey = "medical_services")
    private val other = Category(id = 14, name = "Other", icon = "x", colorHex = "#0", type = E, iconKey = "category")
    private val salary = Category(id = 20, name = "Salary", icon = "x", colorHex = "#0", type = I, iconKey = "work")
    private val cats = listOf(food, transport, bills, health, other, salary)

    @Test fun `build folds rows per name and type, newest row wins`() {
        val memories = PayeeMemoryBuilder.build(
            listOf(
                row("Korzinka", date = 10, cat = 10, amount = 50_000_00),
                row("korzinka ", date = 30, cat = 12, wallet = 2, amount = 80_000_00),
                row("Korzinka", date = 20, cat = 10),
                row("Korzinka", date = 5, type = I, cat = 20),
                row("Taxi", date = 40, origAmount = 5_00, origCur = "$")
            )
        )
        val k = memories.single { it.key == "korzinka" && it.type == E }
        assertEquals(3, k.uses)
        assertEquals(12L, k.categoryId)
        assertEquals(2L, k.walletId)
        assertEquals(80_000_00L, k.lastAmountMinor)
        assertEquals(30L, k.lastDate)
        assertEquals(1, memories.count { it.type == I })
        val taxi = memories.single { it.key == "taxi" }
        assertEquals("$", taxi.entryCurrency)
        assertEquals(5_00L, taxi.lastAmountMinor)
    }

    @Test fun `suggestions rank prefix over word over contains, then usage, then recency`() {
        val memories = PayeeMemoryBuilder.build(
            listOf(
                row("Bozor", 1), row("Bozor", 2),
                row("Bolt food", 3),
                row("Yangi bozor", 4), row("Yangi bozor", 5), row("Yangi bozor", 6),
                row("Supermarket bozorcha", 7),
                row("Bo'ston", 8),
                row("Bob salary", 9, type = I)
            )
        )
        val names = PayeeMemoryBuilder.suggest(memories, "bo", E).map { it.name }
        // Prefix tier: Bozor (2 uses) before Bolt food / Bo'ston (1 use, newer first); then word-start tier.
        assertEquals(listOf("Bozor", "Bo'ston", "Bolt food", "Yangi bozor", "Supermarket bozorcha"), names)
        val contains = PayeeMemoryBuilder.suggest(memories, "zor", E).map { it.name }
        assertEquals(listOf("Yangi bozor", "Bozor", "Supermarket bozorcha"), contains)
    }

    @Test fun `exact name is not suggested but is found as exact`() {
        val memories = PayeeMemoryBuilder.build(listOf(row("Evos", 1, cat = 10), row("Evos Chilonzor", 2)))
        assertEquals(listOf("Evos Chilonzor"), PayeeMemoryBuilder.suggest(memories, "evos", E).map { it.name })
        assertEquals(10L, PayeeMemoryBuilder.exact(memories, " EVOS ", E)?.categoryId)
        assertNull(PayeeMemoryBuilder.exact(memories, "Evos", I))
        assertEquals(emptyList<PayeeMemory>(), PayeeMemoryBuilder.suggest(memories, "  ", E))
    }

    @Test fun `apostrophe variants match`() {
        val memories = PayeeMemoryBuilder.build(listOf(row("To‘y", 1)))
        assertEquals("to'y", memories.single().key)
        assertEquals(1, PayeeMemoryBuilder.suggest(memories, "to'", E).size)
    }

    @Test fun `keyword seeds pick categories in uzbek, russian and english`() {
        fun guess(text: String, type: TransactionType = E) = CategoryRanker.suggest(text, type, cats)
        assertEquals(transport.id, guess("Taksi"))
        assertEquals(transport.id, guess("Яндекс Go"))
        assertEquals(transport.id, guess("yandex go uyga"))
        assertEquals(transport.id, guess("такси до дома"))
        assertEquals(food.id, guess("Bozorga"))
        assertEquals(food.id, guess("Хлеб"))
        assertEquals(food.id, guess("osh"))
        assertEquals(bills.id, guess("Kommunal to'lov"))
        assertEquals(bills.id, guess("Коммуналка"))
        assertEquals(bills.id, guess("svet"))
        assertEquals(bills.id, guess("Internet"))
        assertEquals(health.id, guess("Аптека 999"))
        assertEquals(other.id, guess("To'y sovg'asi"))
        assertEquals(other.id, guess("Sadaqa"))
        assertEquals(salary.id, guess("Oylik", I))
        assertEquals(salary.id, guess("Зарплата за ноябрь", I))
    }

    @Test fun `ambiguous short keywords need the whole word`() {
        assertNull(CategoryRanker.suggest("Svetlana", E, cats))
        assertNull(CategoryRanker.suggest("Gazeta", E, cats))
        assertNull(CategoryRanker.suggest("", E, cats))
    }

    @Test fun `a known payee beats keyword seeds`() {
        val memories = PayeeMemoryBuilder.build(listOf(row("Taksi", 1, cat = bills.id)))
        assertEquals(bills.id, CategoryRanker.suggest("Taksi", E, cats, memories, payee = "Taksi"))
    }

    @Test fun `user category named in the text is matched`() {
        val kids = Category(id = 30, name = "Bolalar bog'chasi", icon = "x", colorHex = "#0", type = E)
        val gym = Category(id = 31, name = "Sportzal", icon = "x", colorHex = "#0", type = E)
        assertEquals(gym.id, CategoryRanker.suggest("sportzal oylik", E, cats + gym))
        // Seeds prefer an explicit kids category over Education.
        val kidsSeed = Category(id = 32, name = "Kids", icon = "x", colorHex = "#0", type = E)
        assertEquals(kidsSeed.id, CategoryRanker.suggest("bolalar uchun", E, cats + kids + kidsSeed))
    }

    @Test fun `order is by usage and stable for ties`() {
        val ordered = CategoryRanker.order(cats, E, mapOf(bills.id to 5, health.id to 5, transport.id to 1))
        assertEquals(listOf(bills.id, health.id, transport.id, food.id, other.id), ordered.map { it.id })
    }
}
