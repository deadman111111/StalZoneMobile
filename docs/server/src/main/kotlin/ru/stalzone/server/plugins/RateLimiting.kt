package ru.stalzone.server.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.authorization
import ru.stalzone.server.config.LimitsConfig
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Лимит запросов одного устройства (по токену). */
val DEVICE_LIMIT = RateLimitName("device")

/** Лимит выдачи токена EXBO одному устройству. */
val EXBO_TOKEN_LIMIT = RateLimitName("exbo-token")

/**
 * Ограничивает частоту запросов: общий лимит на IP, лимит на токен устройства
 * и отдельный лимит на выдачу токена EXBO. При превышении клиент получает 429 и Retry-After.
 */
fun Application.configureRateLimits(limits: LimitsConfig) {
    install(RateLimit) {
        global {
            rateLimiter(limit = limits.perIpPerMinute, refillPeriod = 1.minutes)
            requestKey { call -> call.request.origin.remoteHost }
        }
        register(DEVICE_LIMIT) {
            rateLimiter(limit = limits.perDevicePerMinute, refillPeriod = 1.minutes)
            requestKey { call -> call.request.authorization() ?: call.request.origin.remoteHost }
        }
        register(EXBO_TOKEN_LIMIT) {
            rateLimiter(limit = limits.exboTokenPerHour, refillPeriod = 1.hours)
            requestKey { call -> call.request.authorization() ?: call.request.origin.remoteHost }
        }
    }
}
