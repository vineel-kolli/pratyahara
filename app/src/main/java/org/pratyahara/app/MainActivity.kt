package org.pratyahara.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.repository.FocusSessionRepository
import org.pratyahara.app.data.repository.FocusScheduleRepository
import org.pratyahara.app.ui.theme.PratyaharaTheme
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.outlined.ArrowBack

private enum class AppTab {
    HOME, BLOCKERS, INSIGHTS, SETTINGS
}

private enum class HomeScreen {
    MAIN, SCHEDULES ,  CREATE_SCHEDULE
}


class MainActivity : ComponentActivity() {
    private lateinit var focusSessionRepository: FocusSessionRepository
    private lateinit var focusScheduleRepository: FocusScheduleRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = PratyaharaDatabase.getInstance(this)
        focusSessionRepository = FocusSessionRepository(database.focusSessionDao())
        focusScheduleRepository = FocusScheduleRepository(database)

        setContent {
            PratyaharaTheme {
                PratyaharaApp(focusSessionRepository, focusScheduleRepository)
            }
        }
    }
}

@Composable
private fun PratyaharaApp(
    repository: FocusSessionRepository,
    scheduleRepository: FocusScheduleRepository
) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var homeScreen by rememberSaveable {
        mutableStateOf(HomeScreen.MAIN)
    }

    var editingScheduleId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    BackHandler(
        enabled = selectedTab == AppTab.HOME &&
            homeScreen != HomeScreen.MAIN
    ) {
        homeScreen = when (homeScreen) {
            HomeScreen.CREATE_SCHEDULE -> HomeScreen.SCHEDULES
            HomeScreen.SCHEDULES -> HomeScreen.MAIN
            HomeScreen.MAIN -> HomeScreen.MAIN
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (selectedTab != AppTab.HOME ||
                homeScreen == HomeScreen.MAIN
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == AppTab.HOME,
                        onClick = {
                            selectedTab = AppTab.HOME
                            homeScreen = HomeScreen.MAIN
                        },
                        icon = {
                            Icon(Icons.Outlined.Home, contentDescription = "Home")
                        },
                        label = null
                    )
                    NavigationBarItem(
                        selected = selectedTab == AppTab.BLOCKERS,
                        onClick = { selectedTab = AppTab.BLOCKERS },
                        icon = {
                            Icon(Icons.Outlined.Apps, contentDescription = "Blockers")
                        },
                        label = null
                    )
                    NavigationBarItem(
                        selected = selectedTab == AppTab.INSIGHTS,
                        onClick = { selectedTab = AppTab.INSIGHTS },
                        icon = {
                            Icon(Icons.Outlined.BarChart, contentDescription = "Insights")
                        },
                        label = null
                    )
                    NavigationBarItem(
                        selected = selectedTab == AppTab.SETTINGS,
                        onClick = { selectedTab = AppTab.SETTINGS },
                        icon = {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        },
                        label = null
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            AppTab.HOME -> {
                when (homeScreen) {
                    HomeScreen.MAIN -> HomeScreen(
                        repository = repository,
                        onOpenSchedules = {
                            homeScreen = HomeScreen.SCHEDULES
                        },
                        modifier = Modifier.padding(padding)
                    )

                    HomeScreen.SCHEDULES -> ScheduleListScreen(
                        repository = scheduleRepository,
                        onBack = {
                            homeScreen = HomeScreen.MAIN
                        },
                        onAdd = {
                            editingScheduleId = null
                            homeScreen = HomeScreen.CREATE_SCHEDULE
                        },
                        onEdit = { scheduleId ->
                            editingScheduleId = scheduleId
                            homeScreen = HomeScreen.CREATE_SCHEDULE
                        },
                        modifier = Modifier.padding(padding)
                    )

                    HomeScreen.CREATE_SCHEDULE -> ScheduleEditorScreen(
                        repository = scheduleRepository,
                        scheduleId = editingScheduleId,
                        onCancel = {
                            homeScreen = HomeScreen.SCHEDULES
                        },
                        onSaved = {
                            homeScreen = HomeScreen.SCHEDULES
                        },
                        modifier = Modifier.padding(padding)
                    )
                }
            }

            AppTab.BLOCKERS -> AppBlockerScreen(Modifier.padding(padding))
            AppTab.INSIGHTS -> SimpleScreen("Insights", Modifier.padding(padding))
            AppTab.SETTINGS -> SimpleScreen("Settings", Modifier.padding(padding))
        }
    }
}

