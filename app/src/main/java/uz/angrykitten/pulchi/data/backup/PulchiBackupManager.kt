package uz.angrykitten.pulchi.data.backup

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.LegacyCurrencyFiller
import uz.angrykitten.pulchi.data.local.LoanBackfill
import uz.angrykitten.pulchi.data.repository.BackupRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.data.attachments.ReceiptStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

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

/** The archive's backup.json is larger than [PulchiBackupManager.MAX_JSON_BYTES] (corrupt or a zip bomb). */
class BackupTooLargeException(limit: Long) : IOException("backup.json exceeds $limit bytes")

/**
 * Current backup format.
 *  - v4 added `loanPeople` + `loanEvents` (older backups are backfilled on restore).
 *  - v5 added `transactionTags`, `categoryGroups`, `savedSearches`, `settings`, transaction
 *    `createdAt` / `splitGroupId` / `transferTargetAmountMinor`, category `iconKey`, and the DB v6
 *    `currency` / `linkedWalletId` / loan `walletId` columns. Every older field stays readable.
 *  - v6 added `settings.overallBudgetMinor` + `settings.overallBudgetCurrency` (the overall
 *    monthly budget and the base currency it is denominated in; absent in older backups).
 */
const val BACKUP_SCHEMA_VERSION = 6

