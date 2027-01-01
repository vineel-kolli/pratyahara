package org.pratyahara.app

import android.app.TimePickerDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pratyahara.app.data.local.entity.FocusScheduleEntity
import org.pratyahara.app.data.local.entity.FocusScheduleWithApps
import org.pratyahara.app.data.repository.FocusScheduleRepository
import org.pratyahara.app.platform.apps.InstalledAppsRepository
import org.pratyahara.app.domain.model.InstalledApp
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val scheduleDays = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY
)

private val dayLabels = mapOf(
    DayOfWeek.MONDAY to "M",
    DayOfWeek.TUESDAY to "T",
    DayOfWeek.WEDNESDAY to "W",
    DayOfWeek.THURSDAY to "T",
    DayOfWeek.FRIDAY to "F",
    DayOfWeek.SATURDAY to "S",
    DayOfWeek.SUNDAY to "S"
)

@Composable
fun ScheduleListScreen(
    repository: FocusScheduleRepository,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val schedules by repository.schedules.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var deleteTarget by remember { mutableStateOf<FocusScheduleWithApps?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Schedules",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onAdd) {
                Text("Add")
            }
        }

        if (schedules.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No schedules yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Create a schedule to automatically block selected apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onAdd) { Text("Create schedule") }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(schedules, key = { it.schedule.id }) { item ->
                    ScheduleCard(
                        item = item,
                        onEdit = { onEdit(item.schedule.id) },
                        onEnabledChange = { enabled ->
                            scope.launch {
                                repository.setEnabled(item.schedule.id, enabled)
                            }
                        },
                        onDelete = { deleteTarget = item }
                    )
                }
            }
        }
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete schedule?") },
            text = { Text("“${item.schedule.name}” and its app selections will be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { repository.deleteSchedule(item.schedule.id) }
                        deleteTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScheduleCard(
    item: FocusScheduleWithApps,
    onEdit: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val schedule = item.schedule
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val days = scheduleDays
        .filter { schedule.daysOfWeekMask and (1 shl (it.value - 1)) != 0 }
        .joinToString(" ") { dayLabels.getValue(it) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(schedule.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${LocalTime.of(schedule.startMinute / 60, schedule.startMinute % 60).format(timeFormatter)} – " +
                            LocalTime.of(schedule.endMinute / 60, schedule.endMinute % 60).format(timeFormatter),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = schedule.enabled,
                    onCheckedChange = onEnabledChange
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(days, style = MaterialTheme.typography.bodySmall)
            val restrictions = buildList {
                if (item.blockedApps.isNotEmpty()) add("${item.blockedApps.size} apps")
                if (schedule.instagramReelsEnabled) add("Instagram Reels")
                if (schedule.youtubeShortsEnabled) add("YouTube Shorts")
            }
            Text(
                restrictions.ifEmpty { listOf("No restrictions selected") }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit schedule")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete schedule")
                }
            }
        }
    }
}

