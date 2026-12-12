package com.riorise.meta

data class CustomGoal(
    val id: Long,
    val name: String,
    val targetCents: Long,
    val durationMillis: Long,
    val createdAt: Long,
    val balanceCents: Long
)
