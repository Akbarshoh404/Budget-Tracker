package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.runtime.Immutable
import uz.angrykitten.pulchi.data.datastore.EntryTypeDefaults
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import kotlin.math.roundToLong

/** The four things the + sheet can record. */
enum class EntryTab {
    EXPENSE, INCOME, TRANSFER, LOAN;

    val txType: TransactionType?
        get() = when (this) {
            EXPENSE -> TransactionType.EXPENSE
            INCOME -> TransactionType.INCOME
            TRANSFER -> TransactionType.TRANSFER
            LOAN -> null
        }

    /** Expense / income: the tabs with a category, name and split. */
    val hasCategory: Boolean get() = this == EXPENSE || this == INCOME

    companion object {
        fun of(type: TransactionType): EntryTab = when (type) {
            TransactionType.EXPENSE -> EXPENSE
            TransactionType.INCOME -> INCOME
            TransactionType.TRANSFER -> TRANSFER
        }

        fun parse(name: String?): EntryTab = entries.firstOrNull { it.name == name } ?: EXPENSE
    }
}

/** What a loan entry does. */
enum class LoanAction { LENT, BORROWED, REPAID }

/** Which amount the keypad is typing into. */
sealed interface AmountTarget {
    data object Main : AmountTarget
    /** "Received" amount of a cross-currency transfer. */
    data object Received : AmountTarget
    /** Extra split part [index] (0-based among the extra parts; the first part takes the rest). */
    data class Split(val index: Int) : AmountTarget
}

/**
 * One extra part of a split expense, typed in the entry currency. With [fraction] set (slider /
 * default half) the amount follows the total; typing an amount clears it.
 */
@Immutable
data class SplitPart(
    val categoryId: Long?,
    val amountExpr: String = "",
    val fraction: Float? = null
)

/** Everything outside the form that the maths needs. */
@Immutable
data class EntryEnv(
    val wallets: List<Wallet>,
    val baseCurrency: String,
    val rates: RateTable = RateTable.Bundled
) {
    fun wallet(id: Long?): Wallet? = id?.let { wid -> wallets.firstOrNull { it.id == wid } }
    fun walletCurrency(id: Long?): String = wallet(id)?.currency ?: baseCurrency
    fun convert(minor: Long, from: String, to: String): Long =
        if (from == to) minor else rates.convert(minor, from, to)
}

/** What the edited transaction looked like when it was opened (to avoid rate drift on save). */
@Immutable
data class EditBaseline(
    val amountExpr: String,
    val entryCurrency: String?,
    val walletId: Long?,
    val targetWalletId: Long?,
    val receivedExpr: String?
)

/** One split part as it will be saved. */
@Immutable
data class SplitAmount(val categoryId: Long?, val entryMinor: Long, val walletMinor: Long)

/** Amounts derived from the form (see [EntryFormState.amounts]). */
@Immutable
data class EntryAmounts(
    /** Currency the amount is typed in. */
    val entryCurrency: String,
    /** Currency the transaction is stored in (selected wallet). */
    val walletCurrency: String,
    val converting: Boolean,
    /** What was typed, in [entryCurrency] (rounded to its decimals). */
    val enteredMinor: Long,
    /** What will be stored, in [walletCurrency]. */
    val walletAmountMinor: Long,
    /** Editing and nothing amount-related changed: the stored amount is kept as it was. */
    val keepsStoredAmount: Boolean,
    /** Transfer target wallet's currency (null when there is no target). */
    val targetCurrency: String?,
    /** Transfer between wallets in different currencies. */
    val crossCurrency: Boolean,
    /** Received amount at the current rate, in [targetCurrency]. */
    val autoReceivedMinor: Long,
    /** Received amount that will be stored (typed or auto), or null for same-currency transfers. */
    val receivedMinor: Long?,
    val keepsStoredTarget: Boolean,
    /** All split parts, the first one taking the remainder; empty when not splitting. */
    val splitParts: List<SplitAmount>
) {
    val splitValid: Boolean
        get() = splitParts.size >= 2 &&
            splitParts.all { it.categoryId != null && it.entryMinor > 0L && it.walletMinor > 0L } &&
            splitParts.mapNotNull { it.categoryId }.distinct().size == splitParts.size

    /** Units of target per 1 unit of source for the transfer (null when not cross-currency). */
    val effectiveRate: Double?
        get() {
            val r = receivedMinor ?: return null
            if (!crossCurrency || walletAmountMinor <= 0L || r <= 0L) return null
            return r.toDouble() / walletAmountMinor.toDouble()
        }
}

