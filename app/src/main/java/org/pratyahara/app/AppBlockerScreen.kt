package org.pratyahara.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.local.entity.BlockedAppEntity
import org.pratyahara.app.domain.model.InstalledApp
import org.pratyahara.app.platform.apps.InstalledAppsRepository

@Composable
fun AppBlockerScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext

    val database = remember(context) {
        PratyaharaDatabase.getInstance(context)
    }
    val dao = remember(database) {
        database.blockedAppDao()
    }
    val repository = remember(context) {
        InstalledAppsRepository(context)
    }

    val selectedPackages by dao.observeBlockedPackages()
        .collectAsState(initial = emptyList())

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

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(searchQuery.trim(), ignoreCase = true)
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
            text = "App blocking",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.size(6.dp))

        Text(
            text = "${selectedPackages.size} selected",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.size(16.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text("Search apps")
            }
        )

        Spacer(Modifier.size(12.dp))

        when {
            isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            loadFailed -> {
                Text(
                    text = "Couldn't load installed apps. Please reopen this screen.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            filteredApps.isEmpty() -> {
                Text(
                    text = if (apps.isEmpty()) {
                        "No launchable apps found."
                    } else {
                        "No matching apps."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(
                        items = filteredApps,
                        key = { it.packageName }
                    ) { app ->
                        val selected = app.packageName in selectedPackages

                        AppSelectionRow(
                            app = app,
                            selected = selected,
                            onToggle = {
                                scope.launch(Dispatchers.IO) {
                                    if (selected) {
                                        dao.delete(app.packageName)
                                    } else {
                                        dao.insert(
                                            BlockedAppEntity(
                                                packageName = app.packageName
                                            )
                                        )
                                    }
                                }
                            }
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(
                                alpha = 0.5f
                            )
                        )
                    }
                }
            }
        }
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
                role = Role.Checkbox,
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

        Checkbox(
            checked = selected,
            onCheckedChange = null
        )
    }
}
