package com.globaledunews.domain.verification

import java.util.Locale

object TopicClassifier {
    private val keywordMap: Map<String, List<String>> = mapOf(
        "Admissions" to listOf("admission", "enroll", "enrollment", "applicant", "application deadline", "intake", "matriculation"),
        "Exam Results" to listOf("exam", "result", "board exam", "sat", "act", "gcse", "a-level", "jee", "neet", "cbse", "grading"),
        "Rankings" to listOf("ranking", "ranked", "qs world", "league table", "top universities", "best colleges"),
        "Accreditation" to listOf("accreditation", "accredited", "charter", "audit", "quality assurance", "regulator"),
        "Policy" to listOf("ministry", "department of education", "policy", "legislation", "tuition", "funding", "curriculum", "reform", "visa"),
        "Research" to listOf("research", "breakthrough", "grant", "laboratory", "study finds", "fellowship", "faculty", "innovation"),
        "Scholarships" to listOf("scholarship", "bursary", "financial aid", "stipend", "fellowship"),
        "Campus" to listOf("campus", "strike", "closure", "safety", "president", "chancellor", "dean", "partnership", "building")
    )

    fun classify(title: String, summary: String): List<String> {
        val haystack = "$title $summary".lowercase(Locale.US)
        val matched = keywordMap.entries
            .filter { (_, keywords) -> keywords.any { kw -> haystack.contains(kw) } }
            .map { it.key }
        return if (matched.isEmpty()) listOf("General") else matched
    }

    /**
     * Filters out non-news noise such as standalone job listings, Q&A threads, or pure academic paper preprints.
     */
    fun isEducationNews(title: String, summary: String): Boolean {
        val text = "$title $summary".lowercase(Locale.US)
        val excludedPatterns = listOf(
            "now hiring:", "job opening:", "vacancy:", "apply now for position",
            "ask me anything", "q&a thread", "arxiv:"
        )
        return excludedPatterns.none { text.contains(it) }
    }
}