/** What a save does; executed by the ViewModel. */
sealed interface EntrySavePlan {
    data class Insert(val tx: Transaction, val tagIds: List<Long>) : EntrySavePlan
    /** Split expense: every part is an ordinary transaction sharing one group id (no parent row). */
    data class InsertSplit(val parts: List<Transaction>, val tagIds: List<Long>) : EntrySavePlan
    data class Update(
        val tx: Transaction,
        val tagIds: List<Long>,
        val previous: Transaction,
        val previousTagIds: List<Long>
    ) : EntrySavePlan
    data class Loan(
        val person: String,
        val direction: DebtDirection,
        val amountMinor: Long,
        val date: Long,
        val dueDate: Long?,
        val note: String,
        val currency: String,
        val walletId: Long?
    ) : EntrySavePlan
    data class Repayment(
        val person: String,
        val direction: DebtDirection,
        val amountMinor: Long,
        val date: Long,
        val note: String,
        val currency: String,
        val walletId: Long?
    ) : EntrySavePlan
}

const val MAX_SPLIT_PARTS = 4

/**
 * A NEW entry pre-filled from outside the sheet (e.g. an auto-captured payment's suggestion).
 * [amountMinor] is in [currency] (what was paid); the form converts to the wallet's currency
 * like any amount typed in another currency.
 */
@Immutable
data class EntryPrefill(
    val type: TransactionType,
    val amountMinor: Long,
    val currency: String,
    val payee: String = "",
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val dateMillis: Long? = null
)

/**
 * The add / edit sheet's whole form as one immutable value. Every user action is a pure
 * function returning the next state, and [amounts] / [isValid] / [buildPlan] derive everything
 * the UI shows and saves, so the logic is unit-testable without Compose.
 */
