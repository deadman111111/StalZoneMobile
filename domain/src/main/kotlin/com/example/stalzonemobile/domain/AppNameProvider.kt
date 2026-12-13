package com.example.stalzonemobile.domain

/** Источник названия приложения. */
fun interface AppNameProvider {
    /** Возвращает название на текущем языке. */
    fun appName(): String
}
