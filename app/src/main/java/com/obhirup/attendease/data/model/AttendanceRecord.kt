package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Serializable(with = AttendanceStatusSerializer::class)
enum class AttendanceStatus(
    val wireName: String,
    val label: String,
    val description: String,
) {
    NOT_MARKED("notMarked", "Not Marked", "Pending verification"),
    PRESENT("present", "Present", "Attended on time"),
    LATE("late", "Late", "Attended late"),
    ABSENT("absent", "Absent", "Did not attend"),
    @SerialName("cancelled")
    CANCELLED("cancelled", "Cancelled", "Class was cancelled"),
    ;

    companion object {
        fun fromString(value: String?): AttendanceStatus {
            if (value.isNullOrBlank()) return NOT_MARKED
            val trimmed = value.trim()
            return entries.firstOrNull {
                it.wireName.equals(trimmed, ignoreCase = true) ||
                    it.name.equals(trimmed, ignoreCase = true)
            } ?: NOT_MARKED
        }
    }
}

object AttendanceStatusSerializer : KSerializer<AttendanceStatus> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("AttendanceStatus", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: AttendanceStatus) {
        encoder.encodeString(value.wireName)
    }

    override fun deserialize(decoder: Decoder): AttendanceStatus =
        AttendanceStatus.fromString(decoder.decodeString())
}

@Immutable
@Serializable
data class AttendanceRecord(
    val id: String = "",
    val timetableId: String = "",
    val classSessionId: String = "",
    val date: String, // YYYY-MM-DD
    val subject: String = "",
    val status: AttendanceStatus = AttendanceStatus.NOT_MARKED,
    val points: Double = 1.0,
    val lateWeight: Double = 0.5,
    val note: String = "",
    val updatedAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    @SerialName("grantAttendanceOverride") val grantAttendanceOverride: Boolean? = null,
) {
    val earnedPoints: Double
        get() = when (status) {
            AttendanceStatus.PRESENT -> points
            AttendanceStatus.LATE -> points * lateWeight
            AttendanceStatus.ABSENT,
            AttendanceStatus.NOT_MARKED,
            AttendanceStatus.CANCELLED,
            -> 0.0
        }

    val maxPoints: Double
        get() = if (status == AttendanceStatus.NOT_MARKED || status == AttendanceStatus.CANCELLED) {
            0.0
        } else {
            points
        }

    val isConducted: Boolean
        get() = status != AttendanceStatus.NOT_MARKED && status != AttendanceStatus.CANCELLED

    val isLogged: Boolean
        get() = status != AttendanceStatus.NOT_MARKED

    val isCancelled: Boolean
        get() = status == AttendanceStatus.CANCELLED
}
