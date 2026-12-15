package com.staywatch.data.local

import com.squareup.moshi.Moshi
import com.squareup.moshi.JsonReader
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.staywatch.util.validateBookingDetails
import com.staywatch.util.validateTripStay
import com.staywatch.util.validatePlaceExpense
import java.util.PriorityQueue
import okio.Buffer

data class TripBackupFile(val version: Int, val trips: List<TripBackupTrip>)
data class TripBackupTrip(
    val name: String,
    val stays: List<TripBackupStay>,
    val fuelExpenses: List<TripBackupFuel> = emptyList(),
    val placeExpenses: List<TripBackupExpense> = emptyList(),
    val checklist: List<TripBackupChecklistItem>? = null
)
data class TripBackupFuel(val date: String, val amountPaise: Long, val placeIndex: Int? = null)
data class TripBackupExpense(val placeIndex: Int, val date: String, val category: String, val description: String, val amountPaise: Long)
data class TripBackupChecklistItem(val title: String, val isChecked: Boolean)
data class TripBackupStay(
    val place: String,
    val fromDate: String,
    val toDate: String,
    val isBooked: Boolean,
    val bookingUrl: String,
    val mapUrl: String,
    val notes: String,
    val confirmationNumber: String,
    val checkInTime: String,
    val reminderEnabled: Boolean,
    val reminderDays: Int
)

object TripBackup {
    private val adapter = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        .adapter(TripBackupFile::class.java).failOnUnknown()

    fun encode(trips: List<TripExport>): String {
        val json = adapter.toJson(TripBackupFile(4, trips.map { trip ->
            val placeIndexes = trip.stays.mapIndexed { index, stay -> stay.id to index }.toMap()
            require(placeIndexes.size == trip.stays.size) { "Duplicate place identifiers." }
            TripBackupTrip(trip.name, trip.stays.map { stay ->
                TripBackupStay(
                    stay.place, stay.fromDate, stay.toDate, stay.isBooked,
                    stay.bookingUrl, stay.mapUrl, stay.notes, stay.confirmationNumber,
                    stay.checkInTime, stay.reminderEnabled, stay.reminderDays
                )
            }, trip.fuelExpenses.map { fuel ->
                TripBackupFuel(fuel.date, fuel.amountPaise, fuel.stayId?.let { requireNotNull(placeIndexes[it]) })
            }, trip.placeExpenses.map { expense ->
                TripBackupExpense(requireNotNull(placeIndexes[expense.stayId]), expense.date, expense.category, expense.description, expense.amountPaise)
            }, trip.checklist.map { TripBackupChecklistItem(it.title, it.isChecked) })
        }))
        decode(json)
        return json
    }

    fun decode(json: String): List<TripExport> {
        require(json.length <= 5_000_000) { "Backup file is too large." }
        JsonReader.of(Buffer().writeUtf8(json)).use { reader ->
            validateJsonStructure(reader, 0)
            require(reader.peek() == JsonReader.Token.END_DOCUMENT) { "Unexpected content after backup." }
        }
        val backup = requireNotNull(adapter.fromJson(json)) { "Backup file is empty." }
        require(backup.version in 1..4) { "Unsupported backup version." }
        require(backup.trips.size <= 1000 && backup.trips.sumOf { it.stays.size } <= 10000 &&
            backup.trips.sumOf { it.fuelExpenses.size } <= 10000 &&
            backup.trips.sumOf { it.placeExpenses.size } <= 10000 &&
            backup.trips.sumOf { it.checklist?.size ?: 0 } <= 10000) {
            "Backup contains too many entries."
        }
        return backup.trips.map { trip ->
            require(trip.name.isNotBlank()) { "A trip name is missing." }
            require(backup.version >= 4 || trip.checklist == null) { "Checklist is not supported by this backup version." }
            val stays = trip.stays.mapIndexed { index, stay ->
                val error = validateTripStay(stay.place, stay.fromDate, stay.toDate, stay.bookingUrl, stay.mapUrl)
                    ?: validateBookingDetails(stay.checkInTime, stay.reminderDays)
                require(error == null) { "Invalid backup entry: $error" }
                TripStay(
                    id = -1L - index, tripId = 0, place = stay.place, fromDate = stay.fromDate, toDate = stay.toDate,
                    isBooked = stay.isBooked, bookingUrl = stay.bookingUrl, mapUrl = stay.mapUrl,
                    notes = stay.notes, confirmationNumber = stay.confirmationNumber,
                    checkInTime = stay.checkInTime, reminderEnabled = stay.reminderEnabled,
                    reminderDays = stay.reminderDays
                )
            }
            fun placeId(index: Int): Long {
                require(index in stays.indices) { "Invalid expense place." }
                return stays[index].id
            }
            val legacyMatches = if (backup.version < 3) matchLegacyFuel(stays, trip.fuelExpenses) else null
            TripExport(trip.name, stays, trip.fuelExpenses.mapIndexed { index, expense ->
                val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).apply { isLenient = false }
                val pos = java.text.ParsePosition(0)
                val date = format.parse(expense.date, pos)
                require(date != null && pos.index == expense.date.length && format.format(date) == expense.date &&
                    expense.amountPaise in 1..100_000_000_000L) { "Invalid fuel expense." }
                val stayId = expense.placeIndex?.let(::placeId) ?: legacyMatches?.get(index)
                FuelExpense(tripId = null, date = expense.date, amountPaise = expense.amountPaise, needsReview = false, fingerprint = null, stayId = stayId)
            }, trip.placeExpenses.map { expense ->
                val error = validatePlaceExpense(expense.date, expense.category, expense.description, expense.amountPaise)
                require(error == null) { "Invalid place expense: $error" }
                PlaceExpense(stayId = placeId(expense.placeIndex), date = expense.date, category = expense.category,
                    description = expense.description, amountPaise = expense.amountPaise)
            }, if (backup.version < 4) {
                starterChecklist.map { ChecklistItem(tripId = 0, title = it) }
            } else {
                requireNotNull(trip.checklist) { "Checklist is missing." }.map { item ->
                    require(item.title.isNotBlank() && item.title.length <= 120) { "Invalid checklist item." }
                    ChecklistItem(tripId = 0, title = item.title, isChecked = item.isChecked)
                }
            })
        }
    }

    private fun validateJsonStructure(reader: JsonReader, depth: Int) {
        require(depth <= 64) { "Backup nesting is too deep." }
        when (reader.peek()) {
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                val names = HashSet<String>()
                while (reader.hasNext()) {
                    require(names.add(reader.nextName())) { "Duplicate field in backup." }
                    validateJsonStructure(reader, depth + 1)
                }
                reader.endObject()
            }
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                while (reader.hasNext()) validateJsonStructure(reader, depth + 1)
                reader.endArray()
            }
            else -> reader.skipValue()
        }
    }

    private fun matchLegacyFuel(stays: List<TripStay>, expenses: List<TripBackupFuel>): Array<Long?> {
        val result = arrayOfNulls<Long>(expenses.size)
        val orderedStays = stays.sortedBy { it.fromDate }
        val active = PriorityQueue(compareBy<TripStay> { it.toDate }.thenBy { it.id })
        var next = 0
        expenses.indices.sortedBy { expenses[it].date }.forEach { index ->
            val date = expenses[index].date
            while (next < orderedStays.size && orderedStays[next].fromDate <= date) {
                active.add(orderedStays[next++])
            }
            while (active.peek()?.toDate?.let { it < date } == true) active.remove()
            if (active.size == 1) result[index] = active.peek()?.id
        }
        return result
    }
}
