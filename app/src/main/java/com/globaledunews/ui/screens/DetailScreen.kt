package com.globaledunews.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.ui.viewmodel.DetailUiState
import com.globaledunews.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    uiState: DetailUiState,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleRead: () -> Unit
) {
    val context = LocalContext.current
    val article = uiState.article

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Story Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (article != null) {
                        IconButton(onClick = onToggleBookmark) {
                            Icon(
                                if (uiState.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Toggle bookmark"
                            )
                        }
                        IconButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, article.title)
                                putExtra(Intent.EXTRA_TEXT, "${article.title} — ${article.sourceName}\n${article.url}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share story"))
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Share story")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (article == null) {
            Column(modifier = Modifier.padding(padding).padding(24.dp)) {
                Text("Story not found in local cache.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = "Article header image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }

            val verificationLabel = when (article.verificationStatus) {
                VerificationStatus.VERIFIED -> "Verified by ${article.sourceName}"
                VerificationStatus.UNVERIFIED -> "Unverified announcement (single source)"
            }
            val announcementType = if (article.isOfficialAnnouncement) {
                "Official Institutional Announcement"
            } else {
                "Independent Education Reporting"
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = "$verificationLabel • $announcementType",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Text(
                text = article.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Source: ${article.sourceName} (${article.location})\nPublished: ${DateUtils.formatShortDate(article.publicationDate)} • Retrieved: ${DateUtils.formatShortDate(article.retrievalDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Text(text = article.summary, style = MaterialTheme.typography.bodyLarge)

            if (article.originalExcerpt.isNotBlank() && article.originalExcerpt != article.summary) {
                Text("Excerpt", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = article.originalExcerpt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (uiState.clusteredSources.size > 1) {
                HorizontalDivider()
                Text("Multiple Source Credits (${uiState.clusteredSources.size})", style = MaterialTheme.typography.titleSmall)
                uiState.clusteredSources.forEach { src ->
                    Text(
                        text = "• ${src.sourceName} — ${DateUtils.formatShortDate(src.publicationDate)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(article.url))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                    Text("  Read Original")
                }
                OutlinedButton(onClick = onToggleRead) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Text(if (article.isRead) " Read" else " Mark Read")
                }
            }
        }
    }
}
