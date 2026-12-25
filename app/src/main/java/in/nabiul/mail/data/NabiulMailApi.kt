package `in`.nabiul.mail.data

import `in`.nabiul.mail.model.AdminAddressItem
import `in`.nabiul.mail.model.AdminUserItem
import `in`.nabiul.mail.model.EmailAttachment
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.model.EmailParser
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.model.SentAttachmentMeta
import `in`.nabiul.mail.model.SentMailItem
import `in`.nabiul.mail.model.ServerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class NabiulMailApi(
    private val baseUrlProvider: () -> String
) {
    private val dohBootstrapClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val resilientDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val sysResult = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull()
            if (!sysResult.isNullOrEmpty()) return sysResult

            val dohResult = resolveViaDoh(hostname)
            if (dohResult.isNotEmpty()) return dohResult

            if (hostname.equals("api.nabiul.in", ignoreCase = true)) {
                return listOf(
                    InetAddress.getByAddress(hostname, byteArrayOf(104, 21, 1, 65)),
                    InetAddress.getByAddress(hostname, byteArrayOf(172.toByte(), 67, 128.toByte(), 188.toByte()))
                )
            }
            throw UnknownHostException("Unable to resolve host \"$hostname\"")
        }

        private fun resolveViaDoh(hostname: String): List<InetAddress> {
            val urls = listOf(
                "https://1.1.1.1/dns-query?name=$hostname&type=A",
                "https://1.0.0.1/dns-query?name=$hostname&type=A",
                "https://dns.google/resolve?name=$hostname&type=A"
            )
            for (u in urls) {
                runCatching {
                    val req = Request.Builder()
                        .url(u)
                        .header("Accept", "application/dns-json")
                        .get()
                        .build()
                    dohBootstrapClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val ans = json.optJSONArray("Answer") ?: return@use
                        val addrs = buildList {
                            for (i in 0 until ans.length()) {
                                val obj = ans.getJSONObject(i)
                                if (obj.optInt("type") == 1) {
                                    val ipBytes = InetAddress.getByName(obj.getString("data")).address
                                    add(InetAddress.getByAddress(hostname, ipBytes))
                                }
                            }
                        }
                        if (addrs.isNotEmpty()) return addrs
                    }
                }
            }
            return emptyList()
        }
    }

    private val client = OkHttpClient.Builder()
        .dns(resilientDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = baseUrlProvider().trim().trimEnd('/')

    suspend fun fetchSettings(): Result<ServerSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/open_api/settings")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                val domains = jsonArrayToList(json.optJSONArray("domains")).ifEmpty { listOf("nabiul.in") }
                val defaultDomains = jsonArrayToList(json.optJSONArray("defaultDomains")).ifEmpty { domains }
                ServerSettings(
                    domains = domains,
                    defaultDomains = defaultDomains,
                    enableUserCreateEmail = json.optBoolean("enableUserCreateEmail", true),
                    enableUserDeleteEmail = json.optBoolean("enableUserDeleteEmail", true),
                    version = json.optString("version", "v1.15.0")
                )
            }
        }
    }

    suspend fun createAddress(
        prefixName: String,
        domain: String,
        userToken: String? = null
    ): Result<MailboxAccount> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", prefixName.trim())
                put("domain", domain.trim())
            }
            val reqBuilder = Request.Builder()
                .url("${baseUrl()}/api/new_address")
                .post(payload.toString().toRequestBody(jsonMediaType))
            if (!userToken.isNullOrBlank()) {
                reqBuilder.header("x-user-token", userToken)
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                MailboxAccount(
                    address = json.getString("address"),
                    jwt = json.getString("jwt"),
                    addressId = json.optInt("address_id", 0)
                )
            }
        }
    }

    suspend fun fetchMails(
        jwt: String,
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<EmailMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/mails?limit=$limit&offset=$offset")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                val arr = json.optJSONArray("results") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        add(
                            EmailParser.parseRawEmail(
                                id = item.optInt("id", i),
                                source = item.optString("source", "Unknown Sender"),
                                address = item.optString("address", ""),
                                raw = item.optString("raw", ""),
                                createdAt = item.optString("created_at", ""),
                                explicitSubject = item.optString("subject", "").takeIf { it.isNotBlank() },
                                explicitText = item.optString("text", "").takeIf { it.isNotBlank() },
                                explicitHtml = item.optString("html", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun deleteMail(jwt: String, mailId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/mails/$mailId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun deleteAddress(jwt: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/delete_address")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun fetchAdminAddresses(
        adminPassword: String,
        limit: Int = 50
    ): Result<Pair<Int, List<AdminAddressItem>>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/admin/address?limit=$limit&offset=0")
                .header("x-admin-auth", adminPassword)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                val count = json.optInt("count", 0)
                val arr = json.optJSONArray("results") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            AdminAddressItem(
                                id = o.optInt("id", 0),
                                name = o.optString("name", ""),
                                createdAt = o.optString("created_at", ""),
                                mailCount = o.optInt("mail_count", 0)
                            )
                        )
                    }
                }
                count to items
            }
        }
    }

    suspend fun adminDeleteAddress(
        adminPassword: String,
        addressId: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/admin/delete_address/$addressId")
                .header("x-admin-auth", adminPassword)
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun registerUser(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val req = Request.Builder()
                .url("${baseUrl()}/user_api/register")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
            }
        }
    }

    suspend fun loginUser(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val req = Request.Builder()
                .url("${baseUrl()}/user_api/login")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                JSONObject(body).getString("jwt")
            }
        }
    }

    suspend fun bindAddress(addressJwt: String, userToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/user_api/bind_address")
                .header("Authorization", "Bearer $addressJwt")
                .header("x-user-token", userToken)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (!body.contains("already", ignoreCase = true)) {
                        error("HTTP ${resp.code}: $body")
                    }
                }
            }
        }
    }

    suspend fun fetchBoundAddresses(userToken: String): Result<List<MailboxAccount>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/user_api/bind_address?limit=100&offset=0")
                .header("x-user-token", userToken)
                .get()
                .build()
            val rawItems = client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val arr = JSONObject(body).optJSONArray("results") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(o.getInt("id") to o.getString("name"))
                    }
                }
            }
            buildList {
                for ((id, name) in rawItems) {
                    val jwtReq = Request.Builder()
                        .url("${baseUrl()}/user_api/bind_address_jwt/$id")
                        .header("x-user-token", userToken)
                        .get()
                        .build()
                    val jwt = client.newCall(jwtReq).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) "" else JSONObject(body).optString("jwt", "")
                    }
                    if (jwt.isNotBlank()) {
                        add(MailboxAccount(address = name, jwt = jwt, addressId = id))
                    }
                }
            }
        }
    }

    suspend fun fetchAdminMails(
        adminPassword: String,
        address: String,
        limit: Int = 30
    ): Result<List<EmailMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/admin/mails?address=${java.net.URLEncoder.encode(address, "UTF-8")}&limit=$limit&offset=0")
                .header("x-admin-auth", adminPassword)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val arr = JSONObject(body).optJSONArray("results") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        add(
                            EmailParser.parseRawEmail(
                                id = item.optInt("id", i),
                                source = item.optString("source", "Unknown Sender"),
                                address = item.optString("address", address),
                                raw = item.optString("raw", ""),
                                createdAt = item.optString("created_at", ""),
                                explicitSubject = item.optString("subject", "").takeIf { it.isNotBlank() },
                                explicitText = item.optString("text", "").takeIf { it.isNotBlank() },
                                explicitHtml = item.optString("html", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchAdminUsers(
        adminPassword: String
    ): Result<List<AdminUserItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/admin/users?limit=100&offset=0")
                .header("x-admin-auth", adminPassword)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val arr = JSONObject(body).optJSONArray("results") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            AdminUserItem(
                                id = o.optInt("id", 0),
                                email = o.optString("user_email", ""),
                                addressCount = o.optInt("address_count", 0),
                                createdAt = o.optString("created_at", "")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun adminCreateUser(
        adminPassword: String,
        email: String,
        password: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val req = Request.Builder()
                .url("${baseUrl()}/admin/users")
                .header("x-admin-auth", adminPassword)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
            }
        }
    }

    suspend fun adminDeleteUser(
        adminPassword: String,
        userId: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/admin/users/$userId")
                .header("x-admin-auth", adminPassword)
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun adminBindAddress(
        adminPassword: String,
        userEmail: String,
        addressId: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("user_email", userEmail.trim())
                put("address_id", addressId)
            }
            val req = Request.Builder()
                .url("${baseUrl()}/admin/users/bind_address")
                .header("x-admin-auth", adminPassword)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (!body.contains("already", ignoreCase = true)) {
                        error("HTTP ${resp.code}: $body")
                    }
                }
            }
        }
    }

    suspend fun sendMail(
        jwt: String,
        fromName: String,
        fromAddress: String,
        toMail: String,
        subject: String,
        content: String,
        attachments: List<EmailAttachment> = emptyList(),
        senderPhotoBase64: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val finalSubject = subject.trim().ifBlank { "(No Subject)" }
            val finalContent = content.trim().ifBlank {
                if (attachments.isNotEmpty()) "Please find the attached file(s)." else " "
            }
            val escapedHtml = finalContent
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\n", "<br/>")
            val signatureHtml = if (!senderPhotoBase64.isNullOrBlank()) {
                val safeName = fromName.trim().ifBlank { fromAddress }
                """
                <div style="margin-top:20px;padding-top:14px;border-top:1px solid #e5e7eb;display:flex;align-items:center;gap:12px;">
                  <img src="data:image/jpeg;base64,$senderPhotoBase64" alt="$safeName" width="44" height="44" style="width:44px;height:44px;border-radius:50%;object-fit:cover;"/>
                  <div style="font-size:13px;line-height:1.4;">
                    <div style="font-weight:700;color:#111827;">$safeName</div>
                    <div style="color:#6b7280;">$fromAddress</div>
                  </div>
                </div>
                """.trimIndent()
            } else ""
            val htmlBody = """
                <!DOCTYPE html>
                <html>
                <head><meta charset="utf-8"/></head>
                <body style="font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;color:#1f2937;line-height:1.6;font-size:15px;">
                  <div>$escapedHtml</div>
                  $signatureHtml
                </body>
                </html>
            """.trimIndent()

            val attArray = JSONArray()
            attachments.forEach { att ->
                attArray.put(
                    JSONObject().apply {
                        put("filename", att.filename)
                        put("content", att.base64Content)
                        put("size", att.sizeBytes)
                    }
                )
            }

            val payload = JSONObject().apply {
                put("from_name", fromName.trim())
                put("to_mail", toMail.trim())
                put("to_name", "")
                put("subject", finalSubject)
                put("content", htmlBody)
                put("text_content", finalContent)
                put("is_html", true)
                if (attachments.isNotEmpty()) {
                    put("attachments", attArray)
                }
            }
            val req = Request.Builder()
                .url("${baseUrl()}/api/send_mail")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
            }
        }
    }

    suspend fun fetchSentMails(
        jwt: String,
        limit: Int = 50
    ): Result<List<SentMailItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/sendbox?limit=$limit&offset=0")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val arr = JSONObject(body).optJSONArray("results") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val rawJson = runCatching { JSONObject(o.optString("raw", "{}")) }.getOrNull()
                        val attArr = rawJson?.optJSONArray("attachments")
                        val atts = buildList {
                            if (attArr != null) {
                                for (j in 0 until attArr.length()) {
                                    val ao = attArr.optJSONObject(j) ?: continue
                                    add(
                                        SentAttachmentMeta(
                                            filename = ao.optString("filename", "file"),
                                            sizeBytes = ao.optLong("size", 0L)
                                        )
                                    )
                                }
                            }
                        }
                        val textFallback = rawJson?.optString("text_content", "")?.takeIf { it.isNotBlank() }
                        val rawContent = rawJson?.optString("content", "") ?: ""
                        add(
                            SentMailItem(
                                id = o.optInt("id", i),
                                address = o.optString("address", ""),
                                fromName = rawJson?.optString("from_name", "") ?: "",
                                toMail = rawJson?.optString("to_mail", "") ?: "",
                                subject = rawJson?.optString("subject", "(No Subject)") ?: "(No Subject)",
                                content = textFallback ?: rawContent.replace(Regex("<[^>]+>"), " ").trim(),
                                isHtml = rawJson?.optBoolean("is_html", false) ?: false,
                                attachments = atts,
                                createdAt = o.optString("created_at", "")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun deleteSentMail(jwt: String, id: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/sendbox/$id")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotBlank()) add(v)
            }
        }
    }
}
