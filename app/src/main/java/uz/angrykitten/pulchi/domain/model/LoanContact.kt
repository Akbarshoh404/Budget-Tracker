package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Grouping key shared by [LoanContact.nameKey], [LoanEvent.personKey] and [Debt.name]. */
fun loanPersonKey(name: String): String = name.trim().lowercase()

/** A person you lend to / borrow from. Debts link to a contact by [nameKey]. */
@Entity(tableName = "loan_people", indices = [Index(value = ["nameKey"], unique = true)])
data class LoanContact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameKey: String,          // name.trim().lowercase() — same key Debt rows are grouped by
    val phone: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
