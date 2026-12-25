package `in`.nabiul.mail.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.ui.components.ActiveMailboxCard
import `in`.nabiul.mail.ui.components.OtpPillButton
import `in`.nabiul.mail.ui.theme.CyanAccent
import `in`.nabiul.mail.ui.theme.IndigoPrimary
import `in`.nabiul.mail.ui.theme.RoseDanger
import `in`.nabiul.mail.ui.theme.VioletSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    activeMailbox: MailboxAccount?,
    savedCount: Int,
    emails: List<EmailMessage>,
    isLoading: Boolean,
    isCreating: Boolean,
    autoRefreshEnabled: Boolean,
    secondsUntilRefresh: Int,
    onRefresh: () -> Unit,
    onCopyAddress: (String) -> Unit,
    onCopyOtp: (String) -> Unit,
    onQuickCreateRandom: () -> Unit,
    onOpenCustomCreate: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onOpenMail: (EmailMessage) -> Unit,
    onDeleteMail: (EmailMessage) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredEmails = remember(emails, searchQuery) {
        if (searchQuery.isBlank()) emails
        else {
            val q = searchQuery.trim().lowercase()
            emails.filter {
                it.subject.lowercase().contains(q) ||
                    it.source.lowercase().contains(q) ||
                    it.textBody.lowercase().contains(q)
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ActiveMailboxCard(
                    activeMailbox = activeMailbox,
                    savedCount = savedCount,
                    isCreating = isCreating,
                    onCopyAddress = onCopyAddress,
                    onQuickCreateRandom = onQuickCreateRandom,
                    onOpenCustomCreate = onOpenCustomCreate,
                    onOpenSwitcher = onOpenSwitcher
                )
            }

            if (isLoading) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Inbox (${filteredEmails.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (autoRefreshEnabled && activeMailbox != null) {
                            Text(
                                text = "Auto-refresh in ${secondsUntilRefresh}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FilledTonalIconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Inbox"
                        )
                    }
                }
            }

            if (emails.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search sender, subject, or OTP...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (filteredEmails.isEmpty()) {
                item {
                    EmptyInboxCard(
                        hasActiveMailbox = activeMailbox != null,
                        isFiltered = searchQuery.isNotBlank()
                    )
                }
            } else {
                items(filteredEmails, key = { it.id }) { mail ->
                    EmailCardItem(
                        mail = mail,
                        onClick = { onOpenMail(mail) },
                        onCopyOtp = onCopyOtp,
                        onDelete = { onDeleteMail(mail) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EmailCardItem(
    mail: EmailMessage,
    onClick: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onDelete: () -> Unit
) {
    val avatarColors = remember {
        listOf(IndigoPrimary, VioletSecondary, CyanAccent, Color(0xFF059669), Color(0xFFD97706))
    }
    val avatarColor = avatarColors[kotlin.math.abs(mail.source.hashCode()) % avatarColors.size]
    val initial = mail.source.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "M"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(avatarColor.copy(alpha = 0.16f))
                ) {
                    Text(
                        text = initial,
                        color = avatarColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mail.source,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mail.createdAt.ifBlank { "Just now" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Mail",
                        tint = RoseDanger.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = mail.subject,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = mail.textBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (mail.otpCodes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    mail.otpCodes.forEach { code ->
                        OtpPillButton(otpCode = code, onCopyOtp = onCopyOtp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInboxCard(
    hasActiveMailbox: Boolean,
    isFiltered: Boolean
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 38.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                tint = IndigoPrimary.copy(alpha = 0.65f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    isFiltered -> "No matching emails"
                    hasActiveMailbox -> "Waiting for incoming emails..."
                    else -> "No Nabiul Mail address yet"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    isFiltered -> "Try a different keyword or clear the search box."
                    hasActiveMailbox -> "Copy your @nabiul.in address above and use it anywhere. Verification codes & emails will appear here automatically."
                    else -> "Tap \"1-Click New Mail\" above to create your first @nabiul.in address."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
