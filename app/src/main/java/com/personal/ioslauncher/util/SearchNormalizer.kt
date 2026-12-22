package com.personal.ioslauncher.util

import java.text.Normalizer
import java.util.Locale

object SearchNormalizer {
    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val replaced = input
            .replace('đ', 'd')
            .replace('Đ', 'D')
        val decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return DIACRITICS_REGEX
            .replace(decomposed, "")
            .lowercase(Locale.ROOT)
            .trim()
    }

    fun matches(label: String, packageName: String, query: String): Boolean {
        val normQuery = normalize(query)
        if (normQuery.isEmpty()) return true
        val normLabel = normalize(label)
        if (normLabel.contains(normQuery)) return true
        // Also support matching initials (e.g. "cd" -> "Cài đặt")
        val words = normLabel.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size >= 2) {
            val initials = words.joinToString("") { it.first().toString() }
            if (initials.contains(normQuery)) return true
        }
        return packageName.lowercase(Locale.ROOT).contains(normQuery)
    }
}
