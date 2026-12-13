package com.example.stalzonemobile.di

import android.content.Context
import com.example.stalzonemobile.data.AndroidAppNameProvider
import com.example.stalzonemobile.domain.AppNameProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** Связывает интерфейсы домена с реализациями. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Возвращает источник названия приложения для контекста [context]. */
    @Provides
    fun provideAppNameProvider(
        @ApplicationContext context: Context,
    ): AppNameProvider = AndroidAppNameProvider(context)
}
