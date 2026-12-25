package `in`.nabiul.mail.model

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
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

data class AdminUserItem(
    val id: Int,
    val email: String,
    val addressCount: Int,
    val createdAt: String
)

data class EmailAttachment(
    val filename: String,
    val base64Content: String,
    val sizeBytes: Long
)

data class SentAttachmentMeta(
    val filename: String,
    val sizeBytes: Long
)

data class SentMailItem(
    val id: Int,
    val address: String,
    val fromName: String = "",
    val toMail: String,
    val subject: String,
    val content: String,
    val isHtml: Boolean = false,
    val attachments: List<SentAttachmentMeta> = emptyList(),
    val createdAt: String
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
    private val rfc2047Regex = Regex("""=\?([^?]+)\?([BQ])\?([^?]*)\?=""", RegexOption.IGNORE_CASE)

    private data class MimeResult(
        var html: String? = null,
        var text: String? = null,
        val cidImages: MutableMap<String, String> = mutableMapOf()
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
        if (!explicitHtml.isNullOrBlank()) {
            val subj = decodeRfc2047(explicitSubject?.takeIf { it.isNotBlank() } ?: "(No Subject)")
            val cleanText = explicitText?.takeIf { it.isNotBlank() } ?: stripHtml(explicitHtml)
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
        val headers = parseHeaders(headerBlock)

        val subjectRaw = explicitSubject?.takeIf { it.isNotBlank() }
            ?: headers["subject"]
            ?: "(No Subject)"
        val parsedSubject = decodeRfc2047(subjectRaw).ifBlank { "(No Subject)" }

        val result = MimeResult()
        if (headerEndIdx > 0) {
            parseMimePart(normalized, result)
        } else {
            result.text = normalized
        }

        var htmlPart = result.html
        if (htmlPart != null && result.cidImages.isNotEmpty()) {
            result.cidImages.forEach { (cid, dataUri) ->
                htmlPart = htmlPart?.replace("cid:$cid", dataUri, ignoreCase = true)
            }
        }

        val plainText = result.text?.trim()
            ?: explicitText?.trim()
            ?: htmlPart?.let { stripHtml(it) }
            ?: normalized.take(2000)

        // If no HTML part was found, convert plain text (with clickable links) to a clean HTML view
        val finalHtml = htmlPart ?: plainTextToHtml(parsedSubject, source, plainText)

        return EmailMessage(
            id = id,
            source = source,
            address = address,
            subject = parsedSubject,
            textBody = plainText,
            htmlBody = finalHtml,
            raw = raw,
            createdAt = createdAt,
            otpCodes = extractOtpCodes(parsedSubject, plainText)
        )
    }

    private fun parseMimePart(partRaw: String, out: MimeResult) {
        val idx = partRaw.indexOf("\n\n")
        if (idx < 0) return
        val headers = parseHeaders(partRaw.substring(0, idx))
        val body = partRaw.substring(idx + 2)

        val contentType = headers["content-type"] ?: "text/plain"
        val ctLower = contentType.lowercase(Locale.US)
        val encoding = (headers["content-transfer-encoding"] ?: "").lowercase(Locale.US).trim()
        val charsetName = extractParam(contentType, "charset") ?: "UTF-8"

        if (ctLower.contains("multipart/")) {
            val boundary = extractParam(contentType, "boundary") ?: return
            val parts = body.split("--$boundary")
            for (p in parts) {
                val trimmed = p.trimStart('\r', '\n')
                if (trimmed.isEmpty() || trimmed.startsWith("--")) continue
                parseMimePart(trimmed, out)
            }
            return
        }

        val decodedBytes = decodeTransferEncoding(body, encoding)
        val contentId = headers["content-id"]?.trim()?.removePrefix("<")?.removeSuffix(">")

        if (ctLower.startsWith("image/") && contentId != null) {
            val mime = contentType.substringBefore(";").trim()
            val b64 = Base64.encodeToString(decodedBytes, Base64.NO_WRAP)
            out.cidImages[contentId] = "data:$mime;base64,$b64"
            return
        }

        val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        val decodedText = String(decodedBytes, charset)

        when {
            ctLower.contains("text/html") -> {
                if (out.html == null) out.html = decodedText
            }
            ctLower.contains("text/plain") -> {
                if (out.text == null) out.text = decodedText
            }
        }
    }

    private fun parseHeaders(headerBlock: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        var currentKey: String? = null
        for (line in headerBlock.lines()) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && currentKey != null) {
                map[currentKey] = (map[currentKey] ?: "") + " " + line.trim()
            } else {
                val colon = line.indexOf(':')
                if (colon > 0) {
                    currentKey = line.substring(0, colon).trim().lowercase(Locale.US)
                    map[currentKey] = line.substring(colon + 1).trim()
                }
            }
        }
        return map
    }

    private fun extractParam(headerVal: String, paramName: String): String? {
        val regex = Regex("""$paramName\s*=\s*"?([^";\s]+)"?""", RegexOption.IGNORE_CASE)
        return regex.find(headerVal)?.groupValues?.getOrNull(1)
    }

    private fun decodeTransferEncoding(body: String, encoding: String): ByteArray {
        return when {
            encoding.contains("base64") -> {
                val cleaned = body.replace(Regex("\\s+"), "")
                runCatching { Base64.decode(cleaned, Base64.DEFAULT) }
                    .getOrElse { body.toByteArray(Charsets.UTF_8) }
            }
            encoding.contains("quoted-printable") -> decodeQuotedPrintable(body)
            else -> body.toByteArray(Charsets.UTF_8)
        }
    }

    private fun decodeQuotedPrintable(input: String): ByteArray {
        val unwrapped = input.replace("=\n", "")
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < unwrapped.length) {
            val ch = unwrapped[i]
            if (ch == '=' && i + 2 < unwrapped.length) {
                val hex = unwrapped.substring(i + 1, i + 3)
                val byteVal = hex.toIntOrNull(16)
                if (byteVal != null) {
                    out.write(byteVal)
                    i += 3
                    continue
                }
            }
            out.write(ch.code and 0xFF)
            i++
        }
        return out.toByteArray()
    }

    private fun decodeRfc2047(text: String): String {
        return rfc2047Regex.replace(text) { m ->
            val charsetName = m.groupValues[1]
            val enc = m.groupValues[2].uppercase(Locale.US)
            val data = m.groupValues[3]
            val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
            val bytes = if (enc == "B") {
                runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrElse { data.toByteArray(charset) }
            } else {
                decodeQuotedPrintable(data.replace('_', ' '))
            }
            String(bytes, charset)
        }
    }

    private fun plainTextToHtml(subject: String, from: String, text: String): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace(Regex("""(https?://[^\s<]+)""")) { m ->
                val url = m.groupValues[1]
                """<a href="$url" style="color:#4F46E5;word-break:break-all;">$url</a>"""
            }
            .replace("\n", "<br/>")
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"/></head>
            <body style="font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;background:#f8fafc;color:#0f172a;padding:32px;margin:0;">
              <div style="max-width:760px;margin:0 auto;background:#ffffff;border-radius:14px;padding:28px;box-shadow:0 2px 12px rgba(15,23,42,0.08);line-height:1.65;font-size:16px;">
                $escaped
              </div>
            </body>
            </html>
        """.trimIndent()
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
