package com.globaledunews.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val availableRegions = listOf("Global", "North America", "Europe", "Asia-Pacific", "Middle East & Africa", "Latin America")
private val availableLanguages = listOf("en" to "English", "es" to "Spanish", "fr" to "French", "de" to "German", "hi" to "Hindi")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (regions: Set<String>, languages: Set<String>) -> Unit
) {
    val selectedRegions = remember { mutableStateListOf("Global") }
    val selectedLangs = remember { mutableStateListOf("en") }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Welcome to CampusWire",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Verified, short-form updates from universities, schools, research institutes, and education ministries worldwide. No login or personal tracking required.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Select Preferred Regions", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                availableRegions.forEach { region ->
                    val selected = region in selectedRegions
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) selectedRegions.remove(region) else selectedRegions.add(region)
                        },
                        label = { Text(region) }
                    )
                }
            }

            Text("Select Preferred Languages", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                availableLanguages.forEach { (code, label) ->
                    val selected = code in selectedLangs
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected && selectedLangs.size > 1) selectedLangs.remove(code)
                            else if (!selected) selectedLangs.add(code)
                        },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    val regions = if ("Global" in selectedRegions) emptySet() else selectedRegions.toSet()
                    onComplete(regions, selectedLangs.toSet())
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Start Reading")
            }
        }
    }
}
