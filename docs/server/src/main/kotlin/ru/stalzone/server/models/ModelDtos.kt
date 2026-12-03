package ru.stalzone.server.models

import kotlinx.serialization.Serializable

/** 3D-модель оружия (схема Model). */
@Serializable
data class ModelDto(
    val id: Long,
    val itemId: String,
    val title: String,
    val fileUrl: String,
    val sizeBytes: Long,
    val sha256: String,
    val author: String? = null,
    val license: String,
    val sourceUrl: String? = null,
    val updatedAt: String,
)

/** Изменение сведений о модели (схема ModelUpdate): передаются только изменяемые поля. */
@Serializable
data class ModelUpdateDto(
    val title: String? = null,
    val author: String? = null,
    val license: String? = null,
    val sourceUrl: String? = null,
)

/** Сведения о новой модели из формы multipart (схема ModelUpload без файла). */
data class ModelUploadFields(
    val itemId: String?,
    val title: String?,
    val author: String?,
    val license: String?,
    val sourceUrl: String?,
)
