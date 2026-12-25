package `in`.nabiul.mail

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.util.Base64
import java.io.ByteArrayOutputStream
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.nabiul.mail.data.MailboxStorage
import `in`.nabiul.mail.data.NabiulMailApi
import `in`.nabiul.mail.model.AdminAddressItem
import `in`.nabiul.mail.model.AdminUserItem
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.model.NameSequenceGenerator
import `in`.nabiul.mail.model.SentMailItem
import `in`.nabiul.mail.model.ServerSettings
import `in`.nabiul.mail.notification.MailCheckWorker
import `in`.nabiul.mail.notification.NotificationHelper
import `in`.nabiul.mail.ui.components.AuthorizedLoginScreen
import `in`.nabiul.mail.ui.components.CloudSyncDialog
import `in`.nabiul.mail.ui.components.CreateCustomEmailDialog
import `in`.nabiul.mail.ui.components.MailboxSwitcherSheet
import `in`.nabiul.mail.ui.components.OtpPillButton
import `in`.nabiul.mail.ui.components.SectionLockGate
import `in`.nabiul.mail.ui.screens.AboutDeveloperScreen
import `in`.nabiul.mail.ui.screens.AdminScreen
import `in`.nabiul.mail.ui.screens.ComposeScreen
import `in`.nabiul.mail.ui.screens.InboxScreen
import `in`.nabiul.mail.ui.screens.MailDetailScreen
import `in`.nabiul.mail.ui.screens.MailboxesScreen
import `in`.nabiul.mail.ui.screens.SentDetailScreen
import `in`.nabiul.mail.ui.screens.SentScreen
import `in`.nabiul.mail.ui.screens.SettingsScreen
import `in`.nabiul.mail.ui.theme.AmberWarm
import `in`.nabiul.mail.ui.theme.CyanAccent
import `in`.nabiul.mail.ui.theme.DeepIndigo
import `in`.nabiul.mail.ui.theme.DeepMidnight
import `in`.nabiul.mail.ui.theme.EmeraldOtp
import `in`.nabiul.mail.ui.theme.IndigoPrimary
import `in`.nabiul.mail.ui.theme.NabiulMailTheme
import `in`.nabiul.mail.ui.theme.RoseDanger
import `in`.nabiul.mail.ui.theme.VioletSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingOpenAddress = mutableStateOf<String?>(null)
    private val pendingOpenMailId = mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotifIntent(intent)
        enableEdgeToEdge()
        setContent {
            NabiulMailApp(
                pendingOpenAddress = pendingOpenAddress.value,
                pendingOpenMailId = pendingOpenMailId.value,
                onConsumedPendingOpen = {
                    pendingOpenAddress.value = null
                    pendingOpenMailId.value = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotifIntent(intent)
    }

    private fun handleNotifIntent(intent: Intent?) {
        val addr = intent?.getStringExtra("open_address")
        val mailId = intent?.getIntExtra("open_mail_id", -1) ?: -1
        if (!addr.isNullOrBlank()) {
            pendingOpenAddress.value = addr
            if (mailId > 0) pendingOpenMailId.value = mailId
        }
    }
}

private enum class NavTab(val label: String, val icon: ImageVector) {
    INBOX("Inbox", Icons.Rounded.Inbox),
    SENT("Sent", Icons.Rounded.Outbox),
    MAILBOXES("All Mail", Icons.Rounded.AlternateEmail),
    ADMIN("Admin", Icons.Rounded.AdminPanelSettings),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun NabiulMailApp(
    pendingOpenAddress: String? = null,
    pendingOpenMailId: Int? = null,
    onConsumedPendingOpen: () -> Unit = {}
) {
    val context = LocalContext.current
    val storage = remember { MailboxStorage(context) }
    var apiBaseUrl by remember { mutableStateOf(storage.getApiBaseUrl()) }
    val api = remember { NabiulMailApi { apiBaseUrl } }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var themeMode by remember { mutableStateOf(storage.getThemeMode()) }
    var autoRefreshEnabled by remember { mutableStateOf(storage.isAutoRefreshEnabled()) }
    var serverSettings by remember { mutableStateOf(ServerSettings()) }

    var pinnedAddresses by remember { mutableStateOf(storage.getPinnedAddresses()) }
    fun sortWithPinned(list: List<MailboxAccount>, pinned: List<String> = pinnedAddresses): List<MailboxAccount> {
        val byAddr = list.associateBy { it.address }
        val pinnedBoxes = pinned.mapNotNull { byAddr[it] }
        val unpinnedBoxes = list.filterNot { it.address in pinned }
        return pinnedBoxes + unpinnedBoxes
    }

    var mailboxes by remember { mutableStateOf(sortWithPinned(storage.getMailboxes())) }
    var activeMailbox by remember {
        mutableStateOf(
            storage.getActiveAddress()?.let { addr ->
                storage.getMailboxes().firstOrNull { it.address == addr }
            } ?: storage.getMailboxes().firstOrNull()
        )
    }

    var emails by remember { mutableStateOf<List<EmailMessage>>(emptyList()) }
    var sentMails by remember { mutableStateOf<List<SentMailItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoadingMails by remember { mutableStateOf(false) }
    var isLoadingSent by remember { mutableStateOf(false) }
    var isSendingMail by remember { mutableStateOf(false) }
    var isCreatingMail by remember { mutableStateOf(false) }
    var secondsUntilRefresh by remember { mutableIntStateOf(10) }

    var currentTab by remember { mutableStateOf(NavTab.INBOX) }
    var selectedMail by remember { mutableStateOf<EmailMessage?>(null) }
    var selectedSentMail by remember { mutableStateOf<SentMailItem?>(null) }
    var showComposeScreen by remember { mutableStateOf(false) }
    var composeInitialTo by remember { mutableStateOf("") }
    var composeInitialSubject by remember { mutableStateOf("") }
    var composeInitialBody by remember { mutableStateOf("") }
    var photoTargetAddress by remember { mutableStateOf<String?>(null) }
    var photoRefreshTick by remember { mutableIntStateOf(0) }
    var showAboutDeveloper by remember { mutableStateOf(false) }
    var isAdminSettingsUnlocked by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showSwitcherSheet by remember { mutableStateOf(false) }
    var showCloudSyncDialog by remember { mutableStateOf(false) }

    // Cloud sync state
    var cloudUserEmail by remember { mutableStateOf(storage.getUserEmail()) }
    var cloudUserToken by remember { mutableStateOf(storage.getUserToken()) }
    var isSyncingCloud by remember { mutableStateOf(false) }
    var cloudAuthError by remember { mutableStateOf<String?>(null) }

    // Admin state
    var adminPassword by remember { mutableStateOf(storage.getAdminPassword()) }
    var adminTotalCount by remember { mutableIntStateOf(0) }
    var adminAddresses by remember { mutableStateOf<List<AdminAddressItem>>(emptyList()) }
    var adminUsers by remember { mutableStateOf<List<AdminUserItem>>(emptyList()) }
    var isAdminLoading by remember { mutableStateOf(false) }
    var adminError by remember { mutableStateOf<String?>(null) }
    var adminViewingAddress by remember { mutableStateOf<String?>(null) }
    var adminViewingMails by remember { mutableStateOf<List<EmailMessage>>(emptyList()) }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showMessage("$label copied: $text")
    }

    fun refreshInbox() {
        val box = activeMailbox ?: return
        scope.launch {
            isLoadingMails = true
            api.fetchMails(box.jwt)
                .onSuccess { list ->
                    emails = list
                    secondsUntilRefresh = 10
                }
                .onFailure { err ->
                    val msg = err.message.orEmpty()
                    if (msg.contains("401") || msg.contains("Invalid address credential", ignoreCase = true)) {
                        // Auto-heal: refresh JWT from cloud or remove deleted mailbox
                        val token = cloudUserToken
                        val refreshed = if (token.isNotBlank()) {
                            api.fetchBoundAddresses(token).getOrNull()
                        } else null
                        val updatedBox = refreshed?.firstOrNull { it.address == box.address }
                        if (updatedBox != null) {
                            val newList = refreshed
                            mailboxes = newList
                            storage.saveMailboxes(newList)
                            activeMailbox = updatedBox
                            storage.setActiveAddress(updatedBox.address)
                            api.fetchMails(updatedBox.jwt).onSuccess { emails = it }
                        } else {
                            val cleaned = mailboxes.filterNot { it.address == box.address }
                            mailboxes = cleaned
                            storage.saveMailboxes(cleaned)
                            activeMailbox = cleaned.firstOrNull()
                            storage.setActiveAddress(activeMailbox?.address)
                            emails = emptyList()
                            if (activeMailbox != null) {
                                api.fetchMails(activeMailbox!!.jwt).onSuccess { emails = it }
                            }
                            showMessage("Removed expired/deleted mailbox ${box.address}")
                        }
                    } else {
                        showMessage("Refresh failed: $msg")
                    }
                }
            isLoadingMails = false
        }
    }

    fun refreshSent() {
        val box = activeMailbox ?: return
        scope.launch {
            isLoadingSent = true
            api.fetchSentMails(box.jwt)
                .onSuccess { sentMails = it }
                .onFailure { err -> showMessage("Sent load failed: ${err.message}") }
            isLoadingSent = false
        }
    }

    fun switchToMailbox(account: MailboxAccount) {
        activeMailbox = account
        storage.setActiveAddress(account.address)
        searchQuery = ""
        emails = emptyList()
        sentMails = emptyList()
        currentTab = NavTab.INBOX
        refreshInbox()
        refreshSent()
    }

    fun togglePinMailbox(account: MailboxAccount) {
        val updatedPinned = if (account.address in pinnedAddresses) {
            pinnedAddresses.filterNot { it == account.address }
        } else {
            listOf(account.address) + pinnedAddresses
        }
        pinnedAddresses = updatedPinned
        storage.setPinnedAddresses(updatedPinned)
        val sorted = sortWithPinned(mailboxes, updatedPinned)
        mailboxes = sorted
        storage.saveMailboxes(sorted)
        showMessage(
            if (account.address in updatedPinned) "${account.address} pinned as Primary"
            else "${account.address} unpinned"
        )
    }

    fun movePinnedToTop(account: MailboxAccount) {
        val updatedPinned = listOf(account.address) + pinnedAddresses.filterNot { it == account.address }
        pinnedAddresses = updatedPinned
        storage.setPinnedAddresses(updatedPinned)
        val sorted = sortWithPinned(mailboxes, updatedPinned)
        mailboxes = sorted
        storage.saveMailboxes(sorted)
        showMessage("${account.address} moved to top")
    }

    fun syncCloudAddresses(token: String) {
        if (token.isBlank()) return
        scope.launch {
            isSyncingCloud = true
            val validLocal = mutableListOf<MailboxAccount>()
            for (box in mailboxes) {
                val bindRes = api.bindAddress(box.jwt, token)
                if (bindRes.isSuccess) {
                    validLocal.add(box)
                }
            }
            api.fetchBoundAddresses(token)
                .onSuccess { remoteList ->
                    val merged = sortWithPinned((remoteList + validLocal).distinctBy { it.address })
                    mailboxes = merged
                    storage.saveMailboxes(merged)
                    val curAddr = activeMailbox?.address
                    val refreshedActive = merged.firstOrNull { it.address == curAddr }
                    if (refreshedActive != null) {
                        activeMailbox = refreshedActive
                        storage.setActiveAddress(refreshedActive.address)
                    } else if (merged.isNotEmpty()) {
                        switchToMailbox(merged.first())
                    } else {
                        activeMailbox = null
                        storage.setActiveAddress(null)
                        emails = emptyList()
                    }
                    showMessage("Synced ${merged.size} lifetime mailboxes")
                }
                .onFailure { err ->
                    showMessage("Sync failed: ${err.message}")
                }
            isSyncingCloud = false
        }
    }

    fun createMailbox(prefix: String, domain: String) {
        scope.launch {
            isCreatingMail = true
            api.createAddress(prefix, domain, cloudUserToken.ifBlank { null })
                .onSuccess { created ->
                    val updated = sortWithPinned(listOf(created) + mailboxes.filterNot { it.address == created.address })
                    mailboxes = updated
                    storage.saveMailboxes(updated)
                    switchToMailbox(created)
                    copyToClipboard("Nabiul Mail", created.address)
                }
                .onFailure { err ->
                    showMessage("Create failed: ${err.message}")
                }
            isCreatingMail = false
        }
    }

    fun createNextSequentialMailbox(domain: String) {
        scope.launch {
            isCreatingMail = true
            var idx = storage.getNameSeqIndex()
            var created: MailboxAccount? = null
            var lastError: String? = null
            for (attempt in 0 until 200) {
                val candidate = NameSequenceGenerator.candidateAt(idx)
                val res = api.createAddress(candidate, domain, cloudUserToken.ifBlank { null })
                if (res.isSuccess) {
                    created = res.getOrNull()
                    storage.setNameSeqIndex(idx + 1)
                    break
                } else {
                    val msg = res.exceptionOrNull()?.message.orEmpty()
                    if (msg.contains("already exists", ignoreCase = true)) {
                        idx += 1
                        storage.setNameSeqIndex(idx)
                    } else {
                        lastError = msg
                        break
                    }
                }
            }
            if (created != null) {
                val updated = sortWithPinned(listOf(created) + mailboxes.filterNot { it.address == created.address })
                mailboxes = updated
                storage.saveMailboxes(updated)
                switchToMailbox(created)
                copyToClipboard("Nabiul Mail", created.address)
            } else {
                showMessage("Create failed: ${lastError ?: "No available name found"}")
            }
            isCreatingMail = false
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val targetAddr = photoTargetAddress ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                } ?: return@runCatching
                val scaled = Bitmap.createScaledBitmap(bmp, 128, 128, true)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                storage.setMailboxPhotoBase64(targetAddr, b64)
                photoRefreshTick += 1
                showMessage("Profile photo updated for $targetAddr")
            }.onFailure {
                showMessage("Could not load photo")
            }
        }
    }

    LaunchedEffect(cloudUserToken) {
        NotificationHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        api.fetchSettings().onSuccess { serverSettings = it }
        if (cloudUserToken.isNotBlank()) {
            MailCheckWorker.schedule(context)
            syncCloudAddresses(cloudUserToken)
            if (activeMailbox != null) {
                refreshInbox()
                refreshSent()
            }
        }
    }

    LaunchedEffect(pendingOpenAddress, pendingOpenMailId, mailboxes) {
        val targetAddr = pendingOpenAddress ?: return@LaunchedEffect
        val targetBox = mailboxes.firstOrNull { it.address == targetAddr }
        if (targetBox != null) {
            switchToMailbox(targetBox)
            if (pendingOpenMailId != null) {
                api.fetchMails(targetBox.jwt).onSuccess { list ->
                    emails = list
                    selectedMail = list.firstOrNull { it.id == pendingOpenMailId }
                }
            }
            onConsumedPendingOpen()
        }
    }

    // Check ALL mailboxes periodically for instant stylish notifications
    LaunchedEffect(cloudUserToken, mailboxes.size) {
        while (cloudUserToken.isNotBlank() && mailboxes.isNotEmpty()) {
            for (box in mailboxes) {
                val list = api.fetchMails(box.jwt, limit = 10).getOrNull() ?: continue
                if (list.isEmpty()) continue
                val maxId = list.maxOf { it.id }
                val lastSeen = storage.getLastSeenMailId(box.address)
                if (lastSeen == -1) {
                    storage.setLastSeenMailId(box.address, maxId)
                } else if (maxId > lastSeen) {
                    list.filter { it.id > lastSeen }.sortedBy { it.id }.forEach { newMail ->
                        NotificationHelper.showNewMailNotification(context, box.address, newMail)
                    }
                    storage.setLastSeenMailId(box.address, maxId)
                    if (box.address == activeMailbox?.address) {
                        emails = list
                    }
                }
            }
            delay(15000L)
        }
    }

    LaunchedEffect(autoRefreshEnabled, activeMailbox?.address, currentTab) {
        while (autoRefreshEnabled && activeMailbox != null && currentTab == NavTab.INBOX) {
            delay(1000L)
            if (secondsUntilRefresh <= 1) {
                refreshInbox()
                secondsUntilRefresh = 10
            } else {
                secondsUntilRefresh -= 1
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen || selectedMail != null || selectedSentMail != null || showAboutDeveloper || showComposeScreen) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showComposeScreen -> showComposeScreen = false
            selectedMail != null -> selectedMail = null
            selectedSentMail != null -> selectedSentMail = null
            showAboutDeveloper -> showAboutDeveloper = false
        }
    }

    val avatarPalette = remember {
        listOf(IndigoPrimary, RoseDanger, EmeraldOtp, VioletSecondary, CyanAccent)
    }

    NabiulMailTheme(themeMode = themeMode) {
        if (cloudUserToken.isBlank()) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { pad ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad)
                ) {
                    AuthorizedLoginScreen(
                        isBusy = isSyncingCloud,
                        errorMessage = cloudAuthError,
                        onSignIn = { email, pwd ->
                            scope.launch {
                                isSyncingCloud = true
                                cloudAuthError = null
                                api.loginUser(email, pwd)
                                    .onSuccess { token ->
                                        cloudUserEmail = email.trim()
                                        cloudUserToken = token
                                        storage.saveCloudUser(cloudUserEmail, token)
                                    }
                                    .onFailure { err ->
                                        cloudAuthError = err.message ?: "Access denied"
                                    }
                                isSyncingCloud = false
                            }
                        }
                    )
                }
            }
        } else if (showAboutDeveloper) {
            AboutDeveloperScreen(onBack = { showAboutDeveloper = false })
        } else if (showComposeScreen) {
            val activeAddr = activeMailbox?.address ?: "nabiul.in"
            val senderPhoto = remember(activeAddr, photoRefreshTick) {
                storage.getMailboxPhotoBase64(activeAddr)
            }
            ComposeScreen(
                fromAddress = activeAddr,
                isSending = isSendingMail,
                initialTo = composeInitialTo,
                initialSubject = composeInitialSubject,
                initialBody = composeInitialBody,
                hasProfilePhoto = !senderPhoto.isNullOrBlank(),
                onBack = { showComposeScreen = false },
                onSend = { fromName, toMail, subj, body, attachments ->
                    val box = activeMailbox ?: return@ComposeScreen
                    scope.launch {
                        isSendingMail = true
                        api.sendMail(
                            jwt = box.jwt,
                            fromName = fromName,
                            fromAddress = box.address,
                            toMail = toMail,
                            subject = subj,
                            content = body,
                            attachments = attachments,
                            senderPhotoBase64 = senderPhoto
                        )
                            .onSuccess {
                                showComposeScreen = false
                                showMessage("Email sent to $toMail!")
                                refreshSent()
                            }
                            .onFailure { err ->
                                showMessage("Send failed: ${err.message}")
                            }
                        isSendingMail = false
                    }
                }
            )
        } else if (selectedSentMail != null) {
            SentDetailScreen(
                item = selectedSentMail!!,
                onBack = { selectedSentMail = null },
                onDelete = { item ->
                    val box = activeMailbox ?: return@SentDetailScreen
                    scope.launch {
                        api.deleteSentMail(box.jwt, item.id)
                            .onSuccess {
                                sentMails = sentMails.filterNot { it.id == item.id }
                                showMessage("Deleted sent email")
                            }
                            .onFailure { showMessage("Delete failed: ${it.message}") }
                    }
                }
            )
        } else if (selectedMail != null) {
            MailDetailScreen(
                mail = selectedMail!!,
                onBack = { selectedMail = null },
                onReply = { mail ->
                    val rawSrc = mail.source
                    val emailMatch = Regex("""<([^>]+@[^>]+)>""").find(rawSrc)?.groupValues?.get(1)
                        ?: rawSrc.trim()
                    val cleanSubj = if (mail.subject.startsWith("Re:", ignoreCase = true)) {
                        mail.subject
                    } else {
                        "Re: ${mail.subject}"
                    }
                    composeInitialTo = emailMatch
                    composeInitialSubject = cleanSubj
                    composeInitialBody = "\n\n--- On ${mail.createdAt}, ${mail.source} wrote ---\n${mail.textBody.take(600)}"
                    selectedMail = null
                    showComposeScreen = true
                },
                onCopyOtp = { otp -> copyToClipboard("OTP", otp) },
                onCopyBody = { body -> copyToClipboard("Email text", body) },
                onDelete = { mail ->
                    val box = activeMailbox ?: return@MailDetailScreen
                    scope.launch {
                        api.deleteMail(box.jwt, mail.id)
                            .onSuccess {
                                emails = emails.filterNot { it.id == mail.id }
                                showMessage("Email deleted")
                            }
                            .onFailure { showMessage("Delete failed: ${it.message}") }
                    }
                }
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(310.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxHeight()) {
                            // Colorful Gmail-style Drawer Header
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(DeepMidnight, DeepIndigo, Color(0xFF1E3A8A))
                                        )
                                    )
                                    .padding(horizontal = 20.dp, vertical = 24.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "Nabiul Mail",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = cloudUserEmail.ifBlank { "Authorized Account" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        createNextSequentialMailbox(
                                            serverSettings.defaultDomains.firstOrNull() ?: "nabiul.in"
                                        )
                                    },
                                    enabled = !isCreatingMail,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("1-Click New", maxLines = 1, fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showCustomDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Custom", maxLines = 1)
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = "YOUR @NABIUL.IN MAILBOXES (${mailboxes.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                items(mailboxes, key = { it.address }) { box ->
                                    val isSelected = box.address == activeMailbox?.address
                                    val isPinned = box.address in pinnedAddresses
                                    val avColor = avatarPalette[kotlin.math.abs(box.address.hashCode()) % avatarPalette.size]
                                    val letter = box.address.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

                                    Surface(
                                        shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 12.dp, top = 2.dp, bottom = 2.dp)
                                            .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                                            .clickable {
                                                scope.launch { drawerState.close() }
                                                switchToMailbox(box)
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(avColor)
                                            ) {
                                                Text(
                                                    text = letter,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = box.address,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = if (isSelected || isPinned) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isPinned) {
                                                    Text(
                                                        text = "PRIMARY • PROTECTED",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AmberWarm,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { copyToClipboard("Email", box.address) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()
                            NavigationDrawerItem(
                                label = { Text("About Developer (Nabiul Hasan)") },
                                selected = false,
                                icon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    showAboutDeveloper = true
                                }
                            )
                            NavigationDrawerItem(
                                label = { Text("Sign Out") },
                                selected = false,
                                icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RoseDanger) },
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    storage.clearCloudUser()
                                    cloudUserEmail = ""
                                    cloudUserToken = ""
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        // Gmail-style Clean Search Bar with 3-Line Menu & Account Avatar
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = "Open Menu",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = activeMailbox?.address?.let { "Search in $it" }
                                                ?: "Search in Nabiul Mail",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(IndigoPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear Search")
                                    }
                                } else if (activeMailbox != null) {
                                    val avColor = avatarPalette[kotlin.math.abs(activeMailbox!!.address.hashCode()) % avatarPalette.size]
                                    val letter = activeMailbox!!.address.firstOrNull()?.uppercaseChar()?.toString() ?: "N"
                                    Surface(
                                        onClick = { showSwitcherSheet = true },
                                        shape = CircleShape,
                                        color = avColor,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        if (activeMailbox != null && (currentTab == NavTab.INBOX || currentTab == NavTab.SENT)) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    composeInitialTo = ""
                                    composeInitialSubject = ""
                                    composeInitialBody = ""
                                    showComposeScreen = true
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                icon = { Icon(Icons.Rounded.Edit, contentDescription = "Compose") },
                                text = { Text("Compose", fontWeight = FontWeight.Bold) }
                            )
                        }
                    },
                    bottomBar = {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = {
                                        currentTab = tab
                                        if (tab == NavTab.SENT) refreshSent()
                                    },
                                    icon = {
                                        if (tab == NavTab.INBOX && emails.isNotEmpty()) {
                                            BadgedBox(badge = { Badge { Text("${emails.size}") } }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        when (currentTab) {
                            NavTab.INBOX -> InboxScreen(
                                activeMailbox = activeMailbox,
                                savedCount = mailboxes.size,
                                emails = emails,
                                searchQuery = searchQuery,
                                isLoading = isLoadingMails,
                                isCreating = isCreatingMail,
                                autoRefreshEnabled = autoRefreshEnabled,
                                secondsUntilRefresh = secondsUntilRefresh,
                                onRefresh = { refreshInbox() },
                                onCopyAddress = { addr -> copyToClipboard("Email", addr) },
                                onCopyOtp = { otp -> copyToClipboard("OTP", otp) },
                                onQuickCreateRandom = {
                                    createNextSequentialMailbox(serverSettings.defaultDomains.firstOrNull() ?: "nabiul.in")
                                },
                                onOpenCustomCreate = { showCustomDialog = true },
                                onOpenSwitcher = { showSwitcherSheet = true },
                                onOpenMail = { mail -> selectedMail = mail },
                                onDeleteMail = { mail ->
                                    val box = activeMailbox ?: return@InboxScreen
                                    scope.launch {
                                        api.deleteMail(box.jwt, mail.id)
                                            .onSuccess {
                                                emails = emails.filterNot { it.id == mail.id }
                                                showMessage("Email deleted")
                                            }
                                            .onFailure { showMessage("Delete failed: ${it.message}") }
                                    }
                                }
                            )

                            NavTab.SENT -> SentScreen(
                                activeAddress = activeMailbox?.address,
                                sentMails = sentMails,
                                searchQuery = searchQuery,
                                isLoading = isLoadingSent,
                                onRefresh = { refreshSent() },
                                onOpenSentMail = { item -> selectedSentMail = item },
                                onDeleteSent = { item ->
                                    val box = activeMailbox ?: return@SentScreen
                                    scope.launch {
                                        api.deleteSentMail(box.jwt, item.id)
                                            .onSuccess {
                                                sentMails = sentMails.filterNot { it.id == item.id }
                                                showMessage("Deleted sent email")
                                            }
                                            .onFailure { showMessage("Delete failed: ${it.message}") }
                                    }
                                },
                                onClearAllSent = {
                                    val box = activeMailbox ?: return@SentScreen
                                    scope.launch {
                                        sentMails.forEach { item ->
                                            api.deleteSentMail(box.jwt, item.id)
                                        }
                                        sentMails = emptyList()
                                        showMessage("Cleared all sent emails")
                                    }
                                }
                            )

                            NavTab.MAILBOXES -> MailboxesScreen(
                                mailboxes = mailboxes,
                                activeAddress = activeMailbox?.address,
                                pinnedAddresses = pinnedAddresses,
                                cloudUserEmail = cloudUserEmail,
                                isCreating = isCreatingMail,
                                isSyncing = isSyncingCloud,
                                onQuickCreateRandom = {
                                    createNextSequentialMailbox(serverSettings.defaultDomains.firstOrNull() ?: "nabiul.in")
                                },
                                onOpenCustomCreate = { showCustomDialog = true },
                                onOpenCloudSync = {
                                    cloudAuthError = null
                                    showCloudSyncDialog = true
                                },
                                onSyncNow = { syncCloudAddresses(cloudUserToken) },
                                onSignOutCloud = {
                                    storage.clearCloudUser()
                                    cloudUserEmail = ""
                                    cloudUserToken = ""
                                    showMessage("Signed out")
                                },
                                onSelectMailbox = { account -> switchToMailbox(account) },
                                onTogglePin = { account -> togglePinMailbox(account) },
                                onMoveToTop = { account -> movePinnedToTop(account) },
                                onCopyText = { label, text -> copyToClipboard(label, text) },
                                onPickPhoto = { account ->
                                    photoTargetAddress = account.address
                                    photoPicker.launch("image/*")
                                },
                                onDeleteMailbox = { account ->
                                    if (account.address in pinnedAddresses) {
                                        showMessage("Primary email is protected! Unpin first to delete.")
                                        return@MailboxesScreen
                                    }
                                    scope.launch {
                                        api.deleteAddress(account.jwt)
                                        val updated = mailboxes.filterNot { it.address == account.address }
                                        mailboxes = updated
                                        storage.saveMailboxes(updated)
                                        if (activeMailbox?.address == account.address) {
                                            activeMailbox = updated.firstOrNull()
                                            storage.setActiveAddress(activeMailbox?.address)
                                            emails = emptyList()
                                            if (activeMailbox != null) refreshInbox()
                                        }
                                        showMessage("Removed ${account.address}")
                                    }
                                },
                                photoForAddress = { addr ->
                                    photoRefreshTick
                                    storage.getMailboxPhotoBase64(addr)
                                }
                            )

                            NavTab.ADMIN -> if (!isAdminSettingsUnlocked) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    SectionLockGate(
                                        sectionName = "Admin Mode",
                                        expectedPassword = "9734322338",
                                        onUnlocked = { isAdminSettingsUnlocked = true }
                                    )
                                }
                            } else AdminScreen(
                                savedAdminPassword = adminPassword,
                                totalCount = adminTotalCount,
                                addresses = adminAddresses,
                                users = adminUsers,
                                isLoading = isAdminLoading,
                                errorMessage = adminError,
                                onLoadAdmin = { pwd ->
                                    adminPassword = pwd
                                    storage.setAdminPassword(pwd)
                                    scope.launch {
                                        isAdminLoading = true
                                        adminError = null
                                        api.fetchAdminAddresses(pwd)
                                            .onSuccess { (count, list) ->
                                                adminTotalCount = count
                                                adminAddresses = list
                                                if (cloudUserEmail.isNotBlank() && cloudUserToken.isNotBlank()) {
                                                    val existingNames = mailboxes.map { it.address }.toSet()
                                                    val unbound = list.filter { it.name !in existingNames }
                                                    if (unbound.isNotEmpty()) {
                                                        unbound.forEach { item ->
                                                            api.adminBindAddress(pwd, cloudUserEmail, item.id)
                                                        }
                                                        syncCloudAddresses(cloudUserToken)
                                                    }
                                                }
                                            }
                                            .onFailure { err ->
                                                adminError = err.message ?: "Failed to authenticate"
                                            }
                                        api.fetchAdminUsers(pwd)
                                            .onSuccess { uList -> adminUsers = uList }
                                        isAdminLoading = false
                                    }
                                },
                                onCreateUser = { pwd, userEmail, userPass ->
                                    scope.launch {
                                        isAdminLoading = true
                                        api.adminCreateUser(pwd, userEmail, userPass)
                                            .onSuccess {
                                                showMessage("Access granted to $userEmail")
                                                api.fetchAdminUsers(pwd).onSuccess { adminUsers = it }
                                            }
                                            .onFailure { err -> showMessage("Failed: ${err.message}") }
                                        isAdminLoading = false
                                    }
                                },
                                onDeleteUser = { pwd, userId ->
                                    scope.launch {
                                        api.adminDeleteUser(pwd, userId)
                                            .onSuccess {
                                                adminUsers = adminUsers.filterNot { it.id == userId }
                                                showMessage("Access revoked for user #$userId")
                                            }
                                            .onFailure { showMessage("Failed: ${it.message}") }
                                    }
                                },
                                onOpenAdminInbox = { pwd, addr ->
                                    scope.launch {
                                        isAdminLoading = true
                                        api.fetchAdminMails(pwd, addr)
                                            .onSuccess { list ->
                                                adminViewingAddress = addr
                                                adminViewingMails = list
                                            }
                                            .onFailure { err -> showMessage("Failed: ${err.message}") }
                                        isAdminLoading = false
                                    }
                                },
                                onDeleteAddress = { pwd, id ->
                                    scope.launch {
                                        api.adminDeleteAddress(pwd, id)
                                            .onSuccess {
                                                adminAddresses = adminAddresses.filterNot { it.id == id }
                                                adminTotalCount = (adminTotalCount - 1).coerceAtLeast(0)
                                                showMessage("Deleted address #$id")
                                            }
                                            .onFailure { showMessage("Delete failed: ${it.message}") }
                                    }
                                }
                            )

                            NavTab.SETTINGS -> if (!isAdminSettingsUnlocked) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    SectionLockGate(
                                        sectionName = "Settings",
                                        expectedPassword = "9734322338",
                                        onUnlocked = { isAdminSettingsUnlocked = true }
                                    )
                                }
                            } else SettingsScreen(
                                apiBaseUrl = apiBaseUrl,
                                autoRefreshEnabled = autoRefreshEnabled,
                                themeMode = themeMode,
                                serverSettings = serverSettings,
                                onSaveApiUrl = { newUrl ->
                                    val cleaned = newUrl.trim().trimEnd('/')
                                    apiBaseUrl = cleaned
                                    storage.setApiBaseUrl(cleaned)
                                    showMessage("API URL updated")
                                    scope.launch { api.fetchSettings().onSuccess { serverSettings = it } }
                                },
                                onToggleAutoRefresh = { enabled ->
                                    autoRefreshEnabled = enabled
                                    storage.setAutoRefreshEnabled(enabled)
                                },
                                onChangeTheme = { mode ->
                                    themeMode = mode
                                    storage.setThemeMode(mode)
                                },
                                onOpenAboutDeveloper = { showAboutDeveloper = true }
                            )
                        }
                    }
                }
            }
        }

        if (showCustomDialog) {
            CreateCustomEmailDialog(
                domains = serverSettings.domains,
                onDismiss = { showCustomDialog = false },
                onCreate = { prefix, domain ->
                    showCustomDialog = false
                    createMailbox(prefix, domain)
                }
            )
        }

        if (showSwitcherSheet) {
            MailboxSwitcherSheet(
                mailboxes = mailboxes,
                activeAddress = activeMailbox?.address,
                onSelect = { account -> switchToMailbox(account) },
                onCopy = { addr -> copyToClipboard("Email", addr) },
                onDismiss = { showSwitcherSheet = false }
            )
        }

        if (showCloudSyncDialog) {
            CloudSyncDialog(
                isBusy = isSyncingCloud,
                errorMessage = cloudAuthError,
                onDismiss = { showCloudSyncDialog = false },
                onLogin = { email, pwd ->
                    scope.launch {
                        isSyncingCloud = true
                        cloudAuthError = null
                        api.loginUser(email, pwd)
                            .onSuccess { token ->
                                cloudUserEmail = email.trim()
                                cloudUserToken = token
                                storage.saveCloudUser(cloudUserEmail, token)
                                showCloudSyncDialog = false
                                syncCloudAddresses(token)
                            }
                            .onFailure { err ->
                                cloudAuthError = err.message ?: "Login failed"
                            }
                        isSyncingCloud = false
                    }
                },
                onRegister = { _, _ -> }
            )
        }

        if (adminViewingAddress != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { adminViewingAddress = null },
                title = {
                    Text(
                        text = adminViewingAddress ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    if (adminViewingMails.isEmpty()) {
                        Text("No emails in this inbox yet.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(adminViewingMails.size) { idx ->
                                val m = adminViewingMails[idx]
                                androidx.compose.material3.Card(
                                    onClick = {
                                        adminViewingAddress = null
                                        selectedMail = m
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(m.subject, fontWeight = FontWeight.Bold)
                                        Text("From: ${m.source}", style = MaterialTheme.typography.bodySmall)
                                        if (m.otpCodes.isNotEmpty()) {
                                            OtpPillButton(
                                                otpCode = m.otpCodes.first(),
                                                onCopyOtp = { otp -> copyToClipboard("OTP", otp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { adminViewingAddress = null }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
