package com.jaimesorrow.wiccan.domain.model

import androidx.compose.runtime.Immutable

/** Account-scoped spell crafted by the practitioner and stored locally in Room. */
@Immutable
data class PersonalSpell(
    val id: String,
    val title: String,
    val intention: String,
    val incantation: String,
    val updatedAtMillis: Long,
)
