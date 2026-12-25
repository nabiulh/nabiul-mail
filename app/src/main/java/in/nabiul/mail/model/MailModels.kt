package `in`.nabiul.mail.model

import java.util.Locale

data class MailboxAccount(
    val address: String,
    val jwt: String,
    val addressId: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class EmailMessage(
    val id: Int,
    val source: String,
    val address: String,
    val subject: String,
    val textBody: String,
    val htmlBody: String?,
    val raw: String,
    val createdAt: String,
    val otpCodes: List<String> = emptyList()
)

data class ServerSettings(
    val domains: List<String> = listOf("nabiul.in"),
    val defaultDomains: List<String> = listOf("nabiul.in"),
    val enableUserCreateEmail: Boolean = true,
    val enableUserDeleteEmail: Boolean = true,
    val version: String = "v1.15.0"
)

data class AdminAddressItem(
    val id: Int,
    val name: String,
    val createdAt: String,
    val mailCount: Int
)

enum class AppThemeMode(val label: String) {
    COLORFUL("Colorful"),
    DARK("Dark"),
    LIGHT("Light")
}

object NameSequenceGenerator {
    val BASE_NAMES = listOf(
        "suraj",
        "nabil",
        "habiba",
        "afra",
        "ahil",
        "umeera",
        "begum",
        "mozaffar",
        "akbar",
        "sekale",
        "ojifa",
        "lalmohammad",
        "alom",
        "pappa",
        "bhai",
        "haba",
        "raj"
    )

    private const val MAX_SERIAL = 999
    private val plainCount = BASE_NAMES.size
    private val serialTotal = plainCount * MAX_SERIAL

    fun candidateAt(index: Int): String {
        if (index < 0) return BASE_NAMES.first()
        if (index < plainCount) {
            return BASE_NAMES[index]
        }
        val offset = index - plainCount
        if (offset < serialTotal) {
            val nameIdx = offset / MAX_SERIAL
            val num = (offset % MAX_SERIAL) + 1
            return "${BASE_NAMES[nameIdx]}$num"
        }
        val name = BASE_NAMES.random()
        val randomNum = (1000..999999).random()
        return "$name$randomNum"
    }
}

object EmailParser {
    private val otpRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")
    private val otpContextRegex = Regex(
        """(?:otp|code|verify|verification|pin|passcode|token|কোড|ওটিপি)[:\s\-is]*([A-Z0-9]{4,8})""",
        RegexOption.IGNORE_CASE
    )

    fun extractOtpCodes(subject: String, body: String): List<String> {
        val combined = "$subject\n$body"
        val found = linkedSetOf<String>()
        otpContextRegex.findAll(combined).forEach { match ->
            val code = match.groupValues[1].trim()
            if (code.any { it.isDigit() }) {
                found.add(code)
            }
        }
        if (found.isEmpty()) {
            otpRegex.findAll(combined).forEach { match ->
                val num = match.groupValues[1]
                // Skip common years like 2024..2029 unless no other candidate
                if (num.length in 4..8 && num !in setOf("2024", "2025", "2026", "2027", "2028")) {
                    found.add(num)
                }
            }
        }
        return found.take(3)
    }

    fun parseRawEmail(
        id: Int,
        source: String,
        address: String,
        raw: String,
        createdAt: String,
        explicitSubject: String? = null,
        explicitText: String? = null,
        explicitHtml: String? = null
    ): EmailMessage {
        if (!explicitText.isNullOrBlank() || !explicitHtml.isNullOrBlank()) {
            val subj = explicitSubject?.takeIf { it.isNotBlank() } ?: "(No Subject)"
            val cleanText = explicitText?.takeIf { it.isNotBlank() }
                ?: stripHtml(explicitHtml.orEmpty())
            return EmailMessage(
                id = id,
                source = source,
                address = address,
                subject = subj,
                textBody = cleanText,
                htmlBody = explicitHtml,
                raw = raw,
                createdAt = createdAt,
                otpCodes = extractOtpCodes(subj, cleanText)
            )
        }

        val normalized = raw.replace("\r\n", "\n")
        val headerEndIdx = normalized.indexOf("\n\n")
        val headerBlock = if (headerEndIdx > 0) normalized.substring(0, headerEndIdx) else ""
        val bodyBlock = if (headerEndIdx > 0) normalized.substring(headerEndIdx + 2) else normalized

        var parsedSubject = explicitSubject?.takeIf { it.isNotBlank() } ?: ""
        if (parsedSubject.isBlank()) {
            val subjLine = headerBlock.lines()
                .firstOrNull { it.lowercase(Locale.US).startsWith("subject:") }
            if (subjLine != null) {
                parsedSubject = subjLine.substringAfter(":").trim()
            }
        }
        if (parsedSubject.isBlank()) parsedSubject = "(No Subject)"

        val isHtml = bodyBlock.contains("<html", ignoreCase = true) ||
            bodyBlock.contains("<body", ignoreCase = true) ||
            bodyBlock.contains("<div", ignoreCase = true) ||
            bodyBlock.contains("<p>", ignoreCase = true)

        val htmlPart = if (isHtml) extractHtmlSection(bodyBlock) else null
        val textPart = if (htmlPart != null) stripHtml(htmlPart) else bodyBlock.trim()

        return EmailMessage(
            id = id,
            source = source,
            address = address,
            subject = parsedSubject,
            textBody = textPart.ifBlank { raw.take(2000) },
            htmlBody = htmlPart,
            raw = raw,
            createdAt = createdAt,
            otpCodes = extractOtpCodes(parsedSubject, textPart)
        )
    }

    private fun extractHtmlSection(body: String): String {
        val htmlStart = body.indexOf("<html", ignoreCase = true)
        val htmlEnd = body.lastIndexOf("</html>", ignoreCase = true)
        return if (htmlStart >= 0 && htmlEnd > htmlStart) {
            body.substring(htmlStart, htmlEnd + 7)
        } else {
            body
        }
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>|</div>|</tr>|</li>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
