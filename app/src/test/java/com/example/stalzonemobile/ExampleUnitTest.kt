package com.example.stalzonemobile

import org.junit.Assert.assertEquals
import org.junit.Test

/** Проверки пакета приложения. */
class ExampleUnitTest {
    /** Проверяет имя пакета класса приложения. */
    @Test
    fun applicationPackageIsStable() {
        assertEquals("com.example.stalzonemobile", StalZoneApplication::class.java.packageName)
    }
}
