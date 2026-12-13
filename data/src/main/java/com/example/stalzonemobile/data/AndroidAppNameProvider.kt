package com.example.stalzonemobile.data

import android.content.Context
import com.example.stalzonemobile.domain.AppNameProvider

/** Источник названия из ресурсов Android. */
class AndroidAppNameProvider(
    private val context: Context,
) : AppNameProvider {
    /** Возвращает локализованное название приложения. */
    override fun appName(): String = context.applicationInfo.loadLabel(context.packageManager).toString()
}
