package ru.stalzone.server.auth

/** Роль владельца токена. */
enum class Role { DEVICE, ADMIN }

/**
 * Кто выполняет запрос: устройство или администратор.
 * @property deviceTokenId номер записи в device_tokens (для администратора – null)
 */
data class ApiPrincipal(val role: Role, val deviceTokenId: Long?)
