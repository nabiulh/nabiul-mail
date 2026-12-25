package `in`.nabiul.mail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.nabiul.mail.data.MailboxStorage
import `in`.nabiul.mail.data.NabiulMailApi
import `in`.nabiul.mail.model.AdminAddressItem
import `in`.nabiul.mail.model.AdminUserItem
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.model.MailboxAccount
import `in`.nabiul.mail.model.NameSequenceGenerator
import `in`.nabiul.mail.model.ServerSettings
import `in`.nabiul.mail.ui.components.AuthorizedLoginScreen
import `in`.nabiul.mail.ui.components.CloudSyncDialog
import `in`.nabiul.mail.ui.components.CreateCustomEmailDialog
import `in`.nabiul.mail.ui.components.MailboxSwitcherSheet
import `in`.nabiul.mail.ui.components.OtpPillButton
import `in`.nabiul.mail.ui.screens.AboutDeveloperScreen
import `in`.nabiul.mail.ui.screens.AdminScreen
import `in`.nabiul.mail.ui.screens.InboxScreen
import `in`.nabiul.mail.ui.screens.MailDetailScreen
import `in`.nabiul.mail.ui.screens.MailboxesScreen
import `in`.nabiul.mail.ui.screens.SettingsScreen
import `in`.nabiul.mail.ui.theme.NabiulMailTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NabiulMailApp()
        }
    }
}

