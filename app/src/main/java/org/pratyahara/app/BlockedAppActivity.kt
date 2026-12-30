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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

        val endsAtEpochMillis =
            intent.getLongExtra(EXTRA_ENDS_AT, 0L)

        val featureBlocked =
            intent.getBooleanExtra(EXTRA_FEATURE_BLOCKED, false)

        val blockedPackageName =
            intent.getStringExtra(EXTRA_BLOCKED_PACKAGE)

        if (endsAtEpochMillis <= 0L) {
            finish()
            return
        }

        setContent {
            PratyaharaTheme {
                BackHandler(enabled = true) {
                    if (featureBlocked) {
                        blockedPackageName?.let {
                            AppMonitoringService.closeRestrictedContent(it)
                        }
                        finish()
                    }
                }

                BlockingScreen(
                    endsAtEpochMillis = endsAtEpochMillis,
                    featureBlocked = featureBlocked,
                    onSessionExpired = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_ENDS_AT =
            "org.pratyahara.app.EXTRA_ENDS_AT"

        const val EXTRA_FEATURE_BLOCKED =
            "org.pratyahara.app.EXTRA_FEATURE_BLOCKED"

        const val EXTRA_BLOCKED_PACKAGE =
            "org.pratyahara.app.EXTRA_BLOCKED_PACKAGE"
    }
}

@androidx.compose.runtime.Composable
private fun BlockingScreen(
    endsAtEpochMillis: Long,
    featureBlocked: Boolean,
    onSessionExpired: () -> Unit
) {
    var remainingSeconds by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(endsAtEpochMillis) {
        while (true) {
            val remainingMillis =
                endsAtEpochMillis - System.currentTimeMillis()

            remainingSeconds =
                ((remainingMillis + 999L) / 1000L)
                    .coerceAtLeast(0L)
                    .toInt()

            if (remainingMillis <= 0L) {
                onSessionExpired()
                break
            }

            delay(1000L)
        }
    }

    val timerText = "%02d:%02d".format(
        remainingSeconds / 60,
        remainingSeconds % 60
    )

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
                text = if (featureBlocked) {
                    "This content is unavailable during your focus session."
                } else {
                    "This app is unavailable during your focus session."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(32.dp))

            Text(
                text = timerText,
                fontSize = 44.sp,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
