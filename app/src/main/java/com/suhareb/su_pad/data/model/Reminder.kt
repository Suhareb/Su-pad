package com.suhareb.su_pad.data.model

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import java.time.Instant

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            onDelete = ForeignKey.CASCADE,
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"]
        ),
    ]
)
@Serializable
@Parcelize
data class Reminder(
    val name: String,
    @ColumnInfo(index = true)
    val noteId: Long,
    val date: Long,
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** See [Recurrence]: 0 = does not repeat. */
    val recurrence: Int = 0,
) : Parcelable {

    fun hasExpired(): Boolean {
        val dateInstant = Instant.ofEpochSecond(date)
        return dateInstant.isBefore(Instant.now())
    }
}

object Recurrence {
    const val NONE = 0
    const val DAILY = 1
    const val WEEKLY = 2
    const val MONTHLY = 3
    const val YEARLY = 4

    /** Returns the first occurrence strictly after now, stepping from [fromEpochSecond]. */
    fun next(fromEpochSecond: Long, recurrence: Int): Long {
        if (recurrence == NONE) return fromEpochSecond
        val zone = java.time.ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)
        var dt = java.time.ZonedDateTime.ofInstant(Instant.ofEpochSecond(fromEpochSecond), zone)
        do {
            dt = when (recurrence) {
                DAILY -> dt.plusDays(1)
                WEEKLY -> dt.plusWeeks(1)
                MONTHLY -> dt.plusMonths(1)
                YEARLY -> dt.plusYears(1)
                else -> return fromEpochSecond
            }
        } while (!dt.isAfter(now))
        return dt.toEpochSecond()
    }
}
