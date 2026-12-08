package com.cutedit.app.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cutedit.app.AppContainer
import com.cutedit.app.core.designsystem.CutEditWordmark
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.feature.onboarding.OnboardingScreen
import com.cutedit.app.navigation.CutEditNavHost
import kotlinx.coroutines.launch

/**
 * Decides between the first-run intro and the app. The flag is persisted in DataStore;
 * a failed write still lets the session continue, so onboarding can never trap the user.
 */
@Composable
fun CutEditRoot(container: AppContainer) {
    val settings by container.settingsRepository.settings.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var finishedLocally by rememberSaveable { mutableStateOf(false) }

    val loaded = settings
    when {
        loaded == null -> Splash()
        finishedLocally || loaded.hasCompletedOnboarding -> CutEditNavHost(container)
        else -> OnboardingScreen(
            onFinished = {
                finishedLocally = true
                scope.launch {
                    runCatching {
                        container.settingsRepository.update { it.copy(hasCompletedOnboarding = true) }
                    }
                }
            },
        )
    }
}

@Composable
private fun Splash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CutEditWordmark(iconSize = 40)
            Text(
                "Your offline editing studio",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}
