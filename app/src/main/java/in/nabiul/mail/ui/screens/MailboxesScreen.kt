package `in`.nabiul.mail.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.ui.theme.AmberWarm
import `in`.nabiul.mail.ui.theme.IndigoPrimary
import `in`.nabiul.mail.ui.theme.RoseDanger

@Composable
fun MailboxesScreen(
    mailboxes: List<MailboxAccount>,
    activeAddress: String?,
    pinnedAddresses: List<String>,
    cloudUserEmail: String,
    isCreating: Boolean,
    isSyncing: Boolean,
    onQuickCreateRandom: () -> Unit,
    onOpenCustomCreate: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOutCloud: () -> Unit,
    onSelectMailbox: (MailboxAccount) -> Unit,
    onTogglePin: (MailboxAccount) -> Unit,
    onMoveToTop: (MailboxAccount) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onPickPhoto: (MailboxAccount) -> Unit,
    onDeleteMailbox: (MailboxAccount) -> Unit,
    photoForAddress: (String) -> String? = { null }
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (cloudUserEmail.isNotBlank()) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = IndigoPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (cloudUserEmail.isNotBlank()) "Cloud Backup Active" else "Cloud Backup & Restore",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (cloudUserEmail.isNotBlank()) {
                                    "Synced as $cloudUserEmail • Safe across phone resets"
                                } else {
                                    "Sign in to keep your @nabiul.in addresses forever even if you clear data or format your phone."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (cloudUserEmail.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSyncing) "Syncing..." else "Sync Now")
                            }
                            FilledTonalButton(
                                onClick = onSignOutCloud,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Sign Out")
                            }
                        }
                    } else {
                        Button(
                            onClick = onOpenCloudSync,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enable Cloud Backup / Restore", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Nabiul Mailboxes (${mailboxes.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Create unlimited @nabiul.in addresses & switch anytime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onQuickCreateRandom,
                    enabled = !isCreating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCreating) "Creating..." else "Random Email", fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = onOpenCustomCreate,
                    enabled = !isCreating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Custom Prefix", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        items(mailboxes, key = { it.address }) { account ->
            val isActive = account.address == activeAddress
            val isPinned = account.address in pinnedAddresses
            val isFirstPinned = isPinned && pinnedAddresses.firstOrNull() == account.address
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (isActive) IndigoPrimary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectMailbox(account) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val photoB64 = photoForAddress(account.address)
                    val bitmap = remember(photoB64) {
                        photoB64?.let {
                            runCatching {
                                val bytes = Base64.decode(it, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                    } else if (isActive) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.address,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isPinned) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = AmberWarm.copy(alpha = 0.18f),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "PRIMARY",
                                        color = AmberWarm,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (isActive) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = IndigoPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "Active",
                                        color = IndigoPrimary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isPinned && !isFirstPinned) {
                        IconButton(onClick = { onMoveToTop(account) }) {
                            Icon(
                                Icons.Rounded.VerticalAlignTop,
                                contentDescription = "Move to Top",
                                tint = IndigoPrimary
                            )
                        }
                    }
                    IconButton(onClick = { onTogglePin(account) }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = if (isPinned) "Unpin Primary" else "Pin as Primary",
                            tint = if (isPinned) AmberWarm else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onPickPhoto(account) }) {
                        Icon(
                            Icons.Rounded.AddAPhoto,
                            contentDescription = "Set Profile Photo",
                            tint = IndigoPrimary
                        )
                    }
                    IconButton(onClick = { onCopyText("Email", account.address) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Email")
                    }
                    if (isPinned) {
                        IconButton(onClick = { onDeleteMailbox(account) }) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Protected Primary Email",
                                tint = AmberWarm
                            )
                        }
                    } else {
                        IconButton(onClick = { onDeleteMailbox(account) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Mailbox",
                                tint = RoseDanger
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
