package com.globaledunews

import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.domain.verification.DeduplicationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeduplicationEngineTest {
    private val engine = DeduplicationEngine()

    private fun makeArticle(
        id: String,
        title: String,
        sourceName: String,
        tier: Int,
        url: String
    ) = ArticleEntity(
        id = id,
        title = title,
        summary = "Summary text",
        content = "Excerpt text",
        originalExcerpt = "Excerpt text",
        sourceId = sourceName.lowercase(),
        sourceName = sourceName,
        sourceUrl = "https://example.org/rss",
        sourceType = SourceType.MEDIA,
        sourceTier = tier,
        isOfficialAnnouncement = false,
        publicationDate = 1_700_000_000_000L,
        retrievalDate = 1_700_000_000_000L,
        url = url,
        imageUrl = null,
        language = "en",
        country = "GLOBAL",
        region = "Global",
        institutionName = sourceName,
        categoryTags = listOf("Policy"),
        location = "Global",
        verificationStatus = VerificationStatus.UNVERIFIED,
        duplicateGroupId = ""
    )

    @Test
    fun suppressesDuplicatesAndUpgradesTier2VerificationWhenCorroborated() {
        val a1 = makeArticle("1", "Ministry Announces National Higher Education Reform", "Regional Edu News", 2, "https://a.org/1")
        val a2 = makeArticle("2", "National Higher Education Reform Announced by Ministry", "Global Edu Media", 2, "https://b.org/2")

        val processed = engine.processBatch(listOf(a1, a2), emptyList())
        assertEquals(2, processed.size)
        val primary = processed.first { it.id == "1" }
        val dup = processed.first { it.id == "2" }

        assertTrue(primary.isClusterPrimary)
        assertFalse(dup.isClusterPrimary)
        assertEquals(primary.duplicateGroupId, dup.duplicateGroupId)
        assertEquals(VerificationStatus.VERIFIED, primary.verificationStatus)
        assertEquals(2, primary.corroboratingSources.size)
    }

    @Test
    fun singleUnverifiedTier3SourceRemainsUnverified() {
        val unverified = makeArticle("3", "Rumor About Campus Closure", "Unverified Blog", 3, "https://c.org/3")
        val processed = engine.processBatch(listOf(unverified), emptyList())
        assertEquals(VerificationStatus.UNVERIFIED, processed.first().verificationStatus)
    }
}
