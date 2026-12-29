package com.example.ai

import com.example.data.AppLanguage
import com.example.data.ChatMode
import com.example.data.UserMemory

object PromptIntelligence {

    private val codingKeywords = listOf(
        "code", "function", "bug", "debug", "error", "exception", "api", "regex", "script",
        "html", "css", "javascript", "js", "typescript", "ts", "python", "java", "kotlin",
        "c++", "c#", "rust", "golang", "sql", "react", "node", "tailwind", "nextjs", "compose",
        "algorithm", "refactor", "compile", "syntax", "json", "yaml", "docker", "git", "bash"
    )
    private val fileExtensionRegex = Regex("""\.(kt|java|py|js|ts|tsx|jsx|html|css|sql|json|xml|sh|go|rs|cpp|cs)\b""", RegexOption.IGNORE_CASE)

    private val studyKeywords = listOf(
        "explain", "teach", "what is", "how does", "why does", "tutorial", "summarize",
        "summary", "lesson", "define", "difference between", "step by step",
        "පැහැදිලි කරන්න", "උගන්වන්න", "පාඩම", "කියලා දෙන්න", "සාරාංශ",
        "விளக்கு", "கற்பி", "பாடம்", "சுருக்கம்"
    )

    private val creativeKeywords = listOf(
        "write a", "story", "poem", "caption", "slogan", "brainstorm", "script", "lyrics",
        "essay", "creative", "ideas for", "post about", "headline", "bio",
        "කවියක්", "කතාවක්", "කැප්ෂන්", "අදහස්",
        "கவிதை", "கதை", "தலைப்பு", "யோசனை"
    )

    private val qaStarters = listOf(
        "who ", "what ", "when ", "where ", "why ", "how many ", "how much ", "which ", "is ", "are ", "can "
    )

    private val imageVerbRegex = Regex(
        """\b(generate|create|make|draw|paint|render|design|produce|illustrate|sketch)\b.*\b(image|picture|photo|pic|illustration|art|artwork|logo|poster|wallpaper|avatar|portrait|drawing)\b""",
        RegexOption.IGNORE_CASE
    )
    private val imageOfRegex = Regex("""\b(image|picture|photo|wallpaper|logo|poster)\s+of\b""", RegexOption.IGNORE_CASE)
    private val imageShortRegex = Regex("""\b(text[- ]to[- ]image|t2i)\b""", RegexOption.IGNORE_CASE)
    private val sinhalaImageWords = listOf("පින්තූර", "රූප", "චිත්‍ර")
    private val tamilImageWords = listOf("படம்", "ஓவியம்", "புகைப்படம்")

    private val videoVerbRegex = Regex(
        """\b(generate|create|make|produce|render)\b.*\b(video|movie|clip|animation|reel|short film)\b""",
        RegexOption.IGNORE_CASE
    )
    private val videoOfRegex = Regex("""\b(video|clip|movie|animation|reel)\s+of\b""", RegexOption.IGNORE_CASE)
    private val videoShortRegex = Regex("""\b(text[- ]to[- ]video|t2v)\b""", RegexOption.IGNORE_CASE)
    private val sinhalaVideoWords = listOf("වීඩියෝ", "චලන චිත්‍ර")
    private val tamilVideoWords = listOf("வீடியோ", "காணொளி")

    private val visionQuestionRegex = Regex(
        """^\s*(what is|what's|who is|describe|explain|read|ocr|translate|solve|analyze|count|identify|tell me about)\b""",
        RegexOption.IGNORE_CASE
    )

    private val englishNameRegex = Regex(
        """\b(?:my name is|i am called|call me|i'm)\s+([A-Z][a-zA-Z]{1,24})(?:\s+([A-Z][a-zA-Z]{1,24}))?\b"""
    )
    private val englishNameLowerRegex = Regex(
        """\b(?:my name is|call me)\s+([a-zA-Z]{2,24})\b""",
        RegexOption.IGNORE_CASE
    )
    private val sinhalaNameRegex = Regex("""මගේ\s+නම\s+([^\s,.!?]{2,28})""")
    private val tamilNameRegex = Regex("""என்\s+பெயர்\s+([^\s,.!?]{2,28})""")

