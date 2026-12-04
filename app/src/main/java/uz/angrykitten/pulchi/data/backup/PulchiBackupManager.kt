package uz.angrykitten.pulchi.data.backup

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import uz.angrykitten.pulchi.data.local.LoanBackfill
import uz.angrykitten.pulchi.data.repository.BackupRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class BackupPreview(
    val schemaVersion: Int,
    val createdAtMs: Long,
    val transactionCount: Int,
    val walletCount: Int,
    val categoryCount: Int,
    val goalCount: Int,
    val debtCount: Int,
    val isEncrypted: Boolean
)

/** Current backup format. v4 added `loanPeople` + `loanEvents`; older backups are backfilled on restore. */
private const val BACKUP_SCHEMA_VERSION = 4

@Singleton
class PulchiBackupManager @Inject constructor(
    private val repo: BackupRepository
) {
    suspend fun exportToBytes(passphrase: String? = null): Pair<ByteArray, BackupPreview> {
        val wallets = repo.walletDao.getAll().first()
        val categories = repo.categoryDao.getAll().first()
        val budgets = repo.budgetLimitDao.getAll().first()
        val transactions = repo.transactionDao.getAll().first()
        val goals = repo.savingsGoalDao.getAll().first()
        val debts = repo.debtDao.getAll().first()
        val recurring = repo.recurringDao.getAll().first()
        val templates = repo.templateDao.getAll().first()
        val tags = repo.tagDao.getAll().first()
        val loanPeople = repo.loanContactDao.getAll()
        val loanEvents = repo.loanEventDao.getAll()

        val now = System.currentTimeMillis()
        val root = JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("createdAtMs", now)
            put("wallets", JSONArray().apply {
                wallets.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("icon", w.icon)
                        put("startingBalanceMinor", w.startingBalanceMinor)
                        put("currency", w.currency)
                        put("exchangeRateToBase", w.exchangeRateToBase)
                        put("sortOrder", w.sortOrder)
                        put("isArchived", w.isArchived)
                        put("type", w.type.name)
                        put("colorHex", w.colorHex)
                    })
                }
            })
            put("categories", JSONArray().apply {
                categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("icon", c.icon)
                        put("colorHex", c.colorHex)
                        put("type", c.type.name)
                        put("isDefault", c.isDefault)
                        put("groupId", c.groupId ?: JSONObject.NULL)
                    })
                }
            })
            put("budgets", JSONArray().apply {
                budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("categoryId", b.categoryId)
                        put("monthlyLimitMinor", b.monthlyLimitMinor)
                        put("rolloverEnabled", b.rolloverEnabled)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("amountMinor", t.amountMinor)
                        put("type", t.type.name)
                        put("categoryId", t.categoryId)
                        put("date", t.date)
                        put("note", t.note)
                        put("payee", t.payee)
                        put("walletId", t.walletId ?: JSONObject.NULL)
                        put("transferTargetWalletId", t.transferTargetWalletId ?: JSONObject.NULL)
                        put("transferFeeMinor", t.transferFeeMinor)
                        put("originalAmountMinor", t.originalAmountMinor ?: JSONObject.NULL)
                        put("originalCurrency", t.originalCurrency ?: JSONObject.NULL)
                    })
                }
            })
            put("goals", JSONArray().apply {
                goals.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("name", g.name)
                        put("icon", g.icon)
                        put("targetAmountMinor", g.targetAmountMinor)
                        put("savedAmountMinor", g.savedAmountMinor)
                        put("deadline", g.deadline ?: JSONObject.NULL)
                        put("colorHex", g.colorHex)
                        put("celebratedMask", g.celebratedMask)
                    })
                }
            })
            put("debts", JSONArray().apply {
                debts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("totalAmountMinor", d.totalAmountMinor)
                        put("remainingAmountMinor", d.remainingAmountMinor)
                        put("interestRate", d.interestRate)
                        put("dueDate", d.dueDate ?: JSONObject.NULL)
                        put("colorHex", d.colorHex)
                        put("direction", d.direction.name)
                    })
                }
            })
            put("recurring", JSONArray().apply {
                recurring.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("categoryId", r.categoryId)
                        put("amountMinor", r.amountMinor)
                        put("type", r.type.name)
                        put("walletId", r.walletId ?: JSONObject.NULL)
                        put("frequency", r.frequency.name)
                        put("startDate", r.startDate)
                        put("endDate", r.endDate ?: JSONObject.NULL)
                        put("nextDue", r.nextDue)
                        put("note", r.note)
                        put("isPaused", r.isPaused)
                    })
                }
            })
            put("templates", JSONArray().apply {
                templates.forEach { tpl ->
                    put(JSONObject().apply {
                        put("id", tpl.id)
                        put("name", tpl.name)
                        put("categoryId", tpl.categoryId)
                        put("amountMinor", tpl.amountMinor)
                        put("type", tpl.type.name)
                        put("walletId", tpl.walletId ?: JSONObject.NULL)
                        put("note", tpl.note)
                    })
                }
            })
            put("tags", JSONArray().apply {
                tags.forEach { tag ->
                    put(JSONObject().apply {
                        put("id", tag.id)
                        put("name", tag.name)
                        put("colorHex", tag.colorHex)
                    })
                }
            })
            put("loanPeople", JSONArray().apply {
                loanPeople.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("nameKey", p.nameKey)
                        put("phone", p.phone)
                        put("note", p.note)
                        put("createdAt", p.createdAt)
                    })
                }
            })
            put("loanEvents", JSONArray().apply {
                loanEvents.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("personKey", e.personKey)
                        put("debtId", e.debtId ?: JSONObject.NULL)
                        put("kind", e.kind.name)
                        put("amountMinor", e.amountMinor)
                        put("date", e.date)
                        put("note", e.note)
                    })
                }
            })
        }

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(root.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val rawZip = zipOut.toByteArray()
        val finalBytes = if (!passphrase.isNullOrBlank()) {
            BackupCrypto.encrypt(rawZip, passphrase)
        } else {
            rawZip
        }

        val preview = BackupPreview(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            createdAtMs = now,
            transactionCount = transactions.size,
            walletCount = wallets.size,
            categoryCount = categories.size,
            goalCount = goals.size,
            debtCount = debts.size,
            isEncrypted = !passphrase.isNullOrBlank()
        )
        return finalBytes to preview
    }

    suspend fun exportToStream(outputStream: OutputStream, passphrase: String? = null): BackupPreview {
        val (bytes, preview) = exportToBytes(passphrase)
        outputStream.use { it.write(bytes) }
        return preview
    }

    fun inspectBackup(bytes: ByteArray, passphrase: String? = null): BackupPreview {
        val encrypted = BackupCrypto.isEncrypted(bytes)
        val zipBytes = if (encrypted) {
            if (passphrase.isNullOrBlank()) {
                return BackupPreview(3, 0L, 0, 0, 0, 0, 0, isEncrypted = true)
            }
            BackupCrypto.decrypt(bytes, passphrase)
        } else {
            bytes
        }
        val root = extractJson(zipBytes)
        return BackupPreview(
            schemaVersion = root.optInt("schemaVersion", 3),
            createdAtMs = root.optLong("createdAtMs", 0L),
            transactionCount = root.optJSONArray("transactions")?.length() ?: 0,
            walletCount = root.optJSONArray("wallets")?.length() ?: 0,
            categoryCount = root.optJSONArray("categories")?.length() ?: 0,
            goalCount = root.optJSONArray("goals")?.length() ?: 0,
            debtCount = root.optJSONArray("debts")?.length() ?: 0,
            isEncrypted = encrypted
        )
    }

    suspend fun restoreFromBytes(
        bytes: ByteArray,
        passphrase: String? = null,
        replaceExisting: Boolean = true
    ): BackupPreview {
        val encrypted = BackupCrypto.isEncrypted(bytes)
        val zipBytes = if (encrypted) {
            BackupCrypto.decrypt(bytes, passphrase.orEmpty())
        } else {
            bytes
        }
        val root = extractJson(zipBytes)

        repo.database.withTransaction {
            if (replaceExisting) {
                repo.database.clearAllTables()
            }
            val wallets = root.optJSONArray("wallets") ?: JSONArray()
            for (i in 0 until wallets.length()) {
                val o = wallets.getJSONObject(i)
                repo.walletDao.insert(
                    Wallet(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = o.getString("name"),
                        icon = o.optString("icon", "💵"),
                        startingBalanceMinor = o.optLong("startingBalanceMinor", 0L),
                        currency = o.optString("currency", "$"),
                        exchangeRateToBase = o.optDouble("exchangeRateToBase", 1.0),
                        sortOrder = o.optInt("sortOrder", i),
                        isArchived = o.optBoolean("isArchived", false),
                        type = runCatching { WalletType.valueOf(o.optString("type", "CASH")) }.getOrDefault(WalletType.CASH),
                        colorHex = o.optString("colorHex", "#8B78FF")
                    )
                )
            }

            val categories = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until categories.length()) {
                val o = categories.getJSONObject(i)
                repo.categoryDao.insert(
                    Category(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = o.getString("name"),
                        icon = o.optString("icon", "🏷️"),
                        colorHex = o.optString("colorHex", "#8B78FF"),
                        type = TransactionType.valueOf(o.getString("type")),
                        isDefault = o.optBoolean("isDefault", false),
                        groupId = if (o.isNull("groupId")) null else o.optLong("groupId")
                    )
                )
            }

            val budgets = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budgets.length()) {
                val o = budgets.getJSONObject(i)
                repo.budgetLimitDao.insert(
                    BudgetLimit(
                        categoryId = o.getLong("categoryId"),
                        monthlyLimitMinor = o.getLong("monthlyLimitMinor"),
                        rolloverEnabled = o.optBoolean("rolloverEnabled", false)
                    )
                )
            }

            val transactions = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until transactions.length()) {
                val o = transactions.getJSONObject(i)
                repo.transactionDao.insert(
                    Transaction(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        categoryId = o.getLong("categoryId"),
                        date = o.getLong("date"),
                        note = o.optString("note", ""),
                        payee = o.optString("payee", ""),
                        walletId = if (o.isNull("walletId")) null else o.optLong("walletId"),
                        transferTargetWalletId = if (o.isNull("transferTargetWalletId")) null else o.optLong("transferTargetWalletId"),
                        transferFeeMinor = o.optLong("transferFeeMinor", 0L),
                        originalAmountMinor = if (!o.has("originalAmountMinor") || o.isNull("originalAmountMinor")) null else o.optLong("originalAmountMinor"),
                        originalCurrency = if (!o.has("originalCurrency") || o.isNull("originalCurrency")) null else o.optString("originalCurrency")
                    )
                )
            }

            val goals = root.optJSONArray("goals") ?: JSONArray()
            for (i in 0 until goals.length()) {
                val o = goals.getJSONObject(i)
                repo.savingsGoalDao.insert(
                    SavingsGoal(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = o.getString("name"),
                        icon = o.optString("icon", "🎯"),
                        targetAmountMinor = o.getLong("targetAmountMinor"),
                        savedAmountMinor = o.optLong("savedAmountMinor", 0L),
                        deadline = if (o.isNull("deadline")) null else o.optLong("deadline"),
                        colorHex = o.optString("colorHex", "#8B78FF"),
                        celebratedMask = o.optInt("celebratedMask", 0)
                    )
                )
            }

            val debts = root.optJSONArray("debts") ?: JSONArray()
            val restoredDebts = mutableListOf<Debt>()
            val debtIdMap = HashMap<Long, Long>() // backup id -> row id
            for (i in 0 until debts.length()) {
                val o = debts.getJSONObject(i)
                val debt = Debt(
                    id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                    name = o.getString("name"),
                    totalAmountMinor = o.getLong("totalAmountMinor"),
                    remainingAmountMinor = o.getLong("remainingAmountMinor"),
                    interestRate = o.optDouble("interestRate", 0.0),
                    dueDate = if (o.isNull("dueDate")) null else o.optLong("dueDate"),
                    colorHex = o.optString("colorHex", "#EB5353"),
                    direction = runCatching { DebtDirection.valueOf(o.optString("direction", "I_OWE")) }.getOrDefault(DebtDirection.I_OWE)
                )
                val newId = repo.debtDao.insert(debt)
                if (o.has("id")) debtIdMap[o.optLong("id")] = newId
                restoredDebts += debt.copy(id = newId)
            }

            val recurring = root.optJSONArray("recurring") ?: JSONArray()
            for (i in 0 until recurring.length()) {
                val o = recurring.getJSONObject(i)
                repo.recurringDao.insert(
                    RecurringTransaction(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        categoryId = o.getLong("categoryId"),
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        walletId = if (o.isNull("walletId")) null else o.optLong("walletId"),
                        frequency = RecurringFrequency.valueOf(o.getString("frequency")),
                        startDate = o.getLong("startDate"),
                        endDate = if (o.isNull("endDate")) null else o.optLong("endDate"),
                        nextDue = o.getLong("nextDue"),
                        note = o.optString("note", ""),
                        isPaused = o.optBoolean("isPaused", false)
                    )
                )
            }

            val templates = root.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until templates.length()) {
                val o = templates.getJSONObject(i)
                repo.templateDao.insert(
                    TransactionTemplate(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = o.getString("name"),
                        categoryId = o.getLong("categoryId"),
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        walletId = if (o.isNull("walletId")) null else o.optLong("walletId"),
                        note = o.optString("note", "")
                    )
                )
            }

            val tags = root.optJSONArray("tags") ?: JSONArray()
            for (i in 0 until tags.length()) {
                val o = tags.getJSONObject(i)
                repo.tagDao.insertTag(
                    Tag(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = o.getString("name"),
                        colorHex = o.optString("colorHex", "#8B78FF")
                    )
                )
            }

            restoreLoans(root, replaceExisting, restoredDebts, debtIdMap)
        }

        return inspectBackup(bytes, passphrase)
    }

    /**
     * Restores `loanPeople` / `loanEvents` (v4+). Backups without them get the same backfill as
     * DB migration 3->4, computed from the debts just restored. Every restored debt's person is
     * guaranteed a contact either way.
     */
    private suspend fun restoreLoans(
        root: JSONObject,
        replaceExisting: Boolean,
        restoredDebts: List<Debt>,
        debtIdMap: Map<Long, Long>
    ) {
        val now = System.currentTimeMillis()
        val people = root.optJSONArray("loanPeople")
        if (people != null) {
            for (i in 0 until people.length()) {
                val o = people.getJSONObject(i)
                val name = o.getString("name")
                repo.loanContactDao.insert(
                    LoanContact(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        name = name,
                        nameKey = o.optString("nameKey", "").ifEmpty { loanPersonKey(name) },
                        phone = o.optString("phone", ""),
                        note = o.optString("note", ""),
                        createdAt = o.optLong("createdAt", now)
                    )
                )
            }
        }
        // INSERT OR IGNORE: fills in anyone missing without touching existing contacts.
        repo.loanContactDao.insertAll(LoanBackfill.contactsFor(restoredDebts, now))

        val events = root.optJSONArray("loanEvents")
        if (events != null) {
            for (i in 0 until events.length()) {
                val o = events.getJSONObject(i)
                val kind = runCatching { LoanEventKind.valueOf(o.getString("kind")) }.getOrNull() ?: continue
                repo.loanEventDao.insert(
                    LoanEvent(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        personKey = o.getString("personKey"),
                        debtId = if (o.isNull("debtId")) null else debtIdMap[o.optLong("debtId")],
                        kind = kind,
                        amountMinor = o.getLong("amountMinor"),
                        date = o.getLong("date"),
                        note = o.optString("note", "")
                    )
                )
            }
        } else {
            repo.loanEventDao.insertAll(LoanBackfill.eventsFor(restoredDebts, now))
        }
    }

    private fun extractJson(zipBytes: ByteArray): JSONObject {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "backup.json") {
                    val text = zis.bufferedReader(Charsets.UTF_8).readText()
                    return JSONObject(text)
                }
                entry = zis.nextEntry
            }
        }
        error("Invalid .pulchi archive: missing backup.json")
    }
}
