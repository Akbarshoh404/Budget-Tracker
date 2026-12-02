package uz.angrykitten.pulchi.data.local

import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import javax.inject.Inject

class DemoDataSeeder @Inject constructor(private val repository: BudgetRepository) {

    suspend fun seed() {
        val categories = repository.getAllCategories().first()
        val expenseCats = categories.filter { it.type == TransactionType.EXPENSE }
        val incomeCats = categories.filter { it.type == TransactionType.INCOME }
        if (expenseCats.isEmpty() || incomeCats.isEmpty()) return

        val random = java.util.Random(42L)
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L

        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 12)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        val salaryCat = incomeCats.first()
        repository.insertTransaction(
            Transaction(
                amountMinor = Money.fromMajor(3500.0).minorUnits,
                type = TransactionType.INCOME,
                categoryId = salaryCat.id,
                note = "Monthly salary",
                date = monthStart
            )
        )

        val expenseRanges = mapOf(
            "Food" to (5.0..50.0),
            "Transport" to (2.0..30.0),
            "Shopping" to (20.0..150.0),
            "Bills" to (30.0..200.0),
            "Health" to (10.0..80.0),
            "Entertainment" to (10.0..60.0),
            "Education" to (15.0..100.0),
            "Fitness" to (20.0..80.0),
            "Travel" to (50.0..300.0),
            "Other" to (5.0..40.0)
        )

        repeat(30) { dayOffset ->
            val dayMs2 = monthStart + dayOffset * dayMs
            if (dayMs2 > now) return@repeat
            val txCount = 2 + random.nextInt(3)
            repeat(txCount) {
                val cat = expenseCats[random.nextInt(expenseCats.size)]
                val range = expenseRanges[cat.name] ?: (5.0..50.0)
                val amount = range.start + random.nextDouble() * (range.endInclusive - range.start)
                repository.insertTransaction(
                    Transaction(
                        amountMinor = Money.fromMajor(amount).minorUnits,
                        type = TransactionType.EXPENSE,
                        categoryId = cat.id,
                        note = "",
                        date = dayMs2 + random.nextInt(43200) * 1000L
                    )
                )
            }
        }
    }
}