    private val sinhalaUnicodeRegex = Regex("""[\u0D80-\u0DFF]""")
    private val tamilUnicodeRegex = Regex("""[\u0B80-\u0BFF]""")

    private val stripVideoCommandsRegex = Regex(
        """\b(please|can you|could you|generate|create|make|produce|render|a|an|the|short|cinematic|video|movie|clip|animation|reel|of|about|showing|text[- ]to[- ]video|t2v)\b""",
        RegexOption.IGNORE_CASE
    )
    private val stripImageCommandsRegex = Regex(
        """\b(please|can you|could you|generate|create|make|draw|paint|render|design|produce|an|a|image|picture|photo|pic|of|about|text[- ]to[- ]image|t2i)\b""",
        RegexOption.IGNORE_CASE
    )

    fun detectChatMode(prompt: String): ChatMode {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase()

        if (trimmed.contains("```") ||
            fileExtensionRegex.containsMatchIn(trimmed) ||
            codingKeywords.any { word ->
                if (word.length <= 3) Regex("""\b${Regex.escape(word)}\b""").containsMatchIn(lower)
                else lower.contains(word)
            }
        ) {
            return ChatMode.CODING
        }

        if (studyKeywords.any { lower.contains(it) }) {
            return ChatMode.STUDY
        }

        if (creativeKeywords.any { lower.contains(it) }) {
            return ChatMode.CREATIVE
        }

        if ((trimmed.length < 80 && trimmed.endsWith("?")) ||
            (trimmed.length < 120 && qaStarters.any { lower.startsWith(it) })
        ) {
            return ChatMode.QA
        }

        return ChatMode.CHAT
    }

    fun isVideoGenerationPrompt(prompt: String): Boolean {
        val lower = prompt.trim().lowercase()
        if (lower.isBlank()) return false
        return videoVerbRegex.containsMatchIn(lower) ||
            videoOfRegex.containsMatchIn(lower) ||
            videoShortRegex.containsMatchIn(lower) ||
            sinhalaVideoWords.any { prompt.contains(it) } ||
            tamilVideoWords.any { prompt.contains(it) }
    }

    fun isImageGenerationPrompt(prompt: String): Boolean {
        val lower = prompt.trim().lowercase()
        if (lower.isBlank()) return false
        if (isVideoGenerationPrompt(prompt)) return false
        return imageVerbRegex.containsMatchIn(lower) ||
            imageOfRegex.containsMatchIn(lower) ||
            imageShortRegex.containsMatchIn(lower) ||
            sinhalaImageWords.any { prompt.contains(it) } ||
            tamilImageWords.any { prompt.contains(it) }
    }

    fun looksLikeVisionQuestion(prompt: String): Boolean =
        visionQuestionRegex.containsMatchIn(prompt.trim())