@Composable
fun ScheduleEditorScreen(
    repository: FocusScheduleRepository,
    scheduleId: Long?,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appRepository = remember { InstalledAppsRepository(context) }

    var name by rememberSaveable(scheduleId) { mutableStateOf("") }
    var startTime by rememberSaveable(scheduleId) { mutableStateOf(LocalTime.of(9, 0)) }
    var endTime by rememberSaveable(scheduleId) { mutableStateOf(LocalTime.of(17, 0)) }
    var selectedDays by rememberSaveable(scheduleId) {
        mutableStateOf(setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY
        ))
    }
    var selectedPackages by remember(scheduleId) { mutableStateOf(emptySet<String>()) }
    var reelsEnabled by rememberSaveable(scheduleId) { mutableStateOf(false) }
    var shortsEnabled by rememberSaveable(scheduleId) { mutableStateOf(false) }
    var scheduleEnabled by rememberSaveable(scheduleId) { mutableStateOf(true) }
    var apps by remember { mutableStateOf(emptyList<InstalledApp>()) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var initialized by remember(scheduleId) { mutableStateOf(false) }

    LaunchedEffect(scheduleId) {
        loading = true
        val installedApps = withContext(Dispatchers.IO) {
            appRepository.getInstalledApps()
        }
        apps = installedApps

        if (scheduleId != null) {
            val item = repository.getScheduleWithApps(scheduleId)
            if (item == null) {
                error = "This schedule no longer exists."
            } else {
                val schedule = item.schedule
                name = schedule.name
                startTime = LocalTime.of(schedule.startMinute / 60, schedule.startMinute % 60)
                endTime = LocalTime.of(schedule.endMinute / 60, schedule.endMinute % 60)
                selectedDays = scheduleDays.filter {
                    schedule.daysOfWeekMask and (1 shl (it.value - 1)) != 0
                }.toSet()
                selectedPackages = item.blockedApps.map { it.packageName }.toSet()
                reelsEnabled = schedule.instagramReelsEnabled
                shortsEnabled = schedule.youtubeShortsEnabled
                scheduleEnabled = schedule.enabled
            }
        }
        initialized = true
        loading = false
    }

    val visibleApps = remember(apps, search) {
        if (search.isBlank()) apps
        else apps.filter { it.label.contains(search, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(
                if (scheduleId == null) "New schedule" else "Edit schedule",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                enabled = !loading && !saving && initialized,
                onClick = {
                    error = when {
                        name.isBlank() -> "Enter a schedule name."
                        selectedDays.isEmpty() -> "Select at least one day."
                        startTime == endTime -> "Start and end times cannot be the same."
                        !reelsEnabled && !shortsEnabled && selectedPackages.isEmpty() ->
                            "Select at least one restriction."
                        else -> null
                    }
                    if (error == null) {
                        saving = true
                        scope.launch {
                            try {
                                val mask = selectedDays.sumOf { 1 shl (it.value - 1) }
                                repository.saveSchedule(
                                    FocusScheduleEntity(
                                        id = scheduleId ?: 0L,
                                        name = name.trim(),
                                        startMinute = startTime.hour * 60 + startTime.minute,
                                        endMinute = endTime.hour * 60 + endTime.minute,
                                        daysOfWeekMask = mask,
                                        enabled = scheduleEnabled,
                                        instagramReelsEnabled = reelsEnabled,
                                        youtubeShortsEnabled = shortsEnabled
                                    ),
                                    selectedPackages
                                )
                                onSaved()
                            } catch (exception: Exception) {
                                error = exception.message ?: "Could not save schedule."
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            ) {
                Text(if (saving) "Saving…" else "Save")
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Schedule name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text("Time", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TimeChoice(
                            label = "Starts",
                            time = startTime,
                            modifier = Modifier.weight(1f)
                        ) {
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> startTime = LocalTime.of(hour, minute) },
                                startTime.hour,
                                startTime.minute,
                                false
                            ).show()
                        }
                        TimeChoice(
                            label = "Ends",
                            time = endTime,
                            modifier = Modifier.weight(1f)
                        ) {
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> endTime = LocalTime.of(hour, minute) },
                                endTime.hour,
                                endTime.minute,
                                false
                            ).show()
                        }
                    }
                    Text(
                        "Overnight schedules are supported.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Text("Repeat", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        scheduleDays.forEach { day ->
                            FilterChip(
                                selected = day in selectedDays,
                                onClick = {
                                    selectedDays = if (day in selectedDays) {
                                        selectedDays - day
                                    } else {
                                        selectedDays + day
                                    }
                                },
                                label = { Text(dayLabels.getValue(day)) }
                            )
                        }
                    }
                }

                item {
                    Text("Content restrictions", style = MaterialTheme.typography.titleMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ScheduleSwitchRow(
                            title = "Instagram Reels",
                            checked = reelsEnabled,
                            onCheckedChange = { reelsEnabled = it }
                        )
                        ScheduleSwitchRow(
                            title = "YouTube Shorts",
                            checked = shortsEnabled,
                            onCheckedChange = { shortsEnabled = it }
                        )
                    }
                }

                item {
                    Text("Block entire apps", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search installed apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "${selectedPackages.size} selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(visibleApps, key = { it.packageName }) { app ->
                    val icon = remember(app.packageName) {
                        app.icon.toBitmap(width = 96, height = 96).asImageBitmap()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            app.label,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            maxLines = 1,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Checkbox(
                            checked = app.packageName in selectedPackages,
                            onCheckedChange = { checked ->
                                selectedPackages = if (checked) {
                                    selectedPackages + app.packageName
                                } else {
                                    selectedPackages - app.packageName
                                }
                            }
                        )
                    }
                }

                item {
                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeChoice(
    label: String,
    time: LocalTime,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(58.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(
                time.format(DateTimeFormatter.ofPattern("h:mm a")),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun ScheduleSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
