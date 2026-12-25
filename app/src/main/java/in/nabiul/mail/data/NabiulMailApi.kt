package `in`.nabiul.mail.data

import `in`.nabiul.mail.model.AdminAddressItem
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.model.EmailParser
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.model.ServerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class NabiulMailApi(
    private val baseUrlProvider: () -> String
) {
    private val client = OkHttpClient.Builder()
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
        domain: String
    ): Result<MailboxAccount> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", prefixName.trim())
                put("domain", domain.trim())
            }
            val req = Request.Builder()
                .url("${baseUrl()}/api/new_address")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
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