@Immutable
data class EntryFormState(
    val tab: EntryTab = EntryTab.EXPENSE,
    val amountExpr: String = "",
    /** Currency the amount is typed in; null = the selected wallet's currency. */
    val entryCurrency: String? = null,
    val categoryId: Long? = null,
    /** The user picked the category by hand: smart suggestions no longer change it. */
    val categoryPinned: Boolean = false,
    val walletId: Long? = null,
    val targetWalletId: Long? = null,
    /** Transfer "Received" amount (target currency); null = follow the rate. */
    val receivedExpr: String? = null,
    /** [receivedExpr] was typed by the user (kept when the sent amount changes). */
    val receivedTyped: Boolean = false,
    val tagIds: List<Long> = emptyList(),
    val payee: String = "",
    val note: String = "",
    val dateMillis: Long = 0L,
    val splitEnabled: Boolean = false,
    /** Extra split parts (the first part is the selected category and takes what is left). */
    val splitParts: List<SplitPart> = emptyList(),
    val focus: AmountTarget = AmountTarget.Main,
    val loanAction: LoanAction = LoanAction.LENT,
    val loanPerson: String = "",
    val loanDueMillis: Long? = null,
    /** Loan currency; null = base currency. */
    val loanCurrency: String? = null,
    /** Wallet the loan money moved through; null = none. */
    val loanWalletId: Long? = null,
    val walletTouched: Boolean = false,
    val currencyTouched: Boolean = false,
    val editing: Transaction? = null,
    val editingTagIds: List<Long> = emptyList(),
    val baseline: EditBaseline? = null
) {
    val isEditing: Boolean get() = editing != null

    // ───────────────────────── Derived ─────────────────────────

    fun effectiveEntryCurrency(env: EntryEnv): String =
        if (tab == EntryTab.LOAN) loanCurrency ?: env.baseCurrency
        else entryCurrency ?: env.walletCurrency(walletId)

    /** Display decimals of the currency [target] is typed in. */
    fun decimalsFor(target: AmountTarget, env: EntryEnv): Int = when (target) {
        AmountTarget.Received -> FxCurrencies.decimals(env.walletCurrency(targetWalletId))
        else -> FxCurrencies.decimals(effectiveEntryCurrency(env))
    }

    fun amounts(env: EntryEnv): EntryAmounts {
        val entryCur = effectiveEntryCurrency(env)
        val walletCur = if (tab == EntryTab.LOAN) entryCur else env.walletCurrency(walletId)
        val converting = tab != EntryTab.LOAN && entryCur != walletCur
        val entered = KeypadInput.evaluateMinor(amountExpr, FxCurrencies.decimals(entryCur))
        val b = baseline
        val keep = editing != null && b != null && tab != EntryTab.LOAN &&
            amountExpr == b.amountExpr && entryCurrency == b.entryCurrency && walletId == b.walletId
        val walletMinor = when {
            keep -> editing.amountMinor
            converting -> env.convert(entered, entryCur, walletCur)
            else -> entered
        }

        val targetCur = if (tab == EntryTab.TRANSFER && targetWalletId != null) env.walletCurrency(targetWalletId) else null
        val cross = targetCur != null && targetCur != walletCur
        val autoReceived = if (cross) env.convert(walletMinor, walletCur, targetCur) else walletMinor
        val keepTarget = keep && targetWalletId == b.targetWalletId && receivedExpr == b.receivedExpr
        val received = when {
            !cross -> null
            keepTarget && editing.transferTargetAmountMinor != null -> editing.transferTargetAmountMinor
            receivedExpr != null -> KeypadInput.evaluateMinor(receivedExpr, FxCurrencies.decimals(targetCur))
            else -> autoReceived
        }

        val parts = if (tab == EntryTab.EXPENSE && splitEnabled && !isEditing && splitParts.isNotEmpty()) {
            val dec = FxCurrencies.decimals(entryCur)
            val extras = splitParts.map { p ->
                val e = p.fraction?.let { f -> KeypadInput.roundMinor((entered * f).roundToLong(), dec) }
                    ?: KeypadInput.evaluateMinor(p.amountExpr, dec)
                SplitAmount(p.categoryId, e, if (converting) env.convert(e, entryCur, walletCur) else e)
            }
            listOf(
                SplitAmount(categoryId, entered - extras.sumOf { it.entryMinor }, walletMinor - extras.sumOf { it.walletMinor })
            ) + extras
        } else emptyList()

        return EntryAmounts(
            entryCurrency = entryCur,
            walletCurrency = walletCur,
            converting = converting,
            enteredMinor = entered,
            walletAmountMinor = walletMinor,
            keepsStoredAmount = keep,
            targetCurrency = targetCur,
            crossCurrency = cross,
            autoReceivedMinor = autoReceived,
            receivedMinor = received,
            keepsStoredTarget = keepTarget,
            splitParts = parts
        )
    }

    fun isValid(env: EntryEnv, repayDirection: DebtDirection?): Boolean {
        val a = amounts(env)
        if (a.enteredMinor <= 0L || a.walletAmountMinor <= 0L) return false
        return when (tab) {
            EntryTab.TRANSFER -> walletId != null && targetWalletId != null && walletId != targetWalletId &&
                (!a.crossCurrency || (a.receivedMinor ?: 0L) > 0L)
            EntryTab.LOAN -> loanPerson.isNotBlank() && (loanAction != LoanAction.REPAID || repayDirection != null)
            else -> categoryId != null && (!splitActive || a.splitValid)
        }
    }

    /** Split is switched on and will be used on save. */
    val splitActive: Boolean get() = tab == EntryTab.EXPENSE && splitEnabled && !isEditing && splitParts.isNotEmpty()

    val canClear: Boolean
        get() = amountExpr.isNotEmpty() || payee.isNotEmpty() || note.isNotEmpty() || tagIds.isNotEmpty() ||
            splitEnabled || entryCurrency != null || loanPerson.isNotEmpty()

    /**
     * The save to perform, or null when the form is not valid. [fallbackCategoryId] is stored on
     * transfers (which have no real category); [now] stamps createdAt for new rows.
     */
    fun buildPlan(env: EntryEnv, repayDirection: DebtDirection?, fallbackCategoryId: Long, now: Long): EntrySavePlan? {
        if (!isValid(env, repayDirection)) return null
        val a = amounts(env)
        if (tab == EntryTab.LOAN) {
            val currency = loanCurrency ?: env.baseCurrency
            val wallet = loanWalletId?.takeIf { env.wallet(it) != null }
            return when (loanAction) {
                LoanAction.LENT, LoanAction.BORROWED -> EntrySavePlan.Loan(
                    person = loanPerson.trim(),
                    direction = if (loanAction == LoanAction.LENT) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE,
                    amountMinor = a.enteredMinor,
                    date = dateMillis,
                    dueDate = loanDueMillis,
                    note = note.trim(),
                    currency = currency,
                    walletId = wallet
                )
                LoanAction.REPAID -> EntrySavePlan.Repayment(
                    person = loanPerson.trim(),
                    direction = repayDirection!!,
                    amountMinor = a.enteredMinor,
                    date = dateMillis,
                    note = note.trim(),
                    currency = currency,
                    walletId = wallet
                )
            }
        }
        val type = tab.txType!!
        val edit = editing
        val isTransfer = type == TransactionType.TRANSFER
        val (origMinor, origCur) = when {
            a.keepsStoredAmount -> edit!!.originalAmountMinor to edit.originalCurrency
            a.converting -> a.enteredMinor to a.entryCurrency
            else -> null to null
        }
        val tx = Transaction(
            id = edit?.id ?: 0L,
            amountMinor = a.walletAmountMinor,
            type = type,
            categoryId = if (isTransfer) (edit?.categoryId ?: fallbackCategoryId) else categoryId!!,
            note = note.trim(),
            payee = if (isTransfer) "" else payee.trim(),
            date = dateMillis,
            walletId = walletId,
            transferTargetWalletId = if (isTransfer) targetWalletId else null,
            createdAt = edit?.createdAt ?: now,
            transferFeeMinor = edit?.transferFeeMinor ?: 0L,
            splitGroupId = edit?.splitGroupId,
            parentId = edit?.parentId,
            originalAmountMinor = origMinor,
            originalCurrency = origCur,
            transferTargetAmountMinor = when {
                !isTransfer || !a.crossCurrency -> null
                a.keepsStoredTarget -> edit?.transferTargetAmountMinor
                else -> a.receivedMinor
            }
        )
        if (edit != null) return EntrySavePlan.Update(tx, tagIds, edit, editingTagIds)
        if (splitActive) {
            return EntrySavePlan.InsertSplit(
                parts = a.splitParts.map { part ->
                    // The typed original was for the whole bill, not a part.
                    tx.copy(amountMinor = part.walletMinor, categoryId = part.categoryId!!, originalAmountMinor = null, originalCurrency = null)
                },
                tagIds = tagIds
            )
        }
        return EntrySavePlan.Insert(tx, tagIds)
    }

    /** Wallet + entry currency to remember as this tab's defaults after a save. */
    fun defaultsToRemember(): Pair<String, EntryTypeDefaults> = tab.name to when (tab) {
        EntryTab.LOAN -> EntryTypeDefaults(walletId = loanWalletId, currency = loanCurrency)
        EntryTab.TRANSFER -> EntryTypeDefaults(walletId = walletId, currency = null)
        else -> EntryTypeDefaults(walletId = walletId, currency = entryCurrency)
    }

    // ───────────────────────── Actions ─────────────────────────

    /** Switches tab; new entries pick up that tab's remembered wallet / currency. */
    fun withTab(next: EntryTab, defaults: Map<String, EntryTypeDefaults>, env: EntryEnv): EntryFormState {
        if (next == tab) return this
        return copy(tab = next, focus = AmountTarget.Main, receivedExpr = null, receivedTyped = false)
            .withDefaults(defaults, env)
    }

    /** Applies remembered defaults for the current tab, never overriding what the user chose. */
    fun withDefaults(defaults: Map<String, EntryTypeDefaults>, env: EntryEnv): EntryFormState {
        if (isEditing) return this
        val d = defaults[tab.name] ?: return this
        var s = this
        if (tab == EntryTab.LOAN) {
            if (!s.currencyTouched && d.currency != null && FxCurrencies.find(d.currency) != null) {
                s = s.copy(loanCurrency = d.currency.takeIf { it != env.baseCurrency })
            }
            if (!s.walletTouched && d.walletId != null && env.wallet(d.walletId) != null) s = s.copy(loanWalletId = d.walletId)
            return s
        }
        if (!s.walletTouched && d.walletId != null && env.wallet(d.walletId) != null) {
            s = s.copy(walletId = d.walletId)
            if (s.targetWalletId == d.walletId) {
                s = s.copy(targetWalletId = env.wallets.firstOrNull { it.id != d.walletId }?.id)
            }
        }
        if (!s.currencyTouched && tab != EntryTab.TRANSFER) {
            val cur = d.currency?.takeIf { FxCurrencies.find(it) != null && it != env.walletCurrency(s.walletId) }
            s = s.copy(entryCurrency = cur, amountExpr = KeypadInput.fitToDecimals(s.amountExpr, FxCurrencies.decimals(cur ?: env.walletCurrency(s.walletId))))
        }
        return s
    }

    /**
     * Fills a new entry from [p]. Wallet / currency count as chosen (remembered defaults don't
     * override them) and a given category is pinned (smart suggestions leave it alone).
     */
    fun withPrefill(p: EntryPrefill, env: EntryEnv): EntryFormState {
        if (isEditing) return this
        val wallet = p.walletId?.takeIf { env.wallet(it) != null } ?: walletId
        val cur = p.currency.takeIf { it.isNotBlank() && it != env.walletCurrency(wallet) }
        val dec = FxCurrencies.decimals(cur ?: env.walletCurrency(wallet))
        return copy(
            tab = EntryTab.of(p.type),
            amountExpr = KeypadInput.fitToDecimals(KeypadInput.plain(p.amountMinor), dec),
            entryCurrency = cur,
            categoryId = p.categoryId ?: categoryId,
            categoryPinned = p.categoryId != null,
            walletId = wallet,
            walletTouched = true,
            currencyTouched = true,
            payee = p.payee,
            dateMillis = p.dateMillis ?: dateMillis,
            receivedExpr = null,
            receivedTyped = false,
            focus = AmountTarget.Main,
            splitEnabled = false,
            splitParts = emptyList()
        )
    }

    /** First wallets once they load (source = first, transfer target = second). */
    fun withInitialWallets(env: EntryEnv): EntryFormState {
        var s = this
        if (s.walletId == null || env.wallet(s.walletId) == null) s = s.copy(walletId = env.wallets.firstOrNull()?.id)
        if ((s.targetWalletId == null || env.wallet(s.targetWalletId) == null) && env.wallets.size >= 2) {
            s = s.copy(targetWalletId = env.wallets.firstOrNull { it.id != s.walletId }?.id)
        }
        return s
    }

    /** A keypad key ("0".."9", "000", ".", operators) into the focused amount. */
    fun withKey(token: String, env: EntryEnv): EntryFormState {
        val dec = decimalsFor(focus, env)
        return when (val f = focus) {
            AmountTarget.Main -> withMainExpr(KeypadInput.append(amountExpr, token, dec))
            AmountTarget.Received -> withReceivedExpr(KeypadInput.append(receivedExpr.orEmpty(), token, dec))
            is AmountTarget.Split -> withSplitExpr(f.index, KeypadInput.append(splitParts.getOrNull(f.index)?.amountExpr.orEmpty(), token, dec))
        }
    }

    fun withBackspace(env: EntryEnv): EntryFormState = when (val f = focus) {
        AmountTarget.Main -> withMainExpr(KeypadInput.backspace(amountExpr))
        AmountTarget.Received -> {
            val a = amounts(env)
            val current = receivedExpr ?: KeypadInput.plain(a.receivedMinor ?: 0L)
            withReceivedExpr(KeypadInput.backspace(current))
        }
        is AmountTarget.Split -> withSplitExpr(f.index, KeypadInput.backspace(currentSplitExpr(f.index, env)))
    }

    fun withEquals(env: EntryEnv): EntryFormState {
        val dec = decimalsFor(focus, env)
        return when (val f = focus) {
            AmountTarget.Main -> withMainExpr(KeypadInput.equals(amountExpr, dec))
            AmountTarget.Received -> withReceivedExpr(KeypadInput.equals(receivedExpr.orEmpty(), dec))
            is AmountTarget.Split -> withSplitExpr(f.index, KeypadInput.equals(splitParts.getOrNull(f.index)?.amountExpr.orEmpty(), dec))
        }
    }

    /** The expression the keypad is currently editing (for the "has operator" check). */
    fun focusedExpr(): String = when (val f = focus) {
        AmountTarget.Main -> amountExpr
        AmountTarget.Received -> receivedExpr.orEmpty()
        is AmountTarget.Split -> splitParts.getOrNull(f.index)?.amountExpr.orEmpty()
    }

    fun withFocus(target: AmountTarget): EntryFormState = copy(focus = target)

    fun clearAmount(): EntryFormState = withMainExpr("").copy(focus = AmountTarget.Main)

    private fun withMainExpr(expr: String): EntryFormState =
        copy(amountExpr = expr, receivedExpr = if (receivedTyped) receivedExpr else null)

    private fun withReceivedExpr(expr: String): EntryFormState =
        if (expr.isEmpty()) copy(receivedExpr = null, receivedTyped = false)
        else copy(receivedExpr = expr, receivedTyped = true)

    private fun currentSplitExpr(index: Int, env: EntryEnv): String {
        val p = splitParts.getOrNull(index) ?: return ""
        if (p.fraction == null) return p.amountExpr
        val a = amounts(env)
        return KeypadInput.plain(a.splitParts.getOrNull(index + 1)?.entryMinor ?: 0L)
    }

    private fun withSplitExpr(index: Int, expr: String): EntryFormState {
        if (index !in splitParts.indices) return this
        return copy(splitParts = splitParts.toMutableList().also { it[index] = it[index].copy(amountExpr = expr, fraction = null) })
    }

    /** Picks the entry currency (null / the wallet's own = no conversion). */
    fun withEntryCurrency(symbol: String, env: EntryEnv): EntryFormState {
        if (tab == EntryTab.LOAN) {
            return copy(
                loanCurrency = symbol.takeIf { it != env.baseCurrency },
                currencyTouched = true,
                amountExpr = KeypadInput.fitToDecimals(amountExpr, FxCurrencies.decimals(symbol))
            )
        }
        val walletCur = env.walletCurrency(walletId)
        return copy(
            entryCurrency = symbol.takeIf { it != walletCur },
            currencyTouched = true,
            amountExpr = KeypadInput.fitToDecimals(amountExpr, FxCurrencies.decimals(symbol)),
            receivedExpr = if (receivedTyped) receivedExpr else null
        )
    }

    /**
     * Selects the (source) wallet. When EDITING an amount that was typed in the old wallet's
     * currency, that currency becomes the explicit entry currency, so $100 moved to a UZS wallet
     * is converted (≈1,270,000 UZS), not re-read as 100 UZS.
     */
    fun withWallet(id: Long, env: EntryEnv): EntryFormState {
        if (id == walletId) return this
        var s = this
        if (isEditing && s.entryCurrency == null && s.amountExpr.isNotEmpty()) {
            s = s.copy(entryCurrency = env.walletCurrency(walletId))
        }
        val newCur = env.walletCurrency(id)
        s = s.copy(
            walletId = id,
            walletTouched = true,
            receivedExpr = null,
            receivedTyped = false,
            focus = if (s.focus == AmountTarget.Received) AmountTarget.Main else s.focus
        )
        if (s.entryCurrency == newCur) s = s.copy(entryCurrency = null)
        if (s.targetWalletId == id) s = s.copy(targetWalletId = walletId)
        return s
    }

    fun withTargetWallet(id: Long): EntryFormState {
        if (id == targetWalletId) return this
        return copy(
            targetWalletId = id,
            receivedExpr = null,
            receivedTyped = false,
            focus = if (focus == AmountTarget.Received) AmountTarget.Main else focus
        ).let { if (it.walletId == id) it.copy(walletId = targetWalletId) else it }
    }

    /** Transfer ⇄: swaps source and target (the typed received amount no longer applies). */
    fun swapWallets(env: EntryEnv): EntryFormState {
        val from = walletId ?: return this
        val to = targetWalletId ?: return this
        var s = copy(walletId = to, targetWalletId = from, receivedExpr = null, receivedTyped = false, walletTouched = true, focus = AmountTarget.Main)
        if (isEditing && entryCurrency == null && amountExpr.isNotEmpty()) s = s.copy(entryCurrency = env.walletCurrency(from))
        if (s.entryCurrency == env.walletCurrency(to)) s = s.copy(entryCurrency = null)
        return s
    }

    fun withCategory(id: Long): EntryFormState = copy(categoryId = id, categoryPinned = true).dropSplitCategory(id)

    /** Smart pick: only when the user hasn't chosen a category by hand. */
    fun withSuggestedCategory(id: Long?): EntryFormState =
        if (id == null || categoryPinned || id == categoryId) this else copy(categoryId = id).dropSplitCategory(id)

    /** Keeps a category of the current type selected ([ordered] = the tab's chips). */
    fun withCategoryFallback(ordered: List<Category>): EntryFormState {
        if (!tab.hasCategory || ordered.isEmpty() || ordered.any { it.id == categoryId }) return this
        return copy(categoryId = ordered.first().id, categoryPinned = false)
    }

    private fun dropSplitCategory(id: Long): EntryFormState =
        if (splitParts.none { it.categoryId == id }) this
        else copy(splitParts = splitParts.map { if (it.categoryId == id) it.copy(categoryId = null) else it })

    fun withPayee(text: String): EntryFormState = copy(payee = text)
    fun withNote(text: String): EntryFormState = copy(note = text)
    fun withDate(millis: Long): EntryFormState = copy(dateMillis = millis)
    fun withTags(ids: List<Long>): EntryFormState = copy(tagIds = ids)

    /** Fills name, category, wallet and currency from a remembered payee (amount offered separately). */
    fun withPayeeMemory(m: PayeeMemory, env: EntryEnv): EntryFormState {
        var s = copy(payee = m.name, categoryId = m.categoryId, categoryPinned = false).dropSplitCategory(m.categoryId)
        if (!isEditing && m.walletId != null && env.wallet(m.walletId) != null) s = s.copy(walletId = m.walletId)
        val cur = m.entryCurrency?.takeIf { it != env.walletCurrency(s.walletId) }
        return s.copy(entryCurrency = cur, amountExpr = KeypadInput.fitToDecimals(s.amountExpr, FxCurrencies.decimals(cur ?: env.walletCurrency(s.walletId))))
    }

    /** The "last amount" chip of a remembered payee. */
    fun withPayeeAmount(m: PayeeMemory, env: EntryEnv): EntryFormState {
        val walletCur = env.walletCurrency(walletId)
        // A wallet-currency amount from another wallet stays in that wallet's currency.
        val cur = m.entryCurrency ?: env.walletCurrency(m.walletId ?: walletId)
        return copy(
            amountExpr = KeypadInput.plain(m.lastAmountMinor),
            entryCurrency = cur.takeIf { it != walletCur },
            focus = AmountTarget.Main,
            receivedExpr = if (receivedTyped) receivedExpr else null
        )
    }

    /** Fills the form from a template (amount is in the template wallet's currency). */
    fun withTemplate(t: TransactionTemplate, env: EntryEnv): EntryFormState {
        val wallet = t.walletId?.takeIf { env.wallet(it) != null } ?: walletId
        return copy(
            categoryId = t.categoryId,
            categoryPinned = true,
            walletId = wallet,
            note = t.note,
            entryCurrency = null,
            amountExpr = KeypadInput.plain(t.amountMinor),
            focus = AmountTarget.Main,
            receivedExpr = null,
            receivedTyped = false
        ).dropSplitCategory(t.categoryId)
    }

    /** "Repeat last": the last entry of this type, dated today (current date kept). */
    fun withRepeat(tx: Transaction, env: EntryEnv): EntryFormState {
        val typedOther = tx.originalAmountMinor != null && tx.originalCurrency != null
        val wallet = tx.walletId?.takeIf { env.wallet(it) != null } ?: walletId
        val target = tx.transferTargetWalletId?.takeIf { env.wallet(it) != null } ?: targetWalletId
        val cur = if (typedOther) tx.originalCurrency.takeIf { it != env.walletCurrency(wallet) } else null
        val receivedStored = tx.transferTargetAmountMinor?.takeIf {
            tx.type == TransactionType.TRANSFER && wallet == tx.walletId && target == tx.transferTargetWalletId
        }
        return copy(
            tab = EntryTab.of(tx.type),
            amountExpr = KeypadInput.plain(if (typedOther) tx.originalAmountMinor else tx.amountMinor),
            entryCurrency = cur,
            categoryId = if (tx.type == TransactionType.TRANSFER) categoryId else tx.categoryId,
            categoryPinned = tx.type != TransactionType.TRANSFER || categoryPinned,
            walletId = wallet,
            targetWalletId = if (tx.type == TransactionType.TRANSFER) target else targetWalletId,
            receivedExpr = receivedStored?.let { KeypadInput.plain(it) },
            receivedTyped = receivedStored != null,
            payee = tx.payee,
            note = tx.note,
            focus = AmountTarget.Main,
            splitEnabled = false,
            splitParts = emptyList()
        )
    }

    // ── Split ──

    /** Turns splitting on (two parts, half each) or off. [ordered] = expense chips in display order. */
    fun withSplitEnabled(on: Boolean, ordered: List<Category>): EntryFormState {
        if (!on) return copy(splitEnabled = false, splitParts = emptyList(), focus = AmountTarget.Main)
        val other = ordered.firstOrNull { it.id != categoryId }?.id
        return copy(splitEnabled = true, splitParts = listOf(SplitPart(other, fraction = 0.5f)))
    }

    fun withSplitPartAdded(ordered: List<Category>): EntryFormState {
        if (splitParts.size >= MAX_SPLIT_PARTS - 1) return this
        val used = (listOf(categoryId) + splitParts.map { it.categoryId }).toSet()
        val next = ordered.firstOrNull { it.id !in used }?.id
        val parts = splitParts + SplitPart(next)
        return copy(splitParts = parts, focus = AmountTarget.Split(parts.lastIndex))
    }

    fun withSplitPartRemoved(index: Int): EntryFormState {
        if (index !in splitParts.indices) return this
        val parts = splitParts.toMutableList().also { it.removeAt(index) }
        return if (parts.isEmpty()) copy(splitEnabled = false, splitParts = emptyList(), focus = AmountTarget.Main)
        else copy(splitParts = parts, focus = AmountTarget.Main)
    }

    fun withSplitCategory(index: Int, id: Long): EntryFormState {
        if (index !in splitParts.indices || id == categoryId) return this
        return copy(
            splitParts = splitParts.mapIndexed { i, p ->
                when {
                    i == index -> p.copy(categoryId = id)
                    p.categoryId == id -> p.copy(categoryId = null)
                    else -> p
                }
            }
        )
    }

    /** Two-part slider: the second part's share of the total (0.05 … 0.95). */
    fun withSplitFraction(fraction: Float): EntryFormState {
        if (splitParts.size != 1) return this
        val f = fraction.coerceIn(0.05f, 0.95f)
        return copy(splitParts = listOf(splitParts[0].copy(fraction = f, amountExpr = "")))
    }

    // ── Loans ──

    fun withLoanAction(action: LoanAction): EntryFormState = copy(loanAction = action)
    fun withLoanPerson(name: String): EntryFormState = copy(loanPerson = name)
    fun withLoanDue(millis: Long?): EntryFormState = copy(loanDueMillis = millis)
    fun withLoanWallet(id: Long?): EntryFormState = copy(loanWalletId = id, walletTouched = true)

    // ── Reset ──

    /** The Clear button. */
    fun cleared(): EntryFormState = copy(
        amountExpr = "",
        entryCurrency = null,
        payee = "",
        note = "",
        tagIds = emptyList(),
        splitEnabled = false,
        splitParts = emptyList(),
        receivedExpr = null,
        receivedTyped = false,
        focus = AmountTarget.Main,
        loanPerson = "",
        loanDueMillis = null,
        categoryPinned = false
    )

    /** "Save & add another": keeps date, wallet(s), category, currency and tags; clears the rest. */
    fun clearedForNext(): EntryFormState = copy(
        amountExpr = "",
        payee = "",
        note = "",
        splitEnabled = false,
        splitParts = emptyList(),
        receivedExpr = null,
        receivedTyped = false,
        focus = AmountTarget.Main,
        loanPerson = "",
        loanDueMillis = null
    )

    companion object {
        /** The form for editing [tx] exactly as it was saved. */
        fun restoredFrom(tx: Transaction, tagIds: List<Long>, env: EntryEnv, base: EntryFormState = EntryFormState()): EntryFormState {
            val typedOther = tx.originalAmountMinor != null && tx.originalCurrency != null
            val expr = KeypadInput.plain(if (typedOther) tx.originalAmountMinor else tx.amountMinor)
            val entryCur = if (typedOther) tx.originalCurrency.takeIf { it != env.walletCurrency(tx.walletId) } else null
            val received = tx.transferTargetAmountMinor
                ?.takeIf { tx.type == TransactionType.TRANSFER }
                ?.let { KeypadInput.plain(it) }
            return base.copy(
                tab = EntryTab.of(tx.type),
                amountExpr = expr,
                entryCurrency = entryCur,
                categoryId = tx.categoryId,
                categoryPinned = true,
                walletId = tx.walletId,
                targetWalletId = tx.transferTargetWalletId ?: base.targetWalletId,
                receivedExpr = received,
                receivedTyped = false,
                tagIds = tagIds,
                payee = tx.payee,
                note = tx.note,
                dateMillis = tx.date,
                splitEnabled = false,
                splitParts = emptyList(),
                focus = AmountTarget.Main,
                walletTouched = true,
                currencyTouched = true,
                editing = tx,
                editingTagIds = tagIds,
                baseline = EditBaseline(expr, entryCur, tx.walletId, tx.transferTargetWalletId ?: base.targetWalletId, received)
            )
        }
    }
}

/** Colours offered to a category created from the sheet: the least-used one wins, in palette order. */
object EntryPalette {
    val colors: List<String> = listOf(
        "#8B78FF", "#1DB87E", "#D4A853", "#5B88FF", "#E26D8A", "#EB5353", "#F59E0B", "#38BDF8",
        "#FF6B6B", "#4ECDC4", "#A78BFA", "#34D399", "#60A5FA", "#F472B6", "#FB923C", "#9CA3AF"
    )

    fun pick(usedHexes: Collection<String>): String {
        val counts = usedHexes.groupingBy { it.trim().uppercase() }.eachCount()
        return colors.minByOrNull { counts[it.uppercase()] ?: 0 } ?: colors.first()
    }
}
