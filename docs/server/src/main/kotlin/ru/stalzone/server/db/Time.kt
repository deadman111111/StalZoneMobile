package ru.stalzone.server.db

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Текущее время в UTC для колонок TIMESTAMPTZ. */
fun nowUtc(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)

/** Переводит время из базы в строку ISO 8601 в UTC, как в openapi.yaml. */
fun OffsetDateTime.iso(): String = toInstant().toString()

/** Переводит [Instant] в OffsetDateTime UTC. */
fun Instant.utc(): OffsetDateTime = atOffset(ZoneOffset.UTC)
