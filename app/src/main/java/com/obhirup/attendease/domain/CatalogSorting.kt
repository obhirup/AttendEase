package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import java.util.Locale

@JvmName("sortedSubjectsAlphabetically")
fun List<Subject>.sortedAlphabetically(): List<Subject> =
    sortedWith(compareBy<Subject>({ it.name.trim().lowercase(Locale.ROOT) }, { it.id }))

@JvmName("sortedTeachersAlphabetically")
fun List<Teacher>.sortedAlphabetically(): List<Teacher> =
    sortedWith(compareBy<Teacher>({ it.name.trim().lowercase(Locale.ROOT) }, { it.id }))

fun sortHistorySubjectNames(subjects: Collection<String>): List<String> =
    subjects
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .sortedWith(compareBy<String>({ it.lowercase(Locale.ROOT) }, { it }))