@Singleton
class PulchiBackupManager @Inject constructor(
    private val repo: BackupRepository,
    private val prefs: UserPreferences,
    /** Receipt photos travel in the archive as `receipts/<transactionId>/<file>.jpg` (null = none). */
    private val receipts: ReceiptStore? = null,
    /**
     * Rates used to keep the overall monthly budget's value when a restore changes the base
     * currency (production: the live table via di/AppModule; null = the bundled table).
     */
    private val fxRates: FxRateSource? = null
) {
    /** Size of the receipt photos a backup will carry (the backup screen warns above [RECEIPTS_WARN_BYTES]). */
    suspend fun receiptsBytes(): Long =
        receipts?.let { withContext(Dispatchers.IO) { runCatching { it.totalBytes() }.getOrDefault(0L) } } ?: 0L

    suspend fun exportToBytes(passphrase: String? = null): Pair<ByteArray, BackupPreview> {
        val db = repo.database
        // One read transaction so the archive is a consistent snapshot.
        val data = db.withTransaction {
            ExportData(
                wallets = repo.walletDao.getAllOnce(),
                categories = repo.categoryDao.getAllOnce(),
                groups = repo.categoryGroupDao.getAllOnce(),
                budgets = repo.budgetLimitDao.getAllOnce(),
                transactions = repo.transactionDao.getAllOnce(),
                transactionTags = repo.tagDao.getAllTransactionTags(),
                goals = repo.savingsGoalDao.getAllOnce(),
                debts = repo.debtDao.getAllOnce(),
                recurring = repo.recurringDao.getAllOnce(),
                templates = repo.templateDao.getAllOnce(),
                tags = repo.tagDao.getAllOnce(),
                loanPeople = repo.loanContactDao.getAll(),
                loanEvents = repo.loanEventDao.getAll(),
                savedSearches = repo.savedSearchDao.getAllOnce()
            )
        }
        // Auto-capture inbox (agent "capture"): parsed fields only, never notification text.
        val captured = runCatching { repo.database.capturedPaymentDao().getAllOnce() }.getOrDefault(emptyList())
        val baseCurrency = prefs.currencySymbol.first()
        val monthStartDay = prefs.monthStartDay.first()
        val manualIds = prefs.fxManualWalletIds.first()
        val overallBudget = prefs.overallBudgetMinor.first()

        val now = System.currentTimeMillis()
        val root = JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("createdAtMs", now)
            put("settings", JSONObject().apply {
                put("currencySymbol", baseCurrency)
                put("monthStartDay", monthStartDay)
                put("fxManualWalletIds", JSONArray().apply { manualIds.sorted().forEach { put(it) } })
                // 0 = no overall budget; always written so a restore can tell "none" from "old backup".
                put("overallBudgetMinor", overallBudget)
                put("overallBudgetCurrency", baseCurrency)
            })
            put("wallets", JSONArray().apply {
                data.wallets.forEach { w ->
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
            put("categoryGroups", JSONArray().apply {
                data.groups.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("name", g.name)
                        put("sortOrder", g.sortOrder)
                    })
                }
            })
            put("categories", JSONArray().apply {
                data.categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("icon", c.icon)
                        put("colorHex", c.colorHex)
                        put("type", c.type.name)
                        put("isDefault", c.isDefault)
                        put("groupId", c.groupId.orJsonNull())
                        put("iconKey", c.iconKey.orJsonNull())
                    })
                }
            })
            put("budgets", JSONArray().apply {
                data.budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("categoryId", b.categoryId)
                        put("monthlyLimitMinor", b.monthlyLimitMinor)
                        put("rolloverEnabled", b.rolloverEnabled)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                data.transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("amountMinor", t.amountMinor)
                        put("type", t.type.name)
                        put("categoryId", t.categoryId)
                        put("date", t.date)
                        put("createdAt", t.createdAt)
                        put("note", t.note)
                        put("payee", t.payee)
                        put("walletId", t.walletId.orJsonNull())
                        put("transferTargetWalletId", t.transferTargetWalletId.orJsonNull())
                        put("transferFeeMinor", t.transferFeeMinor)
                        put("transferTargetAmountMinor", t.transferTargetAmountMinor.orJsonNull())
                        put("splitGroupId", t.splitGroupId.orJsonNull())
                        put("originalAmountMinor", t.originalAmountMinor.orJsonNull())
                        put("originalCurrency", t.originalCurrency.orJsonNull())
                    })
                }
            })
            put("transactionTags", JSONArray().apply {
                data.transactionTags.forEach { tt ->
                    put(JSONObject().apply {
                        put("transactionId", tt.transactionId)
                        put("tagId", tt.tagId)
                    })
                }
            })
            put("goals", JSONArray().apply {
                data.goals.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("name", g.name)
                        put("icon", g.icon)
                        put("targetAmountMinor", g.targetAmountMinor)
                        put("savedAmountMinor", g.savedAmountMinor)
                        put("deadline", g.deadline.orJsonNull())
                        put("colorHex", g.colorHex)
                        put("celebratedMask", g.celebratedMask)
                        put("currency", g.currency.orJsonNull())
                        put("linkedWalletId", g.linkedWalletId.orJsonNull())
                    })
                }
            })
            put("debts", JSONArray().apply {
                data.debts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("totalAmountMinor", d.totalAmountMinor)
                        put("remainingAmountMinor", d.remainingAmountMinor)
                        put("interestRate", d.interestRate)
                        put("dueDate", d.dueDate.orJsonNull())
                        put("colorHex", d.colorHex)
                        put("direction", d.direction.name)
                        put("currency", d.currency.orJsonNull())
                    })
                }
            })
            put("recurring", JSONArray().apply {
                data.recurring.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("categoryId", r.categoryId)
                        put("amountMinor", r.amountMinor)
                        put("type", r.type.name)
                        put("walletId", r.walletId.orJsonNull())
                        put("frequency", r.frequency.name)
                        put("startDate", r.startDate)
                        put("endDate", r.endDate.orJsonNull())
                        put("nextDue", r.nextDue)
                        put("note", r.note)
                        put("isPaused", r.isPaused)
                        put("currency", r.currency.orJsonNull())
                    })
                }
            })
            put("templates", JSONArray().apply {
                data.templates.forEach { tpl ->
                    put(JSONObject().apply {
                        put("id", tpl.id)
                        put("name", tpl.name)
                        put("categoryId", tpl.categoryId)
                        put("amountMinor", tpl.amountMinor)
                        put("type", tpl.type.name)
                        put("walletId", tpl.walletId.orJsonNull())
                        put("note", tpl.note)
                    })
                }
            })
            put("tags", JSONArray().apply {
                data.tags.forEach { tag ->
                    put(JSONObject().apply {
                        put("id", tag.id)
                        put("name", tag.name)
                        put("colorHex", tag.colorHex)
                    })
                }
            })
            put("loanPeople", JSONArray().apply {
                data.loanPeople.forEach { p ->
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
                data.loanEvents.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("personKey", e.personKey)
                        put("debtId", e.debtId.orJsonNull())
                        put("kind", e.kind.name)
                        put("amountMinor", e.amountMinor)
                        put("date", e.date)
                        put("note", e.note)
                        put("currency", e.currency.orJsonNull())
                        put("walletId", e.walletId.orJsonNull())
                    })
                }
            })
            put("savedSearches", JSONArray().apply {
                data.savedSearches.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("query", s.query)
                        put("createdAt", s.createdAt)
                    })
                }
            })
            put("capturedPayments", JSONArray().apply {
                captured.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("amountMinor", c.amountMinor)
                        put("currency", c.currency)
                        put("merchant", c.merchant)
                        put("cardLast4", c.cardLast4.orJsonNull())
                        put("direction", c.direction.name)
                        put("sourcePackage", c.sourcePackage)
                        put("postedAt", c.postedAt)
                        put("capturedAt", c.capturedAt)
                        put("dedupeHash", c.dedupeHash)
                        put("status", c.status.name)
                        put("transactionId", c.transactionId.orJsonNull())
                    })
                }
            })
        }

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(root.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            writeReceipts(zos, data.transactions.mapTo(HashSet()) { it.id })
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
            transactionCount = data.transactions.size,
            walletCount = data.wallets.size,
            categoryCount = data.categories.size,
            goalCount = data.goals.size,
            debtCount = data.debts.size,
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

    /**
     * Restores a backup of any schema version. With [replaceExisting] all data (and the base
     * currency, month start day and manual-rate wallets) is replaced and ids are kept; otherwise
     * rows are appended with new ids and every reference between them is remapped.
     */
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
        val settings = root.optJSONObject("settings")
        val restoredBase = settings?.optStringOrNull("currencySymbol")?.takeIf { it.isNotBlank() }
        // Legacy rows (no currency) are in the backup's base when known, else in today's base.
        val deviceBase = prefs.currencySymbol.first()
        val legacyBase = (if (replaceExisting) restoredBase else null) ?: deviceBase

        val walletIdMap = HashMap<Long, Long>()
        val txIdMap = HashMap<Long, Long>()
        repo.database.withTransaction {
            if (replaceExisting) {
                repo.database.clearAllTables()
            }
            fun keepId(o: JSONObject): Long = if (replaceExisting) o.optLong("id", 0L) else 0L
            // Merging gives every split group a fresh id (consistent within this restore), so
            // restoring the same backup twice doesn't fuse its splits with the first copy's.
            val splitGroupIdMap = HashMap<String, String>()
            fun splitGroup(old: String?): String? =
                if (old == null || replaceExisting) old
                else splitGroupIdMap.getOrPut(old) { java.util.UUID.randomUUID().toString() }

            val wallets = root.optJSONArray("wallets") ?: JSONArray()
            for (i in 0 until wallets.length()) {
                val o = wallets.getJSONObject(i)
                val newId = repo.walletDao.insert(
                    Wallet(
                        id = keepId(o),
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
                if (o.has("id")) walletIdMap[o.optLong("id")] = newId
            }
            fun wallet(old: Long?): Long? = old?.let { walletIdMap[it] ?: it }

            val groupIdMap = HashMap<Long, Long>()
            val groups = root.optJSONArray("categoryGroups") ?: JSONArray()
            for (i in 0 until groups.length()) {
                val o = groups.getJSONObject(i)
                val newId = repo.categoryGroupDao.insert(
                    CategoryGroup(id = keepId(o), name = o.getString("name"), sortOrder = o.optInt("sortOrder", i))
                )
                if (o.has("id")) groupIdMap[o.optLong("id")] = newId
            }

            val categoryIdMap = HashMap<Long, Long>()
            val categories = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until categories.length()) {
                val o = categories.getJSONObject(i)
                val oldGroup = o.optLongOrNull("groupId")
                val newId = repo.categoryDao.insert(
                    Category(
                        id = keepId(o),
                        name = o.getString("name"),
                        icon = o.optString("icon", "🏷️"),
                        colorHex = o.optString("colorHex", "#8B78FF"),
                        type = TransactionType.valueOf(o.getString("type")),
                        isDefault = o.optBoolean("isDefault", false),
                        groupId = oldGroup?.let { groupIdMap[it] ?: if (replaceExisting) it else null },
                        iconKey = o.optStringOrNull("iconKey")
                    )
                )
                if (o.has("id") && newId > 0L) categoryIdMap[o.optLong("id")] = newId
            }
            fun category(old: Long): Long = categoryIdMap[old] ?: old

            val tagIdMap = HashMap<Long, Long>()
            val tags = root.optJSONArray("tags") ?: JSONArray()
            for (i in 0 until tags.length()) {
                val o = tags.getJSONObject(i)
                val newId = repo.tagDao.insertTag(
                    Tag(id = keepId(o), name = o.getString("name"), colorHex = o.optString("colorHex", "#8B78FF"))
                )
                if (o.has("id")) tagIdMap[o.optLong("id")] = newId
            }

            val budgets = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budgets.length()) {
                val o = budgets.getJSONObject(i)
                repo.budgetLimitDao.insert(
                    BudgetLimit(
                        categoryId = category(o.getLong("categoryId")),
                        monthlyLimitMinor = o.getLong("monthlyLimitMinor"),
                        rolloverEnabled = o.optBoolean("rolloverEnabled", false)
                    )
                )
            }

            val transactions = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until transactions.length()) {
                val o = transactions.getJSONObject(i)
                val date = o.getLong("date")
                val newId = repo.transactionDao.insert(
                    Transaction(
                        id = keepId(o),
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        categoryId = category(o.getLong("categoryId")),
                        date = date,
                        createdAt = o.optLong("createdAt", date),
                        note = o.optString("note", ""),
                        payee = o.optString("payee", ""),
                        walletId = wallet(o.optLongOrNull("walletId")),
                        transferTargetWalletId = wallet(o.optLongOrNull("transferTargetWalletId")),
                        transferFeeMinor = o.optLong("transferFeeMinor", 0L),
                        transferTargetAmountMinor = o.optLongOrNull("transferTargetAmountMinor"),
                        splitGroupId = splitGroup(o.optStringOrNull("splitGroupId")),
                        originalAmountMinor = o.optLongOrNull("originalAmountMinor"),
                        originalCurrency = o.optStringOrNull("originalCurrency")
                    )
                )
                if (o.has("id")) txIdMap[o.optLong("id")] = newId
            }

            val links = root.optJSONArray("transactionTags") ?: JSONArray()
            val restoredLinks = ArrayList<TransactionTag>(links.length())
            for (i in 0 until links.length()) {
                val o = links.getJSONObject(i)
                val txId = txIdMap[o.optLong("transactionId")] ?: continue
                val tagId = tagIdMap[o.optLong("tagId")] ?: continue
                restoredLinks += TransactionTag(transactionId = txId, tagId = tagId)
            }
            if (restoredLinks.isNotEmpty()) repo.tagDao.insertTransactionTags(restoredLinks)

            val goals = root.optJSONArray("goals") ?: JSONArray()
            for (i in 0 until goals.length()) {
                val o = goals.getJSONObject(i)
                repo.savingsGoalDao.insert(
                    SavingsGoal(
                        id = keepId(o),
                        name = o.getString("name"),
                        icon = o.optString("icon", "🎯"),
                        targetAmountMinor = o.getLong("targetAmountMinor"),
                        savedAmountMinor = o.optLong("savedAmountMinor", 0L),
                        deadline = o.optLongOrNull("deadline"),
                        colorHex = o.optString("colorHex", "#8B78FF"),
                        celebratedMask = o.optInt("celebratedMask", 0),
                        currency = o.optStringOrNull("currency"),
                        linkedWalletId = o.optLongOrNull("linkedWalletId")?.let { walletIdMap[it] }
                    )
                )
            }

            val debts = root.optJSONArray("debts") ?: JSONArray()
            val restoredDebts = mutableListOf<Debt>()
            val debtIdMap = HashMap<Long, Long>() // backup id -> row id
            for (i in 0 until debts.length()) {
                val o = debts.getJSONObject(i)
                val debt = Debt(
                    id = keepId(o),
                    name = o.getString("name"),
                    totalAmountMinor = o.getLong("totalAmountMinor"),
                    remainingAmountMinor = o.getLong("remainingAmountMinor"),
                    interestRate = o.optDouble("interestRate", 0.0),
                    dueDate = o.optLongOrNull("dueDate"),
                    colorHex = o.optString("colorHex", "#EB5353"),
                    direction = runCatching { DebtDirection.valueOf(o.optString("direction", "I_OWE")) }.getOrDefault(DebtDirection.I_OWE),
                    currency = o.optStringOrNull("currency")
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
                        id = keepId(o),
                        categoryId = category(o.getLong("categoryId")),
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        walletId = wallet(o.optLongOrNull("walletId")),
                        frequency = RecurringFrequency.valueOf(o.getString("frequency")),
                        startDate = o.getLong("startDate"),
                        endDate = o.optLongOrNull("endDate"),
                        nextDue = o.getLong("nextDue"),
                        note = o.optString("note", ""),
                        isPaused = o.optBoolean("isPaused", false),
                        // Optional: backups made before DB v9 have no rule currency (= wallet's).
                        currency = o.optStringOrNull("currency")?.takeIf { it.isNotBlank() }
                    )
                )
            }

            val templates = root.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until templates.length()) {
                val o = templates.getJSONObject(i)
                repo.templateDao.insert(
                    TransactionTemplate(
                        id = keepId(o),
                        name = o.getString("name"),
                        categoryId = category(o.getLong("categoryId")),
                        amountMinor = o.getLong("amountMinor"),
                        type = TransactionType.valueOf(o.getString("type")),
                        walletId = wallet(o.optLongOrNull("walletId")),
                        note = o.optString("note", "")
                    )
                )
            }

            restoreLoans(root, replaceExisting, restoredDebts, debtIdMap, walletIdMap)

            val searches = root.optJSONArray("savedSearches") ?: JSONArray()
            for (i in 0 until searches.length()) {
                val o = searches.getJSONObject(i)
                repo.savedSearchDao.insert(
                    SavedSearch(
                        id = keepId(o),
                        name = o.getString("name"),
                        query = o.optString("query", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            restoreCapturedPayments(root, replaceExisting, txIdMap)

            repo.tagDao.deleteOrphanLinks()
            LegacyCurrencyFiller.fillInTransaction(repo.database, legacyBase)
        }

        // Before restoreSettings changes the base: the device's budget is in [deviceBase].
        val deviceBudget = prefs.overallBudgetMinor.first()
        restoreSettings(settings, replaceExisting, restoredBase, walletIdMap)
        restoreOverallBudget(settings, replaceExisting, deviceBase, deviceBudget)
        restoreReceipts(zipBytes, txIdMap, replaceExisting)
        return inspectBackup(bytes, passphrase)
    }

    /**
     * Base currency + month start are only taken over when replacing everything (merged rows keep
     * their own currencies). Manual-rate flags are re-attached to the restored wallets' new ids.
     */
    private suspend fun restoreSettings(
        settings: JSONObject?,
        replaceExisting: Boolean,
        restoredBase: String?,
        walletIdMap: Map<Long, Long>
    ) {
        if (settings == null) return
        if (replaceExisting) {
            restoredBase?.let { prefs.setCurrencySymbol(it) }
            if (settings.has("monthStartDay")) {
                prefs.setMonthStartDay(settings.optInt("monthStartDay", 1).coerceIn(1, 28))
            }
            prefs.fxManualWalletIds.first().forEach { prefs.setWalletManualRate(it, manual = false) }
        }
        val manual = settings.optJSONArray("fxManualWalletIds") ?: return
        for (i in 0 until manual.length()) {
            val newId = walletIdMap[manual.optLong(i)] ?: continue
            prefs.setWalletManualRate(newId, manual = true)
        }
    }

    /**
     * The overall monthly budget is a base-currency amount, so it must follow the base currency:
     *  - replace + backup has it (v6+): take the backup's figure, converted from the currency it
     *    was saved in to the resulting base (0 = the backup had none → cleared);
     *  - replace + older backup: keep the device's budget but convert it when the restore
     *    changed the base currency (5,000,000 UZS must not turn into 5,000,000 $);
     *  - merge: the base never changes; only an unset device budget is filled from the backup.
     * An unknown rate keeps the amount unchanged.
     */
    private suspend fun restoreOverallBudget(
        settings: JSONObject?,
        replaceExisting: Boolean,
        deviceBase: String,
        deviceBudget: Long
    ) {
        val resultingBase = prefs.currencySymbol.first()
        val hasBackupBudget = settings != null && settings.has("overallBudgetMinor") && !settings.isNull("overallBudgetMinor")
        val backupBudget = if (hasBackupBudget) settings!!.optLong("overallBudgetMinor", 0L).coerceAtLeast(0L) else 0L
        val backupCurrency = settings?.optStringOrNull("overallBudgetCurrency")?.takeIf { it.isNotBlank() }
            ?: settings?.optStringOrNull("currencySymbol")?.takeIf { it.isNotBlank() }
            ?: resultingBase
        when {
            replaceExisting && hasBackupBudget ->
                prefs.setOverallBudgetMinor(convertBudget(backupBudget, backupCurrency, resultingBase))
            replaceExisting -> if (deviceBudget > 0L && deviceBase != resultingBase) {
                prefs.setOverallBudgetMinor(convertBudget(deviceBudget, deviceBase, resultingBase))
            }
            deviceBudget <= 0L && backupBudget > 0L ->
                prefs.setOverallBudgetMinor(convertBudget(backupBudget, backupCurrency, resultingBase))
        }
    }

    /** [minor] from [from] to [to]; unchanged when the rate is unknown or not a usable number. */
    private fun convertBudget(minor: Long, from: String, to: String): Long {
        if (minor <= 0L || from == to) return minor
        val rate = runCatching { (fxRates ?: BUNDLED_RATES).rate(from, to) }.getOrNull()
            ?.takeIf { it > 0.0 && !it.isNaN() && !it.isInfinite() }
            ?: return minor
        val converted = minor * rate
        return if (converted >= Long.MAX_VALUE.toDouble()) minor else converted.roundToLong().coerceAtLeast(1L)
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
        debtIdMap: Map<Long, Long>,
        walletIdMap: Map<Long, Long>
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
                        debtId = o.optLongOrNull("debtId")?.let { debtIdMap[it] },
                        kind = kind,
                        amountMinor = o.getLong("amountMinor"),
                        date = o.getLong("date"),
                        note = o.optString("note", ""),
                        currency = o.optStringOrNull("currency"),
                        walletId = o.optLongOrNull("walletId")?.let { walletIdMap[it] }
                    )
                )
            }
        } else {
            repo.loanEventDao.insertAll(LoanBackfill.eventsFor(restoredDebts, now))
        }
    }

    private fun extractJson(zipBytes: ByteArray): JSONObject = extractJson(zipBytes, MAX_JSON_BYTES)

    /** Restores the auto-capture inbox (`capturedPayments`, absent in older backups). */
    private suspend fun restoreCapturedPayments(root: JSONObject, replaceExisting: Boolean, txIdMap: Map<Long, Long>) {
        val arr = root.optJSONArray("capturedPayments") ?: return
        val dao = repo.database.capturedPaymentDao()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            runCatching {
                dao.insert(
                    uz.angrykitten.pulchi.capture.CapturedPayment(
                        id = if (replaceExisting) o.optLong("id", 0L) else 0L,
                        amountMinor = o.getLong("amountMinor"),
                        currency = o.getString("currency"),
                        merchant = o.optString("merchant", ""),
                        cardLast4 = o.optStringOrNull("cardLast4"),
                        direction = runCatching { uz.angrykitten.pulchi.capture.CaptureDirection.valueOf(o.getString("direction")) }
                            .getOrDefault(uz.angrykitten.pulchi.capture.CaptureDirection.DEBIT),
                        sourcePackage = o.optString("sourcePackage", ""),
                        postedAt = o.getLong("postedAt"),
                        capturedAt = o.optLong("capturedAt", o.getLong("postedAt")),
                        dedupeHash = o.optString("dedupeHash", ""),
                        status = runCatching { uz.angrykitten.pulchi.capture.CaptureStatus.valueOf(o.getString("status")) }
                            .getOrDefault(uz.angrykitten.pulchi.capture.CaptureStatus.PENDING),
                        transactionId = o.optLongOrNull("transactionId")?.let { txIdMap[it] }
                    )
                )
            }
        }
    }

    /** Adds every saved receipt of an exported transaction as `receipts/<id>/<name>`. */
    private suspend fun writeReceipts(zos: ZipOutputStream, exportedIds: Set<Long>) {
        val store = receipts ?: return
        val all = withContext(Dispatchers.IO) { runCatching { store.all() }.getOrDefault(emptyMap()) }
        withContext(Dispatchers.IO) {
            all.filterKeys { it in exportedIds }.forEach { (id, files) ->
                files.forEach { f ->
                    runCatching {
                        val bytes = f.readBytes()
                        zos.putNextEntry(ZipEntry("$RECEIPTS_PREFIX$id/${f.name}"))
                        zos.write(bytes)
                        zos.closeEntry()
                    }
                }
            }
        }
    }

    /**
     * Restores `receipts/<oldId>/<name>` entries onto the restored transactions ([txIdMap]: backup
     * id -> new row id). Replacing everything first drops the device's current receipts.
     */
    private suspend fun restoreReceipts(zipBytes: ByteArray, txIdMap: Map<Long, Long>, replaceExisting: Boolean) {
        val store = receipts ?: return
        withContext(Dispatchers.IO) {
            if (replaceExisting) store.clearAll()
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val parsed = parseReceiptEntry(entry.name)
                    val newId = parsed?.let { txIdMap[it.first] }
                    if (!entry.isDirectory && parsed != null && newId != null) {
                        runCatching { store.importPhoto(newId, parsed.second, zis) }
                    }
                    entry = zis.nextEntry
                }
            }
            store.refreshIndex()
        }
    }

    private class ExportData(
        val wallets: List<Wallet>,
        val categories: List<Category>,
        val groups: List<CategoryGroup>,
        val budgets: List<BudgetLimit>,
        val transactions: List<Transaction>,
        val transactionTags: List<TransactionTag>,
        val goals: List<SavingsGoal>,
        val debts: List<Debt>,
        val recurring: List<RecurringTransaction>,
        val templates: List<TransactionTemplate>,
        val tags: List<Tag>,
        val loanPeople: List<LoanContact>,
        val loanEvents: List<LoanEvent>,
        val savedSearches: List<SavedSearch>
    )

    companion object {
        const val RECEIPTS_PREFIX = "receipts/"

        private val BUNDLED_RATES = FxRateSource { from, to -> RateTable.Bundled.rate(from, to) }

        /** Above this, the backup screen warns that receipts make the backup large. */
        const val RECEIPTS_WARN_BYTES: Long = 50L * 1024 * 1024

        /** "receipts/12/abc.jpg" -> (12, "abc.jpg"); anything else (or path tricks) -> null. */
        internal fun parseReceiptEntry(name: String): Pair<Long, String>? {
            if (!name.startsWith(RECEIPTS_PREFIX)) return null
            val parts = name.removePrefix(RECEIPTS_PREFIX).split('/')
            if (parts.size != 2) return null
            val id = parts[0].toLongOrNull() ?: return null
            val file = parts[1]
            if (file.isEmpty() || file.contains("..") || !file.endsWith(".jpg", ignoreCase = true)) return null
            return id to file
        }

        /** Largest backup.json we will inflate (guards against zip bombs / corrupt archives). */
        const val MAX_JSON_BYTES: Long = 50L * 1024 * 1024

        /** Reads backup.json from the archive, refusing to inflate more than [maxBytes]. */
        internal fun extractJson(zipBytes: ByteArray, maxBytes: Long): JSONObject {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "backup.json") {
                        val raw = readCapped(zis, maxBytes)
                        return JSONObject(String(raw, Charsets.UTF_8))
                    }
                    entry = zis.nextEntry
                }
            }
            error("Invalid .pulchi archive: missing backup.json")
        }

        private fun readCapped(input: InputStream, maxBytes: Long): ByteArray {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) throw BackupTooLargeException(maxBytes)
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }
}

private fun Any?.orJsonNull(): Any = this ?: JSONObject.NULL

private fun JSONObject.optLongOrNull(key: String): Long? = if (!has(key) || isNull(key)) null else optLong(key)

private fun JSONObject.optStringOrNull(key: String): String? = if (!has(key) || isNull(key)) null else optString(key)
