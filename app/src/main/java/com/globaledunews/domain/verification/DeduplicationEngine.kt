package com.globaledunews.domain.verification

import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus
import java.util.Locale
import java.util.UUID

/**
 * Clusters duplicate/syndicated stories using normalized token Jaccard similarity
 * and enforces strict editorial verification rules:
 * - Tier-1 official/major sources -> VERIFIED
 * - Tier-2 sources -> VERIFIED only if corroborated by another distinct source; otherwise UNVERIFIED
 * - Tier-3 sources -> UNVERIFIED unless corroborated by a Tier-1 source
 */
class DeduplicationEngine(
    private val similarityThreshold: Double = 0.55
) {
    private val stopWords = setOf(
        "the", "a", "an", "of", "in", "on", "to", "for", "and", "or", "with",
        "at", "by", "from", "as", "is", "are", "was", "were", "be", "new", "says"
    )

    fun normalizeTokens(text: String): Set<String> {
        return text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 2 && it !in stopWords }
            .toSet()
    }

    fun titleSimilarity(titleA: String, titleB: String): Double {
        val setA = normalizeTokens(titleA)
        val setB = normalizeTokens(titleB)
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        return intersection / union
    }

    fun evaluateVerificationStatus(
        sourceTier: Int,
        corroboratingCount: Int,
        hasTier1Corroboration: Boolean
    ): VerificationStatus {
        return when {
            sourceTier == 1 -> VerificationStatus.VERIFIED
            sourceTier == 2 && corroboratingCount >= 1 -> VerificationStatus.VERIFIED
            sourceTier >= 3 && hasTier1Corroboration -> VerificationStatus.VERIFIED
            else -> VerificationStatus.UNVERIFIED
        }
    }

    /**
     * Merges incoming articles against existing cached articles, assigning shared duplicateGroupIds,
     * suppressing duplicates from the primary feed, and upgrading verification when corroborated.
     */
    fun processBatch(
        incoming: List<ArticleEntity>,
        existing: List<ArticleEntity>
    ): List<ArticleEntity> {
        val working = existing.toMutableList()
        val output = mutableListOf<ArticleEntity>()

        for (candidate in incoming) {
            if (working.any { it.url == candidate.url }) continue

            val match = working.firstOrNull { existingItem ->
                titleSimilarity(existingItem.title, candidate.title) >= similarityThreshold
            }

            if (match != null) {
                val groupId = match.duplicateGroupId
                val allSources = (match.corroboratingSources + match.sourceName + candidate.sourceName)
                    .distinct()
                val hasTier1 = match.sourceTier == 1 || candidate.sourceTier == 1
                val newStatus = evaluateVerificationStatus(
                    sourceTier = minOf(match.sourceTier, candidate.sourceTier),
                    corroboratingCount = (allSources.size - 1).coerceAtLeast(0),
                    hasTier1Corroboration = hasTier1
                )

                val updatedMatch = match.copy(
                    verificationStatus = newStatus,
                    corroboratingSources = allSources
                )
                val duplicateEntry = candidate.copy(
                    duplicateGroupId = groupId,
                    isClusterPrimary = false,
                    verificationStatus = newStatus,
                    corroboratingSources = allSources
                )

                val idx = working.indexOfFirst { it.id == match.id }
                if (idx >= 0) working[idx] = updatedMatch
                working.add(duplicateEntry)
                output.removeAll { it.id == updatedMatch.id }
                output.add(updatedMatch)
                output.add(duplicateEntry)
            } else {
                val status = evaluateVerificationStatus(
                    sourceTier = candidate.sourceTier,
                    corroboratingCount = 0,
                    hasTier1Corroboration = candidate.sourceTier == 1
                )
                val fresh = candidate.copy(
                    duplicateGroupId = candidate.duplicateGroupId.ifBlank { UUID.randomUUID().toString() },
                    isClusterPrimary = true,
                    verificationStatus = status,
                    corroboratingSources = listOf(candidate.sourceName),
                    isOfficialAnnouncement = candidate.sourceType == SourceType.UNIVERSITY ||
                        candidate.sourceType == SourceType.GOVT
                )
                working.add(fresh)
                output.add(fresh)
            }
        }
        return output
    }
}
