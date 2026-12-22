package com.globaledunews.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.globaledunews.BuildConfig
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.preferences.ThemeMode
import com.globaledunews.data.preferences.UserPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    articles: List<ArticleEntity>,
    onArticleClick: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Saved Stories (Offline)") }) }) { padding ->
        if (articles.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No saved stories yet. Bookmark articles to read offline.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(articles, key = { it.id }) { article ->
                    NewsCard(
                        article = article,
                        isBookmarked = true,
                        showImage = true,
                        onClick = { onArticleClick(article.id) },
                        onToggleBookmark = { onRemoveBookmark(article.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyDigestScreen(
    articles: List<ArticleEntity>,
    onArticleClick: (String) -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Daily Digest (Last 24h)") }) }) { padding ->
        if (articles.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text("No verified education updates in the last 24 hours.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(articles, key = { it.id }) { article ->
                    NewsCard(
                        article = article,
                        isBookmarked = false,
                        showImage = true,
                        onClick = { onArticleClick(article.id) },
                        onToggleBookmark = {}
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onThemeChange: (ThemeMode) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onSyncChange: (Int, Boolean, Boolean, Boolean) -> Unit,
    onNotifChange: (Boolean, Boolean, Boolean, Int, Int, Int) -> Unit,
    onOpenSubmitSource: () -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Settings & Privacy") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Appearance", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.themeMode == mode,
                        onClick = { onThemeChange(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Text("Text Size (${(prefs.textScale * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = prefs.textScale,
                onValueChange = onTextScaleChange,
                valueRange = 0.85f..1.4f
            )

            HorizontalDivider()
            Text("Offline & Bandwidth", style = MaterialTheme.typography.titleMedium)
            ToggleRow("Sync on Wi-Fi Only", prefs.wifiOnlySync) {
                onSyncChange(prefs.syncIntervalHours, it, prefs.lowBandwidthMode, prefs.offlineDownloadMode)
            }
            ToggleRow("Low-Bandwidth Mode (No images on cellular)", prefs.lowBandwidthMode) {
                onSyncChange(prefs.syncIntervalHours, prefs.wifiOnlySync, it, prefs.offlineDownloadMode)
            }
            ToggleRow("Offline Download Mode (Pre-fetch images)", prefs.offlineDownloadMode) {
                onSyncChange(prefs.syncIntervalHours, prefs.wifiOnlySync, prefs.lowBandwidthMode, it)
            }

            HorizontalDivider()
            Text("Notifications (Quiet Hours ${prefs.quietHoursStart}:00–${prefs.quietHoursEnd}:00)", style = MaterialTheme.typography.titleMedium)
            ToggleRow("Breaking News Alerts", prefs.breakingAlertsEnabled) {
                onNotifChange(it, prefs.dailyDigestEnabled, prefs.policyAlertsEnabled, prefs.dailyDigestHour, prefs.quietHoursStart, prefs.quietHoursEnd)
            }
            ToggleRow("Daily Digest", prefs.dailyDigestEnabled) {
                onNotifChange(prefs.breakingAlertsEnabled, it, prefs.policyAlertsEnabled, prefs.dailyDigestHour, prefs.quietHoursStart, prefs.quietHoursEnd)
            }
            ToggleRow("Policy & Regulator Alerts", prefs.policyAlertsEnabled) {
                onNotifChange(prefs.breakingAlertsEnabled, prefs.dailyDigestEnabled, it, prefs.dailyDigestHour, prefs.quietHoursStart, prefs.quietHoursEnd)
            }

            HorizontalDivider()
            Text("Coverage & Feedback", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Our curated registry prioritizes official university, ministry, and accredited media feeds. Coverage currently has gaps in several regions and non-English languages — source suggestions and corrections are welcome.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onOpenSubmitSource, modifier = Modifier.fillMaxWidth()) {
                Text("Suggest a Source or Report Correction")
            }

            HorizontalDivider()
            Text("Privacy", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "No account or login is required. Your preferences and bookmarks stay on your device. No personal user data is collected or sold.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitSourceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var institution by remember { mutableStateOf("") }
    var feedUrl by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("Suggest Source / Feedback") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Help expand verified education coverage by suggesting an official institutional RSS/Atom feed or reporting a factual correction.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("Institution or Organization Name") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = feedUrl,
                onValueChange = { feedUrl = it },
                label = { Text("Official Newsroom or RSS URL (HTTPS)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = region,
                onValueChange = { region = it },
                label = { Text("Country / Region & Language") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Correction Details or Notes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val subject = Uri.encode("CampusWire Source Submission: $institution")
                    val body = Uri.encode("Institution: $institution\nURL: $feedUrl\nRegion/Lang: $region\nNotes: $notes")
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${BuildConfig.FEEDBACK_EMAIL}?subject=$subject&body=$body"))
                    context.startActivity(Intent.createChooser(intent, "Send source submission"))
                    onBack()
                },
                enabled = institution.isNotBlank() && feedUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send via Email")
            }
        }
    }
}
