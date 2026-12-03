package ru.stalzone.server.health

import kotlinx.serialization.Serializable

/** Ответ GET /health (схема Health). */
@Serializable
data class HealthDto(
    val status: String,
    val version: String,
    val upstream: String,
    val catalogVersion: String? = null,
    val time: String,
)
