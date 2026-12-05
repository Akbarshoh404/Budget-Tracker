package uz.angrykitten.pulchi.testing

import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.loanPersonKey

/** Minor units (major × 100 for every currency): `major(250_000)` = 250,000 UZS / $250,000. */
fun major(amount: Long): Long = amount * 100L

/**
 * Small seeding DSL over the DAOs. Every call inserts one row and returns it WITH its new id,
 * so rows can be wired together:
 *
 * ```
 * env.seed {
 *     val cash = wallet("Cash", "UZS", startMinor = major(500_000))
 *     val card = wallet("Card", "$", rateToBase = 12_500.0)
 *     val food = category("Food")
 *     expense(card, food, major(20), date = now)
 *     transfer(card, cash, major(10), date = now, creditedMinor = major(125_000))
 * }
 * ```
 */
class Seeder(private val db: AppDatabase) {
    private var sort = 0
    private var created = 1_000L

    suspend operator fun <R> invoke(block: suspend Seeder.() -> R): R = block()

    suspend fun wallet(
        name: String,
        currency: String,
        rateToBase: Double = 1.0,
        startMinor: Long = 0L,
        archived: Boolean = false
    ): Wallet {
        val w = Wallet(
            name = name, icon = "wallet", startingBalanceMinor = startMinor, currency = currency,
            exchangeRateToBase = rateToBase, sortOrder = sort++, isArchived = archived
        )
        return w.copy(id = db.walletDao().insert(w))
    }

    suspend fun category(name: String, type: TransactionType = TransactionType.EXPENSE, isDefault: Boolean = false): Category {
        val c = Category(name = name, icon = "category", colorHex = "#8B78FF", type = type, isDefault = isDefault)
        return c.copy(id = db.categoryDao().insert(c))
    }

    suspend fun tx(t: Transaction): Transaction {
        val row = if (t.createdAt == DEFAULT_CREATED) t.copy(createdAt = created++) else t
        return row.copy(id = db.transactionDao().insert(row))
    }

    suspend fun expense(
        wallet: Wallet?,
        category: Category,
        minor: Long,
        date: Long,
        payee: String = "",
        note: String = "",
        group: String? = null
    ): Transaction = tx(
        Transaction(
            amountMinor = minor, type = TransactionType.EXPENSE, categoryId = category.id, payee = payee, note = note,
            date = date, createdAt = DEFAULT_CREATED, walletId = wallet?.id, splitGroupId = group
        )
    )

    suspend fun income(wallet: Wallet?, category: Category, minor: Long, date: Long, payee: String = "", note: String = ""): Transaction = tx(
        Transaction(
            amountMinor = minor, type = TransactionType.INCOME, categoryId = category.id, payee = payee, note = note,
            date = date, createdAt = DEFAULT_CREATED, walletId = wallet?.id
        )
    )

    /** [creditedMinor] = stored target amount (target wallet's currency); null = legacy / derived. */
    suspend fun transfer(
        from: Wallet,
        to: Wallet,
        minor: Long,
        date: Long,
        feeMinor: Long = 0L,
        creditedMinor: Long? = null,
        note: String = ""
    ): Transaction = tx(
        Transaction(
            amountMinor = minor, type = TransactionType.TRANSFER, categoryId = 0L, note = note, date = date,
            createdAt = DEFAULT_CREATED, walletId = from.id, transferTargetWalletId = to.id, transferFeeMinor = feeMinor,
            transferTargetAmountMinor = creditedMinor
        )
    )

    suspend fun tag(name: String): Tag {
        val t = Tag(name = name, colorHex = "#FF00FF")
        return t.copy(id = db.tagDao().insertTag(t))
    }

    suspend fun link(tx: Transaction, vararg tags: Tag) =
        db.tagDao().insertTransactionTags(tags.map { TransactionTag(tx.id, it.id) })

    suspend fun limit(category: Category, minor: Long, rollover: Boolean = false): BudgetLimit {
        val l = BudgetLimit(category.id, minor, rollover)
        db.budgetLimitDao().insert(l)
        return l
    }

    suspend fun recurring(
        wallet: Wallet?,
        category: Category,
        minor: Long,
        type: TransactionType = TransactionType.EXPENSE,
        note: String = "",
        nextDue: Long = 0L,
        frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
        paused: Boolean = false
    ): RecurringTransaction {
        val r = RecurringTransaction(
            categoryId = category.id, amountMinor = minor, type = type, walletId = wallet?.id, frequency = frequency,
            startDate = nextDue, nextDue = nextDue, note = note, isPaused = paused
        )
        return r.copy(id = db.recurringTransactionDao().insert(r))
    }

    suspend fun template(name: String, wallet: Wallet?, category: Category, minor: Long): TransactionTemplate {
        val t = TransactionTemplate(name = name, amountMinor = minor, categoryId = category.id, type = TransactionType.EXPENSE, walletId = wallet?.id)
        return t.copy(id = db.transactionTemplateDao().insert(t))
    }

    suspend fun goal(name: String, targetMinor: Long, savedMinor: Long = 0L, currency: String? = null, linkedWallet: Wallet? = null): SavingsGoal {
        val g = SavingsGoal(
            name = name, targetAmountMinor = targetMinor, savedAmountMinor = savedMinor, currency = currency,
            linkedWalletId = linkedWallet?.id
        )
        return g.copy(id = db.savingsGoalDao().insert(g))
    }

    /** A loan event that moved money through [wallet] (no debt row). */
    suspend fun loanEvent(person: String, kind: LoanEventKind, minor: Long, currency: String?, wallet: Wallet?, date: Long = 1L): LoanEvent {
        val e = LoanEvent(personKey = loanPersonKey(person), debtId = null, kind = kind, amountMinor = minor, date = date, currency = currency, walletId = wallet?.id)
        return e.copy(id = db.loanEventDao().insert(e))
    }

    suspend fun debt(person: String, direction: DebtDirection, totalMinor: Long, remainingMinor: Long = totalMinor, currency: String? = null, dueDate: Long? = null): Debt {
        val d = Debt(name = person, totalAmountMinor = totalMinor, remainingAmountMinor = remainingMinor, direction = direction, currency = currency, dueDate = dueDate)
        return d.copy(id = db.debtDao().insert(d))
    }

    private companion object {
        /** Sentinel: "stamp a fresh, increasing createdAt" (so ordering by createdAt is deterministic). */
        const val DEFAULT_CREATED = Long.MIN_VALUE
    }
}
