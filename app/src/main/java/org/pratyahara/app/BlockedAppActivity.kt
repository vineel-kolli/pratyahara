package org.pratyahara.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.pratyahara.app.platform.accessibility.AppMonitoringService
import org.pratyahara.app.ui.theme.PratyaharaTheme

class BlockedAppActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val blockedPackageName =
            intent.getStringExtra(EXTRA_BLOCKED_PACKAGE)

        if (blockedPackageName.isNullOrBlank()) {
            finish()
            return
        }

        setContent {
            PratyaharaTheme {
                BackHandler(enabled = true) {
                    // Keep the full-app restriction screen in place.
                }

                BlockingScreen(
                    packageName = blockedPackageName,
                    onRestrictionEnded = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE =
            "org.pratyahara.app.EXTRA_BLOCKED_PACKAGE"
    }
}

@androidx.compose.runtime.Composable
private fun BlockingScreen(
    packageName: String,
    onRestrictionEnded: () -> Unit
) {
    LaunchedEffect(packageName) {
        while (AppMonitoringService.isRestrictionActive(packageName)) {
            delay(500L)
        }

        onRestrictionEnded()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "प",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 42.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(28.dp))

            Text(
                text = "Stay focused",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "This app is unavailable during your focus session.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
