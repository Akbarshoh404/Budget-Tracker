package uz.angrykitten.pulchi.data.local

import androidx.room.TypeConverter
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.TransactionType

class Converters {
    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromRecurringFrequency(f: RecurringFrequency): String = f.name

    @TypeConverter
    fun toRecurringFrequency(v: String): RecurringFrequency = RecurringFrequency.valueOf(v)
}
