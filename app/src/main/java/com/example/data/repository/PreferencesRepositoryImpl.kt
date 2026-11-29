package com.example.data.repository

import com.example.data.local.PreferencesStore
import com.example.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val store: PreferencesStore
) : PreferencesRepository {

    override val isDarkTheme: Flow<Boolean> = store.isDarkTheme

    override suspend fun setDarkTheme(isDark: Boolean) {
        store.setDarkTheme(isDark)
    }
}
