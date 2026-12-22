package com.globaledunews

import com.globaledunews.data.remote.RssAtomParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class RssAtomParserTest {
    private val parser = RssAtomParser()

    @Test
    fun parsesValidRss20FeedAndRejectsHttpLinks() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>University News</title>
                <item>
                  <title>New Scholarship Fund Announced for STEM Students</title>
                  <link>https://news.mit.edu/2026/scholarship-fund</link>
                  <description><![CDATA[<p>The institute launched a new scholarship program for incoming undergraduates.</p>]]></description>
                  <pubDate>Mon, 21 Dec 2026 10:00:00 +0000</pubDate>
                </item>
                <item>
                  <title>Insecure Item</title>
                  <link>http://insecure.example.com/item</link>
                  <description>Should be skipped because HTTPS is required.</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = parser.parse(ByteArrayInputStream(xml.toByteArray()))
        assertEquals(1, items.size)
        assertEquals("New Scholarship Fund Announced for STEM Students", items[0].title)
        assertTrue(items[0].summary.contains("scholarship program"))
    }
}
