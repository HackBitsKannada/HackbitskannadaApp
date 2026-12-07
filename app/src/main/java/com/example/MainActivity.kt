package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppContainer
import com.example.data.local.PreferencesStorage
import com.example.domain.models.AppLanguage
import com.example.domain.models.ThemePreference
import com.example.presentation.navigation.HackBitsNavHost
import com.example.presentation.ui.theme.HackBitsKannadaTheme
import com.example.presentation.viewmodels.AppSettingsViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun attachBaseContext(newBase: Context) {
        val initialLang = PreferencesStorage(newBase).getInitialLanguageSync()
        val localized = createLocalizedContext(newBase, initialLang)
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContainer = AppContainer(applicationContext)
        enableEdgeToEdge()

        setContent {
            val settingsViewModel: AppSettingsViewModel = viewModel(
                factory = AppSettingsViewModel.Factory(
                    appContainer.userPreferencesRepository,
                    appContainer.contentRepository,
                ),
            )
            val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContext = remember(preferences.language, baseContext) {
                createLocalizedContext(baseContext, preferences.language)
            }
            val localizedConfig = remember(preferences.language, baseConfig) {
                Configuration(baseConfig).apply {
                    setLocale(Locale.forLanguageTag(preferences.language.code))
                }
            }

            val isDarkTheme = when (preferences.theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }
            val isKannada = preferences.language == AppLanguage.KANNADA

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
            ) {
                HackBitsKannadaTheme(
                    darkTheme = isDarkTheme,
                    isKannada = isKannada,
                ) {
                    HackBitsNavHost(
                        container = appContainer,
                        settingsViewModel = settingsViewModel,
                    )
                }
            }
        }
    }

    private fun createLocalizedContext(context: Context, language: AppLanguage): Context {
        val locale = Locale.forLanguageTag(language.code)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