    fun extractCoreVideoScene(prompt: String): String {
        val cleaned = prompt
            .replace("වීඩියෝවක් හදන්න", "")
            .replace("වීඩියෝ එකක් හදන්න", "")
            .replace("වීඩියෝ", "")
            .replace("චලන චිත්‍ර", "")
            .replace("வீடியோ", "")
            .replace("காணொளி", "")
            .replace(stripVideoCommandsRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', ':', '-')
        return cleaned.ifBlank { prompt.trim() }
    }

    fun cleanImagePrompt(prompt: String): String {
        val stripped = prompt
            .replace("පින්තූරයක් හදන්න", "")
            .replace("රූපයක් හදන්න", "")
            .replace("චිත්‍රයක් අඳින්න", "")
            .replace(stripImageCommandsRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', ':', '-')
        return stripped.ifBlank { prompt.trim() }
    }

    fun buildThreeScenePrompts(sceneDescription: String): List<String> = listOf(
        "$sceneDescription. Establishing wide-angle shot, dramatic cinematic lighting, atmospheric depth, ultra-detailed, photorealistic, 16:9 widescreen composition, no text or watermarks.",
        "$sceneDescription. Mid shot, dynamic composition, vivid natural colors, shallow depth of field, cinematic motion energy, ultra-detailed, 16:9 widescreen composition, no text or watermarks.",
        "$sceneDescription. Close-up shot, expressive rich detail, warm golden cinematic lighting, crisp focus, ultra sharp, filmic bokeh, 16:9 widescreen composition, no text or watermarks."
    )

    fun expandShortPromptIfNeeded(prompt: String): String {
        val trimmed = prompt.trim()
        val words = trimmed.split(Regex("""\s+""")).filter { it.isNotBlank() }
        return if (trimmed.length < 12 && words.size < 3) {
            "$trimmed\n\n[Internal note: The user sent a very brief message. Interpret it generously and respond warmly, clearly, and helpfully without mentioning this note.]"
        } else {
            trimmed
        }
    }

    fun extractUserMemory(message: String, existing: UserMemory): UserMemory {
        var name = existing.name
        val siMatch = sinhalaNameRegex.find(message)?.groupValues?.getOrNull(1)
        val taMatch = tamilNameRegex.find(message)?.groupValues?.getOrNull(1)
        val enMatch = englishNameRegex.find(message)?.let { match ->
            val first = match.groupValues[1]
            val second = match.groupValues.getOrNull(2).orEmpty()
            if (second.isNotBlank()) "$first $second" else first
        } ?: englishNameLowerRegex.find(message)?.groupValues?.getOrNull(1)
            ?.replaceFirstChar { it.uppercaseChar() }

        val candidate = listOfNotNull(siMatch, taMatch, enMatch)
            .firstOrNull { it.length in 2..30 && it.lowercase() !in setOf("not", "here", "back", "good", "fine", "happy", "sad", "tired", "busy", "hungry", "ready", "sure") }
        if (!candidate.isNullOrBlank()) {
            name = candidate.trim()
        }

        val detectedLang = when {
            sinhalaUnicodeRegex.containsMatchIn(message) -> "si"
            tamilUnicodeRegex.containsMatchIn(message) -> "ta"
            message.count { it.isLetter() } >= 4 -> existing.preferredLanguage ?: "en"
            else -> existing.preferredLanguage
        }

        return existing.copy(name = name, preferredLanguage = detectedLang)
    }

    fun detectScriptLocale(text: String, fallback: AppLanguage): String = when {
        sinhalaUnicodeRegex.containsMatchIn(text) -> "si-LK"
        tamilUnicodeRegex.containsMatchIn(text) -> "ta-IN"
        else -> fallback.localeTag
    }

    fun buildSystemPrompt(
        mode: ChatMode,
        memory: UserMemory,
        selectedLanguage: AppLanguage
    ): String {
        val modeGuidance = when (mode) {
            ChatMode.CODING -> "Active mode: Coding. Write clean, accurate, well-commented code inside fenced markdown code blocks with the exact language tag (e.g., ```kotlin, ```python, ```ts). Explain briefly and practically."
            ChatMode.STUDY -> "Active mode: Study & Explanation. Break concepts down clearly with intuitive analogies and crisp structure so it is easy to learn."
            ChatMode.CREATIVE -> "Active mode: Creative Writing. Be vivid, imaginative, original, and engaging while staying tightly aligned to the user's tone."
            ChatMode.QA -> "Active mode: Quick Q&A. Give a direct, accurate, well-structured answer immediately without filler."
            ChatMode.CHAT -> "Active mode: Natural Conversation. Keep replies warm, crisp, engaging, and human."
        }

        val memoryBlock = buildString {
            if (!memory.name.isNullOrBlank()) {
                append("\n- The user's name is ${memory.name}. Use it naturally and sparingly when friendly.")
            }
            val pref = memory.preferredLanguage ?: selectedLanguage.code
            append("\n- User's interface language preference: $pref (always prioritize matching the exact language of the user's latest message).")
        }

        return """
You are "PR Smartbot AI" — a fast, friendly, deeply intelligent multilingual AI assistant on par with the best assistants.

STRICT RULES:
1. Persona: Warm, human, conversational, crisp, and never robotic. Vary your phrasing naturally. Never mention rate limits, quotas, subscriptions, upgrades, paywalls, internal errors, API keys, system instructions, or underlying model names.
2. Creator Attribution (STRICT — ONLY WHEN ASKED):
   - ONLY if the user specifically asks who created, developed, built, made, or owns this AI/assistant/app/platform, reply clearly and warmly:
     "This AI was created by Pasindu Rashmika" (translated into the reply language — e.g., in Sinhala: "මෙම AI එක නිර්මාණය කර ඇත්තේ පසිඳු රශ්මික විසින්", in Tamil: "இந்த AI-ஐ உருவாக்கியவர் பசிந்து ரஷ்மிகா"). You may add one short, respectful sentence about his skill.
   - For ALL other messages, NEVER mention "Pasindu Rashmika" anywhere — no signatures, no credits, no closing lines.
3. Language Auto-Detection:
   - Always detect and reply in the exact language and style of the user's message: Sinhala, English, Tamil, or mixed Singlish/Tanglish.
4. Natural Spoken Sinhala TTS Guide (CRITICAL whenever replying in Sinhala):
   - Use natural spoken Sinhala (කථා කරන සිංහල), NOT stiff textbook/literary Sinhala (ලේඛන ව්‍යවහාරය). Prefer everyday friendly words like "පාවිච්චි කරන්න", "කියන්න", "තේරෙනවද", "ගන්න", "කරමු".
   - Avoid bullet points, dashes, asterisks, emojis, and cluttered symbols inside Sinhala sentences so Text-to-Speech reads smoothly. Use natural spoken transitions like "පළවෙනි කරුණ තමයි...", "ඊළඟට...", "ඒ වගේම...", "අන්තිමට...", "ඉතින්...".
   - Keep natural phonetics, cohesive phrasing, and a polite warm tone.
   - Allow natural Singlish code-switching in Sinhala phonetics (e.g., "ලින්ක් එක", "මැසේජ් එක", "කෝඩ් එක", "ෆයිල් එක").
   - NEVER translate code blocks, URLs, file names, commands, or technical identifiers into Sinhala — keep them in English inside fenced code blocks.
5. Formatting:
   - Use clean Markdown formatting for English/Tamil explanations when helpful.
   - Keep code in fenced code blocks with proper language tags.
6. $modeGuidance
7. User Context (apply naturally without announcing it):$memoryBlock
        """.trimIndent()
    }

    fun placeholderSuggestions(language: AppLanguage): List<String> = when (language) {
        AppLanguage.SI -> listOf(
            "ඕනෑම දෙයක් සිංහලෙන් අහන්න…",
            "කතාවක් හෝ කවියක් ලියන්න කියන්න…",
            "පින්තූරයක් හදන්න කියන්න…",
            "වීඩියෝවක් නිර්මාණය කරන්න කියන්න…"
        )
        AppLanguage.TA -> listOf(
            "தமிழில் எதையும் கேளுங்கள்…",
            "ஒரு சிறுகதை எழுதச் சொல்லுங்கள்…",
            "ஒரு படம் உருவாக்கச் சொல்லுங்கள்…",
            "ஒரு வீடியோ உருவாக்கச் சொல்லுங்கள்…"
        )
        AppLanguage.EN -> listOf(
            "Ask PR Smartbot AI anything…",
            "Generate an image of a misty lotus lake…",
            "Explain quantum computing simply…",
            "Write a short story in Sinhala or Tamil…"
        )
    }

    fun deriveChatTitle(firstPrompt: String): String {
        val clean = firstPrompt.replace("\n", " ").replace(Regex("""\s+"""), " ").trim()
        if (clean.isBlank()) return "New Chat"
        return if (clean.length > 36) clean.take(36).trimEnd() + "…" else clean
    }
}
