package uz.angrykitten.pulchi.data.local

import androidx.room.TypeConverter
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.WalletType

class Converters {
    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromRecurringFrequency(f: RecurringFrequency): String = f.name

    @TypeConverter
    fun toRecurringFrequency(v: String): RecurringFrequency = RecurringFrequency.valueOf(v)

    @TypeConverter
    fun fromWalletType(t: WalletType): String = t.name

    @TypeConverter
    fun toWalletType(v: String): WalletType = runCatching { WalletType.valueOf(v) }.getOrDefault(WalletType.CASH)

    @TypeConverter
    fun fromDebtDirection(d: DebtDirection): String = d.name

    @TypeConverter
    fun toDebtDirection(v: String): DebtDirection = runCatching { DebtDirection.valueOf(v) }.getOrDefault(DebtDirection.I_OWE)

    @TypeConverter
    fun fromLoanEventKind(k: LoanEventKind): String = k.name

    @TypeConverter
    fun toLoanEventKind(v: String): LoanEventKind = LoanEventKind.valueOf(v)
}
