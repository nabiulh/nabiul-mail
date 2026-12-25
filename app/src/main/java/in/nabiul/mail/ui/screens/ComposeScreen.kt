package `in`.nabiul.mail.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.nabiul.mail.model.EmailAttachment
import `in`.nabiul.mail.ui.theme.IndigoPrimary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    fromAddress: String,
    isSending: Boolean,
    initialTo: String = "",
    initialSubject: String = "",
    initialBody: String = "",
    hasProfilePhoto: Boolean = false,
    onBack: () -> Unit,
    onSend: (
        fromName: String,
        toMail: String,
        subject: String,
        content: String,
        attachments: List<EmailAttachment>
    ) -> Unit
) {
    val context = LocalContext.current
    var fromName by remember { mutableStateOf("Nabiul Hasan") }
    var toMail by remember(initialTo) { mutableStateOf(initialTo) }
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var content by remember(initialBody) { mutableStateOf(initialBody) }
    var attachments by remember { mutableStateOf<List<EmailAttachment>>(emptyList()) }

    fun readUriAsAttachment(uri: Uri): EmailAttachment? {
        return runCatching {
            var displayName = "attachment"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx) ?: "attachment"
                }
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            EmailAttachment(
                filename = displayName,
                base64Content = b64,
                sizeBytes = bytes.size.toLong()
            )
        }.getOrNull()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val newlyAdded = uris.mapNotNull { readUriAsAttachment(it) }
        if (newlyAdded.isNotEmpty()) {
            attachments = (attachments + newlyAdded).distinctBy { it.filename }
        }
    }

    val cleanColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Compose", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = !isSending
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Attach File"
                        )
                    }
                    IconButton(
                        onClick = { onSend(fromName, toMail, subject, content, attachments) },
                        enabled = !isSending && toMail.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = IndigoPrimary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            if (isSending) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "From",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 16.dp)
                )
                Text(
                    text = if (hasProfilePhoto) "$fromAddress • Photo On" else fromAddress,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            TextField(
                value = fromName,
                onValueChange = { fromName = it },
                prefix = {
                    Text(
                        "Name   ",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                colors = cleanColors,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            TextField(
                value = toMail,
                onValueChange = { toMail = it },
                prefix = {
                    Text(
                        "To       ",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                placeholder = { Text("recipient@gmail.com") },
                singleLine = true,
                colors = cleanColors,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            TextField(
                value = subject,
                onValueChange = { subject = it },
                placeholder = { Text("Subject") },
                singleLine = true,
                colors = cleanColors,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            if (attachments.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    attachments.forEach { att ->
                        val sizeKb = (att.sizeBytes / 1024).coerceAtLeast(1)
                        InputChip(
                            selected = true,
                            onClick = { attachments = attachments.filterNot { it.filename == att.filename } },
                            label = { Text("${att.filename} (${sizeKb} KB)") },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }

            TextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Compose email...") },
                colors = cleanColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
