
package org.pratyahara.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.local.entity.BlockedAppEntity
import org.pratyahara.app.data.local.entity.BlockerSettingsEntity
import org.pratyahara.app.domain.model.InstalledApp
import org.pratyahara.app.platform.apps.InstalledAppsRepository

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

@Composable
fun AppBlockerScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext

    val database = remember(context) {
        PratyaharaDatabase.getInstance(context)
    }

    val blockedAppDao = remember(database) {
        database.blockedAppDao()
    }

    val settingsDao = remember(database) {
        database.blockerSettingsDao()
    }

    val repository = remember(context) {
        InstalledAppsRepository(context)
    }

    val selectedPackages by blockedAppDao
        .observeBlockedPackages()
        .collectAsState(initial = emptyList())

    val settings by settingsDao
        .observeSettings()
        .collectAsState(initial = null)

    val scope = rememberCoroutineScope()

    var apps by remember {
        mutableStateOf<List<InstalledApp>>(emptyList())
    }

    var searchQuery by remember {
        mutableStateOf("")
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var loadFailed by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(settingsDao) {
        settingsDao.insertDefault(BlockerSettingsEntity())
    }

    LaunchedEffect(repository) {
        try {
            apps = withContext(Dispatchers.IO) {
                repository.getInstalledApps()
            }
        } catch (exception: Exception) {
            loadFailed = true
        } finally {
            isLoading = false
        }
    }

    val otherApps = remember(apps) {
        apps.filterNot {
            it.packageName == INSTAGRAM_PACKAGE ||
                it.packageName == YOUTUBE_PACKAGE
        }
    }

    val query = searchQuery.trim()

    val showInstagram = query.isEmpty() ||
        "Instagram".contains(query, ignoreCase = true)

    val showReels = query.isEmpty() ||
        "Instagram Reels".contains(query, ignoreCase = true)

    val showYoutube = query.isEmpty() ||
        "YouTube".contains(query, ignoreCase = true)

    val showShorts = query.isEmpty() ||
        "YouTube Shorts".contains(query, ignoreCase = true)

    val filteredApps = remember(otherApps, query) {
        if (query.isEmpty()) {
            otherApps
        } else {
            otherApps.filter {
                it.label.contains(query, ignoreCase = true)
            }
        }
    }

    fun toggleWholeApp(packageName: String, enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (enabled) {
                blockedAppDao.insert(BlockedAppEntity(packageName))
            } else {
                blockedAppDao.delete(packageName)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.size(16.dp))

        Text(
            text = "Blockers",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.size(16.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text("Search apps or features")
            }
        )

        Spacer(Modifier.size(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (showInstagram) {
                item(key = "instagram_header") {
                    SectionLabel("INSTAGRAM")
                }

                item(key = "instagram_app") {
                    BlockerToggleRow(
                        title = "Instagram",
                        description = "Block the entire app",
                        checked = INSTAGRAM_PACKAGE in selectedPackages,
                        onCheckedChange = {
                            toggleWholeApp(INSTAGRAM_PACKAGE, it)
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (showReels) {
                item(key = "instagram_reels") {
                    BlockerToggleRow(
                        title = "Instagram Reels",
                        description = "Block Reels only",
                        checked = settings?.instagramReelsEnabled ?: false,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                settingsDao.insertDefault(BlockerSettingsEntity())
                                settingsDao.setInstagramReelsEnabled(enabled)
                            }
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (showYoutube) {
                item(key = "youtube_header") {
                    Spacer(Modifier.size(12.dp))
                    SectionLabel("YOUTUBE")
                }

                item(key = "youtube_app") {
                    BlockerToggleRow(
                        title = "YouTube",
                        description = "Block the entire app",
                        checked = YOUTUBE_PACKAGE in selectedPackages,
                        onCheckedChange = {
                            toggleWholeApp(YOUTUBE_PACKAGE, it)
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (showShorts) {
                item(key = "youtube_shorts") {
                    BlockerToggleRow(
                        title = "YouTube Shorts",
                        description = "Block Shorts only",
                        checked = settings?.youtubeShortsEnabled ?: false,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                settingsDao.insertDefault(BlockerSettingsEntity())
                                settingsDao.setYoutubeShortsEnabled(enabled)
                            }
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (query.isEmpty() || filteredApps.isNotEmpty()) {
                item(key = "other_apps_header") {
                    Spacer(Modifier.size(16.dp))
                    SectionLabel("OTHER APPS")
                }
            }

            if (isLoading) {
                item(key = "loading") {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(24.dp)
                            .size(28.dp)
                    )
                }
            } else if (loadFailed) {
                item(key = "load_error") {
                    Text(
                        text = "Couldn't load installed apps. Reopen this screen.",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName }
                ) { app ->
                    val selected = app.packageName in selectedPackages

                    AppSelectionRow(
                        app = app,
                        selected = selected,
                        onToggle = {
                            toggleWholeApp(app.packageName, !selected)
                        }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme
                            .outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }

            if (
                query.isNotEmpty() &&
                !showInstagram &&
                !showReels &&
                !showYoutube &&
                !showShorts &&
                filteredApps.isEmpty() &&
                !isLoading
            ) {
                item(key = "no_results") {
                    Text(
                        text = "No matching apps or features.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            top = 12.dp,
            bottom = 6.dp
        )
    )
}

@Composable
private fun BlockerToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
private fun AppSelectionRow(
    app: InstalledApp,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val iconBitmap = remember(app.packageName) {
        app.icon.toBitmap(
            width = 96,
            height = 96
        ).asImageBitmap()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = selected,
                role = Role.Switch,
                onValueChange = { onToggle() }
            )
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            bitmap = iconBitmap,
            contentDescription = null,
            modifier = Modifier.size(42.dp)
        )

        Text(
            text = app.label,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1
        )

        Switch(
            checked = selected,
            onCheckedChange = null
        )
    }
}