@Composable
private fun HomeScreen(
    repository: FocusSessionRepository,
    onOpenSchedules: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSession by repository.activeSession.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    var hours by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(0) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var startError by remember { mutableStateOf(false) }

    val selectedDuration = hours * 3600 + minutes * 60 + seconds

    LaunchedEffect(repository) {
        repository.expireSessionIfNeeded()
    }

    LaunchedEffect(activeSession?.id, activeSession?.endsAtEpochMillis) {
        val session = activeSession

        if (session == null) {
            remainingSeconds = 0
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

    val timerText = "%02d:%02d:%02d".format(
        remainingSeconds / 3600,
        (remainingSeconds % 3600) / 60,
        remainingSeconds % 60
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.pratyahara_logo),
                contentDescription = "Pratyāhāra logo",
                modifier = Modifier.size(36.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                text = "Pratyāhāra",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.weight(1f))

        if (activeSession == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DurationWheel(
                    label = "HOURS",
                    maximum = 23,
                    selected = hours,
                    onSelected = { hours = it },
                    modifier = Modifier.weight(1f)
                )

                DurationWheel(
                    label = "MINUTES",
                    maximum = 59,
                    selected = minutes,
                    onSelected = { minutes = it },
                    modifier = Modifier.weight(1f)
                )

                DurationWheel(
                    label = "SECONDS",
                    maximum = 59,
                    selected = seconds,
                    onSelected = { seconds = it },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = timerText,
                    fontSize = 52.sp,
                    lineHeight = 60.sp,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "REMAINING",
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                )
            }
        }

        Spacer(Modifier.height(36.dp))

        Button(
            onClick = {
                if (activeSession == null && selectedDuration > 0) {
                    startError = false
                    scope.launch {
                        try {
                            repository.startSession(selectedDuration)
                        } catch (exception: IllegalStateException) {
                            startError = true
                        }
                    }
                }
            },
            enabled = activeSession != null || selectedDuration > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = if (activeSession == null) "Start Focus" else "Focus Active",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (startError) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A focus session is already active.",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
                Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSchedules)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Schedules",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(Modifier.weight(1f))

            Text(
                text = "Manage  ›",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.weight(1f))

        Spacer(Modifier.weight(1f))
    }
}
@Composable
private fun DurationWheel(
    label: String,
    maximum: Int,
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = selected
    )

    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val value = listState.firstVisibleItemIndex.coerceIn(0, maximum)
            onSelected(value)
        }
    }

    LaunchedEffect(selected) {
        if (!listState.isScrollInProgress &&
            listState.firstVisibleItemIndex != selected
        ) {
            listState.animateScrollToItem(selected)
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
        )

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(
                lazyListState = listState,
                snapPosition = SnapPosition.Start
            ),
            contentPadding = PaddingValues(vertical = 52.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(maximum + 1) { index ->
                val isSelected = index == selected

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            } else {
                                Color.Transparent
                            },
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "%02d".format(index),
                        fontSize = if (isSelected) 30.sp else 21.sp,
                        fontWeight = if (isSelected) {
                            FontWeight.Medium
                        } else {
                            FontWeight.Normal
                        },
                        color = MaterialTheme.colorScheme.onBackground.copy(
                            alpha = if (isSelected) 1f else 0.35f
                        )
                    )
                }
            }
        }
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
