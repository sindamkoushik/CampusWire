package com.globaledunews.data.remote

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.SAXParserFactory

data class ParsedFeedItem(
    val title: String,
    val link: String,
    val summary: String,
    val originalExcerpt: String,
    val imageUrl: String?,
    val publishedAtEpochMs: Long,
    val author: String?
)

/**
 * Standards-compliant RSS 2.0 and Atom 1.0 parser using SAXParserFactory
 * (runs identically on Android API 26+ and JVM unit tests in GitHub Actions).
 * Strips HTML markup and builds concise factual summaries without copying full articles.
 */
class RssAtomParser {

    fun parse(inputStream: InputStream): List<ParsedFeedItem> {
        val items = mutableListOf<ParsedFeedItem>()
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val saxParser = factory.newSAXParser()

        val handler = object : DefaultHandler() {
            private var inItem = false
            private var currentTag = ""
            private val textBuf = StringBuilder()

            private var title = ""
            private var link = ""
            private var description = ""
            private var imageUrl: String? = null
            private var pubDateRaw = ""
            private var author: String? = null

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (qName ?: localName ?: "").lowercase(Locale.US)
                currentTag = tag
                textBuf.setLength(0)

                if (tag == "item" || tag == "entry") {
                    inItem = true
                    title = ""
                    link = ""
                    description = ""
                    imageUrl = null
                    pubDateRaw = ""
                    author = null
                } else if (inItem && attributes != null) {
                    when (tag) {
                        "link" -> {
                            val href = attributes.getValue("href")
                            val rel = attributes.getValue("rel")
                            if (!href.isNullOrBlank() && (rel == null || rel == "alternate")) {
                                link = href.trim()
                            }
                        }
                        "enclosure", "media:content", "media:thumbnail" -> {
                            val type = attributes.getValue("type") ?: ""
                            val url = attributes.getValue("url")
                            if (!url.isNullOrBlank() && imageUrl == null &&
                                (type.startsWith("image") || tag != "enclosure")
                            ) {
                                imageUrl = url.trim()
                            }
                        }
                    }
                }
            }

            override fun characters(ch: CharArray?, start: Int, length: Int) {
                if (inItem && ch != null) {
                    textBuf.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (qName ?: localName ?: "").lowercase(Locale.US)
                if (inItem) {
                    val value = textBuf.toString()
                    when (tag) {
                        "title" -> if (title.isBlank()) title = value
                        "link" -> if (link.isBlank()) link = value
                        "description", "summary", "content:encoded", "content" -> {
                            if (description.isBlank()) description = value.take(1200)
                        }
                        "pubdate", "published", "updated", "dc:date" -> {
                            if (pubDateRaw.isBlank()) pubDateRaw = value
                        }
                        "author", "dc:creator" -> {
                            if (author.isNullOrBlank()) author = value
                        }
                        "item", "entry" -> {
                            inItem = false
                            val cleanTitle = cleanText(title)
                            val cleanLink = link.trim()
                            if (cleanTitle.isNotBlank() && cleanLink.startsWith("https://")) {
                                val cleanDesc = cleanText(description)
                                items += ParsedFeedItem(
                                    title = cleanTitle,
                                    link = cleanLink,
                                    summary = buildConciseSummary(cleanDesc),
                                    originalExcerpt = cleanDesc.take(420).trim(),
                                    imageUrl = imageUrl?.takeIf { it.startsWith("https://") },
                                    publishedAtEpochMs = parseDateToEpochMs(pubDateRaw.trim()),
                                    author = author?.let(::cleanText)?.takeIf { it.isNotBlank() }
                                )
                            }
                        }
                    }
                }
                currentTag = ""
                textBuf.setLength(0)
            }
        }

        saxParser.parse(inputStream, handler)
        return items
    }

    private fun cleanText(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun buildConciseSummary(cleanText: String): String {
        if (cleanText.isBlank()) return ""
        val sentences = cleanText.split(Regex("(?<=[.!?])\\s+"))
        val firstTwo = sentences.take(2).joinToString(" ").trim()
        return if (firstTwo.length <= 220) firstTwo else cleanText.take(217).trimEnd() + "..."
    }

    internal fun parseDateToEpochMs(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        runCatching { return Instant.parse(raw).toEpochMilli() }
        runCatching { return ZonedDateTime.parse(raw, DateTimeFormatter.ISO_DATE_TIME).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }

        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            runCatching {
                val parsed = SimpleDateFormat(pattern, Locale.US).parse(raw)
                if (parsed != null) return parsed.time
            }
        }
        return System.currentTimeMillis()
    }
}
