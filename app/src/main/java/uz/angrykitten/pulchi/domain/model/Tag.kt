package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(tableName = "tags")
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#60A5FA"
)
