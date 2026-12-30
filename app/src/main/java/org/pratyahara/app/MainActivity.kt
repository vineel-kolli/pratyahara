
package org.pratyahara.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.repository.FocusSessionRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pratyahara.app.ui.theme.PratyaharaTheme

private enum class AppTab {
    HOME, BLOCKERS, INSIGHTS, SETTINGS
}

class MainActivity : ComponentActivity() {
    private lateinit var focusSessionRepository: FocusSessionRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = PratyaharaDatabase.getInstance(this)
        focusSessionRepository = FocusSessionRepository(database.focusSessionDao())

        setContent {
            PratyaharaTheme {
                PratyaharaApp(focusSessionRepository)
            }
        }
    }
}

@Composable
private fun PratyaharaApp(repository: FocusSessionRepository) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == AppTab.HOME,
                    onClick = { selectedTab = AppTab.HOME },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = "Home") },
                    label = null
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.BLOCKERS,
                    onClick = { selectedTab = AppTab.BLOCKERS },
                    icon = { Icon(Icons.Outlined.Apps, contentDescription = "Blockers") },
                    label = null
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.INSIGHTS,
                    onClick = { selectedTab = AppTab.INSIGHTS },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = "Insights") },
                    label = null
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { selectedTab = AppTab.SETTINGS },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = "Settings") },
                    label = null
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            AppTab.HOME -> HomeScreen(repository, Modifier.padding(padding))
            AppTab.BLOCKERS -> AppBlockerScreen(Modifier.padding(padding))
            AppTab.INSIGHTS -> SimpleScreen("Insights", Modifier.padding(padding))
            AppTab.SETTINGS -> SimpleScreen("Settings", Modifier.padding(padding))
        }
    }
}

@Composable
private fun HomeScreen(
    repository: FocusSessionRepository,
    modifier: Modifier = Modifier
) {
    val activeSession by repository.activeSession.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var startError by remember { mutableStateOf(false) }

    LaunchedEffect(repository) {
        repository.expireSessionIfNeeded()
    }

    LaunchedEffect(activeSession?.id, activeSession?.endsAtEpochMillis) {
        val session = activeSession

        if (session == null) {
            remainingSeconds = 25 * 60
        } else {
            while (true) {
                val remainingMillis =
                    session.endsAtEpochMillis - System.currentTimeMillis()

                remainingSeconds = ((remainingMillis + 999L) / 1000L)
                    .coerceAtLeast(0L)
                    .toInt()

                if (remainingMillis <= 0L) {
                    repository.expireSessionIfNeeded()
                    break
                }

                delay(1000L)
            }
        }
    }

    val timerText = "%02d:%02d".format(
        remainingSeconds / 60,
        remainingSeconds % 60
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(20.dp))

        // Minimal brand header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "प",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Text(
                text = "Pratyāhāra",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(30.dp))

        // Focus area
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "FOCUS",
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = timerText,
                    fontSize = 48.sp,
                    lineHeight = 54.sp,
                    fontWeight = FontWeight.Light
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (activeSession == null) {
                            startError = false
                            scope.launch {
                                try {
                                    repository.startSession(25)
                                } catch (exception: IllegalStateException) {
                                    startError = true
                                }
                            }
                        }
                    },
                    enabled = activeSession == null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.16f
                        ),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = if (activeSession == null) "Start focus" else "Focus active",
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }

                if (startError) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "A focus session is already active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))

        // Restriction shortcuts
        Text(
            text = "YOUR SPACE",
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(Modifier.height(12.dp))

        BoundaryRow(
            icon = Icons.Outlined.Apps,
            title = "App blocking"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        BoundaryRow(
            icon = Icons.Outlined.Home,
            title = "Website blocking"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        BoundaryRow(
            icon = Icons.Outlined.BarChart,
            title = "Study mode"
        )

        Spacer(Modifier.height(30.dp))

        // Daily focus summary
        Text(
            text = "TODAY",
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Focus time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "0 min",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                CircularProgressIndicator(
                    progress = { 0f },
                    modifier = Modifier.size(42.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 4.dp
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BoundaryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(23.dp)
        )

        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = "›",
            fontSize = 25.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        )
    }
}

@Composable
private fun SimpleScreen(
    title: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.TopStart
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