private enum class NavTab(val label: String, val icon: ImageVector) {
    INBOX("Inbox", Icons.Rounded.Inbox),
    MAILBOXES("Mailboxes", Icons.Rounded.AlternateEmail),
    ADMIN("Admin", Icons.Rounded.AdminPanelSettings),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NabiulMailApp() {
    val context = LocalContext.current
    val storage = remember { MailboxStorage(context) }
    var apiBaseUrl by remember { mutableStateOf(storage.getApiBaseUrl()) }
    val api = remember { NabiulMailApi { apiBaseUrl } }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var themeMode by remember { mutableStateOf(storage.getThemeMode()) }
    var autoRefreshEnabled by remember { mutableStateOf(storage.isAutoRefreshEnabled()) }
    var serverSettings by remember { mutableStateOf(ServerSettings()) }

    var mailboxes by remember { mutableStateOf(storage.getMailboxes()) }
    var activeMailbox by remember {
        mutableStateOf(
            storage.getActiveAddress()?.let { addr ->
                storage.getMailboxes().firstOrNull { it.address == addr }
            } ?: storage.getMailboxes().firstOrNull()
        )
    }

    var emails by remember { mutableStateOf<List<EmailMessage>>(emptyList()) }
    var isLoadingMails by remember { mutableStateOf(false) }
    var isCreatingMail by remember { mutableStateOf(false) }
    var secondsUntilRefresh by remember { mutableIntStateOf(10) }

    var currentTab by remember { mutableStateOf(NavTab.INBOX) }
    var selectedMail by remember { mutableStateOf<EmailMessage?>(null) }
    var showAboutDeveloper by remember { mutableStateOf(false) }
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
                    showMessage("Refresh failed: ${err.message}")
                }
            isLoadingMails = false
        }
    }

    fun syncCloudAddresses(token: String) {
        if (token.isBlank()) return
        scope.launch {
            isSyncingCloud = true
            // Bind any local-only mailboxes first so nothing is lost
            mailboxes.forEach { box ->
                api.bindAddress(box.jwt, token)
            }
            api.fetchBoundAddresses(token)
                .onSuccess { remoteList ->
                    val merged = (remoteList + mailboxes)
                        .distinctBy { it.address }
                    mailboxes = merged
                    storage.saveMailboxes(merged)
                    if (activeMailbox == null && merged.isNotEmpty()) {
                        activeMailbox = merged.first()
                        storage.setActiveAddress(activeMailbox?.address)
                        refreshInbox()
                    }
                    showMessage("Cloud synced: ${merged.size} addresses")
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
                    val updated = listOf(created) + mailboxes.filterNot { it.address == created.address }
                    mailboxes = updated
                    storage.saveMailboxes(updated)
                    activeMailbox = created
                    storage.setActiveAddress(created.address)
                    emails = emptyList()
                    copyToClipboard("Nabiul Mail", created.address)
                    refreshInbox()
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
                val updated = listOf(created) + mailboxes.filterNot { it.address == created.address }
                mailboxes = updated
                storage.saveMailboxes(updated)
                activeMailbox = created
                storage.setActiveAddress(created.address)
                emails = emptyList()
                copyToClipboard("Nabiul Mail", created.address)
                refreshInbox()
            } else {
                showMessage("Create failed: ${lastError ?: "No available name found"}")
            }
            isCreatingMail = false
        }
    }

    // Initial load
    LaunchedEffect(cloudUserToken) {
        api.fetchSettings().onSuccess { serverSettings = it }
        if (cloudUserToken.isNotBlank()) {
            syncCloudAddresses(cloudUserToken)
            if (activeMailbox != null) {
                refreshInbox()
            }
        }
    }

    // Auto-refresh timer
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

    BackHandler(enabled = selectedMail != null || showAboutDeveloper) {
        if (selectedMail != null) selectedMail = null
        else if (showAboutDeveloper) showAboutDeveloper = false
    }

    NabiulMailTheme(themeMode = themeMode) {
        if (cloudUserToken.isBlank()) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { pad ->
                Box(
                    contentAlignment = androidx.compose.ui.Alignment.Center,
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
        } else if (selectedMail != null) {
            MailDetailScreen(
                mail = selectedMail!!,
                onBack = { selectedMail = null },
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
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Nabiul Mail",
                                fontWeight = FontWeight.ExtraBold
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    NavigationBar {
                        NavTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    if (tab == NavTab.INBOX && emails.isNotEmpty()) {
                                        BadgedBox(badge = { Badge { Text("${emails.size}") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label, fontWeight = FontWeight.SemiBold) }
                            )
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

                        NavTab.MAILBOXES -> MailboxesScreen(
                            mailboxes = mailboxes,
                            activeAddress = activeMailbox?.address,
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
                                showMessage("Signed out of Cloud Backup")
                            },
                            onSelectMailbox = { account ->
                                activeMailbox = account
                                storage.setActiveAddress(account.address)
                                currentTab = NavTab.INBOX
                                refreshInbox()
                            },
                            onCopyText = { label, text -> copyToClipboard(label, text) },
                            onDeleteMailbox = { account ->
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
                            }
                        )

                        NavTab.ADMIN -> AdminScreen(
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
                                        .onFailure { err ->
                                            showMessage("Failed: ${err.message}")
                                        }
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
                                        .onFailure { err ->
                                            showMessage("Failed to load inbox: ${err.message}")
                                        }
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

                        NavTab.SETTINGS -> SettingsScreen(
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
                onSelect = { account ->
                    activeMailbox = account
                    storage.setActiveAddress(account.address)
                    refreshInbox()
                },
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
                onRegister = { email, pwd ->
                    scope.launch {
                        isSyncingCloud = true
                        cloudAuthError = null
                        api.registerUser(email, pwd)
                            .onSuccess {
                                api.loginUser(email, pwd)
                                    .onSuccess { token ->
                                        cloudUserEmail = email.trim()
                                        cloudUserToken = token
                                        storage.saveCloudUser(cloudUserEmail, token)
                                        showCloudSyncDialog = false
                                        syncCloudAddresses(token)
                                    }
                                    .onFailure { err ->
                                        cloudAuthError = err.message ?: "Login after register failed"
                                    }
                            }
                            .onFailure { err ->
                                cloudAuthError = err.message ?: "Registration failed"
                            }
                        isSyncingCloud = false
                    }
                }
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
                        androidx.compose.foundation.lazy.LazyColumn(
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            items(adminViewingMails.size) { idx ->
                                val m = adminViewingMails[idx]
                                androidx.compose.material3.Card(
                                    onClick = {
                                        adminViewingAddress = null
                                        selectedMail = m
                                    }
                                ) {
                                    androidx.compose.foundation.layout.Column(
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(m.subject, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "From: ${m.source}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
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
                    androidx.compose.material3.TextButton(
                        onClick = { adminViewingAddress = null }
                    ) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
