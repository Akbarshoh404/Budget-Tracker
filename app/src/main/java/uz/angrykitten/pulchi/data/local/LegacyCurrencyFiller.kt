package uz.angrykitten.pulchi.data.local

import androidx.room.withTransaction

/**
 * Debts, savings goals and loan events gained a `currency` column in DB v6; NULL means "the base
 * currency" (legacy rows, or rows written by code that doesn't set it yet). This stamps those rows
 * with [base] so they keep their meaning if the base currency later changes. Idempotent and cheap,
 * so it runs on every app start (di/AppModule); [uz.angrykitten.pulchi.data.fx.BaseCurrencyChanger]
 * also runs it with the OLD base right before switching.
 *
 * Linked savings goals are left NULL: they follow their wallet's currency.
 */
object LegacyCurrencyFiller {
    suspend fun fill(db: AppDatabase, base: String) {
        db.withTransaction { fillInTransaction(db, base) }
    }

    /** Same as [fill] for callers already inside a Room transaction. */
    suspend fun fillInTransaction(db: AppDatabase, base: String) {
        db.debtDao().fillNullCurrency(base)
        db.savingsGoalDao().fillNullCurrency(base)
        db.loanEventDao().fillNullCurrency(base)
    }
}
