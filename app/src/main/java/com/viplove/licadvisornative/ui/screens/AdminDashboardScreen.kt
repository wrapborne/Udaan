
package com.viplove.licadvisornative.ui.screens

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.BorderStroke
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.viplove.licadvisornative.model.ClientDataSheet
import com.viplove.licadvisornative.model.Policy // <-- Uses the main Policy model
import com.viplove.licadvisornative.model.User
import com.viplove.licadvisornative.ui.components.AppScaffold
import com.viplove.licadvisornative.ui.components.AppSearchBar
import com.viplove.licadvisornative.ui.components.EmptyState
import com.viplove.licadvisornative.ui.components.ExpandableGroupCard
import com.viplove.licadvisornative.ui.components.OutlinedDateButton
import com.viplove.licadvisornative.ui.components.PillChip
import com.viplove.licadvisornative.ui.components.SectionCard
import com.viplove.licadvisornative.ui.components.StatTile
import com.viplove.licadvisornative.ui.components.UploadAction
import com.viplove.licadvisornative.ui.components.UploadButtonRow
import com.viplove.licadvisornative.ui.theme.BrandDanger
import com.viplove.licadvisornative.ui.theme.BrandGold
import com.viplove.licadvisornative.ui.theme.BrandSuccess
import com.viplove.licadvisornative.ui.theme.Dimens
import com.viplove.licadvisornative.ui.viewmodel.AdminViewModel
import com.viplove.licadvisornative.util.AdvisorPolicyPdfSharer
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    navController: NavController,
    adminViewModel: AdminViewModel = viewModel()
) {
    var selectedTabIndex by remember { mutableStateOf(0) }
    var showProfileDialog by remember { mutableStateOf(false) }
    val tabs = listOf(
        "Proposals",
        "ULIP",
        "Data Analysis",
        "Premium Summaries",
        "Performance",
        "Advisor Management",
        "Leads",
        "Analytics",
        "Checker",
        "Forms",
        "Circulars",
        "Graphics"
    )
    val context = LocalContext.current
    val currentAdmin by adminViewModel.currentAdminState.collectAsState()
    val isOnline by remember {
        com.viplove.licadvisornative.util.NetworkMonitor.observeConnectivity(context)
    }.collectAsState(initial = true)

    AppScaffold(
        title = "LIC Udaan · DO",
        actions = {
            IconButton(onClick = { adminViewModel.refreshData() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh data", tint = Color.White)
            }
            IconButton(onClick = { showProfileDialog = true }) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "My profile", tint = Color.White)
            }
            IconButton(onClick = {
                adminViewModel.logout()
                restartAppAfterLogout(context)
            }) {
                Icon(Icons.Filled.Logout, contentDescription = "Logout", tint = Color.White)
            }
        },
        offlineBanner = { OfflineBanner(isOnline = isOnline) }
    ) {
        Column {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Dimens.ScreenHPadding, vertical = Dimens.GutterSm),
                horizontalArrangement = Arrangement.spacedBy(Dimens.GutterSm)
            ) {
                itemsIndexed(tabs) { index, title ->
                    PillChip(
                        label = title,
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index }
                    )
                }
            }
            when (selectedTabIndex) {
                0 -> ProposalsTab(adminViewModel)
                1 -> {
                    val proposalsState by adminViewModel.proposalsUiState.collectAsState()
                    val proposalsUiState = proposalsState as? AdminViewModel.ProposalsUiState
                    val ulipPolicies = proposalsUiState?.filteredPolicies?.filter { it.isUlip } ?: emptyList()
                    UlipScreen(policies = ulipPolicies)
                }
                2 -> AdminDateAnalysisTab(adminViewModel)
                3 -> PremiumSummaryTab(adminViewModel)
                4 -> {
                    val proposalsState by adminViewModel.proposalsUiState.collectAsState()
                    val policies = (proposalsState as? AdminViewModel.ProposalsUiState)?.allPolicies ?: emptyList()
                    AgentPerformanceTab(policies = policies)
                }
                5 -> AdvisorManagementTab(adminViewModel)
                6 -> LeadsTab(navController, adminViewModel)
                7 -> AnalyticsTab(adminViewModel)
                8 -> NonMedicalCheckerScreen()
                9 -> {
                    val currentUser by adminViewModel.currentAdminState.collectAsState()
                    FormsScreen(
                        userRole = "admin",
                        userEmail = currentUser?.email ?: "",
                        userName = currentUser?.name ?: ""
                    )
                }
                10 -> {
                    val currentUser by adminViewModel.currentAdminState.collectAsState()
                    CircularsScreen(
                        userRole = "admin",
                        userEmail = currentUser?.email ?: "",
                        userName = currentUser?.name ?: ""
                    )
                }
                11 -> GraphicsSelectionScreen(navController = navController)
            }
        }
    }

    if (showProfileDialog) {
        var isEditingProfile by remember(showProfileDialog, currentAdmin?.uid) { mutableStateOf(false) }
        var profileName by remember(showProfileDialog, currentAdmin?.uid) { mutableStateOf(currentAdmin?.name.orEmpty()) }
        var profilePhone by remember(showProfileDialog, currentAdmin?.uid) { mutableStateOf(currentAdmin?.phone.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("My Profile") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentAdmin?.let { user ->
                        if (isEditingProfile) {
                            OutlinedTextField(
                                value = profileName,
                                onValueChange = { profileName = it },
                                label = { Text("Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = profilePhone,
                                onValueChange = { profilePhone = it },
                                label = { Text("Phone number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                            ) {
                                TextButton(onClick = {
                                    profileName = user.name
                                    profilePhone = user.phone
                                    isEditingProfile = false
                                }) {
                                    Text("Cancel")
                                }
                                Button(onClick = {
                                    adminViewModel.updateProfileDetails(profileName.trim(), profilePhone.trim())
                                    isEditingProfile = false
                                }) {
                                    Text("Save")
                                }
                            }
                        } else {
                            InfoRow(label = "Name", value = user.name.ifBlank { "Not set" })
                            InfoRow(label = "Phone", value = user.phone.ifBlank { "Not set" })
                            OutlinedButton(
                                onClick = { isEditingProfile = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                                Spacer(Modifier.padding(horizontal = 4.dp))
                                Text("Edit name & phone")
                            }
                        }
                        InfoRow(label = "Email", value = user.email)
                        InfoRow(label = "DO Code", value = user.doCode)
                    }
                    GmailImportProfileSection()
                    ManualPdfImportFallbackSection(onImportApplied = adminViewModel::refreshData)
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadsTab(navController: NavController, adminViewModel: AdminViewModel) {
    val leadSearchQuery by adminViewModel.leadSearchQuery.collectAsState()
    val leadsState by adminViewModel.leadsUiState.collectAsState()
    val agentState by adminViewModel.agentListState.collectAsState()
    val proposalsState by adminViewModel.proposalsUiState.collectAsState()
    val context = LocalContext.current
    var showDownloadDialog by remember { mutableStateOf<ClientDataSheet?>(null) }
    var showArchiveDialog by remember { mutableStateOf<ClientDataSheet?>(null) }
    var showRestoreDialog by remember { mutableStateOf<ClientDataSheet?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    // --- ADDED: Focus Manager ---
    val focusManager = LocalFocusManager.current

    when (val state = leadsState) {
        is AdminViewModel.LeadsUiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is AdminViewModel.LeadsUiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.message)
            }
        }
        is AdminViewModel.LeadsUiState.Success -> {
            val agentInfoMap = (agentState as? AdminViewModel.AgentListUiState.Success)
                ?.agents?.associateBy { it.uid } ?: emptyMap()
            val agentCodeToNameMap = remember(proposalsState) {
                (proposalsState as? AdminViewModel.ProposalsUiState)?.allPolicies
                    ?.filter { it.agentName.isNotBlank() }
                    ?.associateBy({ it.agentCode }, { it.agentName }) ?: emptyMap()
            }
            val leadsToDisplay = remember(state.leads, showArchived, leadSearchQuery) {
                state.leads
                    .filter { it.isArchived == showArchived }
                    .filter { lead ->
                        if (leadSearchQuery.isBlank()) {
                            true
                        } else {
                            val agent = agentInfoMap[lead.createdByAdvisorId]
                            val agentCode = agent?.agencyCode ?: ""
                            val leadName = lead.proposerDetails.name
                            leadName.contains(leadSearchQuery, ignoreCase = true) ||
                                    agentCode.contains(leadSearchQuery, ignoreCase = true)
                        }
                    }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                AppSearchBar(
                    value = leadSearchQuery,
                    onValueChange = { adminViewModel.onLeadSearchQueryChanged(it) },
                    placeholder = "Search by lead name or advisor code",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.ScreenHPadding, vertical = Dimens.GutterSm)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenHPadding, vertical = Dimens.GutterSm),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.GutterSm)
                ) {
                    PillChip(
                        label = "Active Leads",
                        selected = !showArchived,
                        onClick = { showArchived = false }
                    )
                    PillChip(
                        label = "Archived Leads",
                        selected = showArchived,
                        onClick = { showArchived = true }
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Dimens.ScreenHPadding, end = Dimens.ScreenHPadding, bottom = Dimens.GutterLg),
                    verticalArrangement = Arrangement.spacedBy(Dimens.GutterMd)
                ) {
                    if (leadsToDisplay.isEmpty()) {
                        item {
                            EmptyState(
                                icon = if (showArchived) Icons.Default.Archive else Icons.Default.List,
                                title = if (showArchived) "No archived leads found" else "No active leads found",
                                message = "Leads matching the current filters will appear here."
                            )
                        }
                    } else {
                        items(leadsToDisplay) { lead ->
                            val agent = agentInfoMap[lead.createdByAdvisorId]
                            val agentName = agent?.let { user ->
                                agentCodeToNameMap[user.agencyCode] ?: user.email
                            } ?: "Unknown Agent"

                            LeadCard(
                                lead = lead,
                                agentName = agentName,
                                agentCode = agent?.agencyCode ?: "",
                                isArchived = lead.isArchived,
                                onViewClick = { navController.navigate("review_screen/${lead.id}") },
                                onDownloadClick = { showDownloadDialog = lead },
                                onArchiveActionClick = {
                                    if (lead.isArchived) {
                                        showRestoreDialog = lead
                                    } else {
                                        showArchiveDialog = lead
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- ADDED: Dialog handling logic ---
    showDownloadDialog?.let { formToDownload ->
        DownloadOptionsDialog(
            formName = formToDownload.proposerDetails.name,
            onDismiss = { showDownloadDialog = null },
            onDownloadCombined = {
                adminViewModel.downloadLeadAsCombinedPdf(formToDownload, context)
                showDownloadDialog = null
            },
            onDownloadSeparate = {
                adminViewModel.downloadLeadAsSeparatePdfs(formToDownload, context)
                showDownloadDialog = null
            }
        )
    }

    showArchiveDialog?.let { formToArchive ->
        AlertDialog(
            onDismissRequest = { showArchiveDialog = null },
            title = { Text("Archive Form?") },
            text = { Text("Are you sure you want to archive this form?") },
            confirmButton = {
                Button(onClick = {
                    adminViewModel.archiveForm(formToArchive.id)
                    showArchiveDialog = null
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveDialog = null }) { Text("Cancel") }
            }
        )
    }

    showRestoreDialog?.let { formToRestore ->
        AlertDialog(
            onDismissRequest = { showRestoreDialog = null },
            title = { Text("Restore Form?") },
            text = { Text("Are you sure you want to restore this form?") },
            confirmButton = {
                Button(onClick = {
                    adminViewModel.unarchiveForm(formToRestore.id)
                    showRestoreDialog = null
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = null }) { Text("Cancel") }
            }
        )
    }
}
@Composable
fun LeadCard(
    lead: ClientDataSheet,
    agentName: String,
    agentCode: String,
    isArchived: Boolean,
    onViewClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onArchiveActionClick: () -> Unit
) {
    SectionCard(
        modifier = Modifier.clickable(onClick = onViewClick)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        lead.proposerDetails.name.ifEmpty { "New Lead" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "From: $agentName (${agentCode.ifEmpty { "No code" }})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isArchived) MaterialTheme.colorScheme.surfaceVariant else BrandSuccess.copy(alpha = 0.14f),
                    contentColor = if (isArchived) MaterialTheme.colorScheme.onSurfaceVariant else BrandSuccess
                ) {
                    Text(
                        if (isArchived) "Archived" else "Active",
                        modifier = Modifier.padding(horizontal = Dimens.GutterSm, vertical = Dimens.GutterXs),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            val date = lead.lastUpdated?.let { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(it) } ?: "Not yet saved"
            Text("Last updated: $date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onViewClick) {
                    Icon(Icons.Default.Visibility, contentDescription = "View")
                }
                IconButton(onClick = onDownloadClick) {
                    Icon(Icons.Default.Download, contentDescription = "Download")
                }
                IconButton(onClick = onArchiveActionClick) {
                    if (isArchived) {
                        Icon(Icons.Default.Unarchive, contentDescription = "Unarchive")
                    } else {
                        Icon(Icons.Default.Archive, contentDescription = "Archive")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProposalsTab(adminViewModel: AdminViewModel) {
    val proposalsState by adminViewModel.proposalsUiState.collectAsState()
    val proposalsUiState = proposalsState as? AdminViewModel.ProposalsUiState

    val agentState by adminViewModel.agentListState.collectAsState()
    val showDatePicker = remember { mutableStateOf(false) }
    val context = LocalContext.current

    // --- ADDED: Focus Manager ---
    val focusManager = LocalFocusManager.current

    // --- THIS IS THE FIX: Show a Toast message on error ---
    LaunchedEffect(proposalsUiState?.error) {
        proposalsUiState?.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            // Optionally reset the error in the viewmodel
        }
    }

    val proposalFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            uri?.let { adminViewModel.processAndUploadFile(it, context.contentResolver) }
        }
    )
    val premiumFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            uri?.let { adminViewModel.processPremiumSummary(it, context.contentResolver) }
        }
    )

    if (proposalsUiState != null && proposalsUiState.duplicatePolicies != null && proposalsUiState.pendingUpload != null) {
        val duplicateCount = proposalsUiState.duplicatePolicies!!.size
        AlertDialog(
            onDismissRequest = { adminViewModel.cancelPolicyUpload() },
            title = { Text("Duplicates Found") },
            text = { Text("The file contains $duplicateCount polic(ies) that already exist in the database. How would you like to proceed?") },
            confirmButton = {
                Button(onClick = { adminViewModel.confirmPolicyUpload(overwrite = true) }) {
                    Text("Overwrite All")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { adminViewModel.cancelPolicyUpload() }) { Text("Cancel") }
                    TextButton(onClick = { adminViewModel.confirmPolicyUpload(overwrite = false) }) { Text("Skip Duplicates") }
                }
            }
        )
    }

    val agentCodeToEmailMap = (agentState as? AdminViewModel.AgentListUiState.Success)
        ?.agents?.associate { it.agencyCode to it.email } ?: emptyMap()
    val agentCodeToUserMap = (agentState as? AdminViewModel.AgentListUiState.Success)
        ?.agents?.associateBy { it.agencyCode } ?: emptyMap()

    val policiesByAgent = remember(proposalsUiState?.filteredPolicies, proposalsUiState?.proposalSortOption, proposalsUiState?.proposalSortOrder) {
        if (proposalsUiState == null) return@remember emptyList()
        val grouped = proposalsUiState.filteredPolicies.groupBy { it.agentCode to it.agentName }
        when (proposalsUiState.proposalSortOption) {
            AdminViewModel.ProposalSortOption.CODE -> {
                if (proposalsUiState.proposalSortOrder == AdminViewModel.SortOrder.ASC) {
                    grouped.toList().sortedBy { (agentIdentifier, _) -> agentIdentifier.first }
                } else {
                    grouped.toList().sortedByDescending { (agentIdentifier, _) -> agentIdentifier.first }
                }
            }
            AdminViewModel.ProposalSortOption.POLICY_COUNT -> {
                if (proposalsUiState.proposalSortOrder == AdminViewModel.SortOrder.ASC) {
                    grouped.toList().sortedBy { (_, policies) -> policies.size }
                } else {
                    grouped.toList().sortedByDescending { (_, policies) -> policies.size }
                }
            }
        }
    }

    var expandedAgentCodes by remember { mutableStateOf(setOf<String>()) }
    
    // Pull-to-refresh state
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            coroutineScope.launch {
                adminViewModel.refreshData()
                kotlinx.coroutines.delay(1000)
                isRefreshing = false
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Dimens.ScreenHPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)
        ) {
        item {
            UploadButtonRow(
                actions = listOf(
                    UploadAction(label = "Upload Proposals", onClick = { proposalFilePicker.launch("text/plain") }),
                    UploadAction(
                        label = "Upload Premium",
                        onClick = { premiumFilePicker.launch("*/*") },
                        containerColor = BrandGold,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                )
            )
        }

        item { HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.GutterSm)) }

        item {
            AppSearchBar(
                value = proposalsState.searchQuery,
                onValueChange = { adminViewModel.onSearchQueryChanged(it) },
                placeholder = "Search by name / policy / plan"
            )
        }

        // --- NEW: Late Policy Filter Checkbox ---
        if (proposalsUiState != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = proposalsUiState.showOnlyLate,
                        onCheckedChange = { adminViewModel.onLateFilterToggled(it) }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Show only late policies (>30 days overdue)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.clickable { adminViewModel.onLateFilterToggled(!proposalsUiState.showOnlyLate) }
                    )
                }
            }
        }

        if (proposalsUiState != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterDropdown(
                        label = "Plan",
                        options = proposalsUiState.availablePlans,
                        selectedOption = proposalsState.selectedPlan,
                        onOptionSelected = { adminViewModel.onPlanSelected(it) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterDropdown(
                        label = "Mode",
                        options = proposalsUiState.availableModes,
                        selectedOption = proposalsState.selectedMode,
                        onOptionSelected = { adminViewModel.onModeSelected(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                OutlinedDateButton(
                    label = formatDateRange(proposalsState.startDate, proposalsState.endDate),
                    onClick = { showDatePicker.value = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterDropdown(
                        label = "Financial Year",
                        options = proposalsUiState.availableFinancialYears,
                        selectedOption = proposalsState.selectedFinancialYear,
                        onOptionSelected = { adminViewModel.onFinancialYearSelected(it) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterDropdown(
                        label = "Appraisal Year",
                        options = proposalsUiState.availableAppraisalYears,
                        selectedOption = proposalsState.selectedAppraisalYear,
                        onOptionSelected = { adminViewModel.onAppraisalYearSelected(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Dimens.GutterXs),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.GutterSm)
                ) {
                    StatTile("Total Proposals", proposalsState.filteredPolicies.size.toString(), modifier = Modifier.weight(1f))
                    StatTile("ANANDA", proposalsState.filteredPolicies.count { it.isAnanda }.toString(), modifier = Modifier.weight(1f), accent = BrandGold)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text("Sort By:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(8.dp))
                    SortChip(
                        text = "Code",
                        isSelected = proposalsUiState.proposalSortOption == AdminViewModel.ProposalSortOption.CODE,
                        sortOrder = proposalsUiState.proposalSortOrder,
                        onClick = { adminViewModel.onProposalSortChanged(AdminViewModel.ProposalSortOption.CODE) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SortChip(
                        text = "Policy Count",
                        isSelected = proposalsUiState.proposalSortOption == AdminViewModel.ProposalSortOption.POLICY_COUNT,
                        sortOrder = proposalsUiState.proposalSortOrder,
                        onClick = { adminViewModel.onProposalSortChanged(AdminViewModel.ProposalSortOption.POLICY_COUNT) }
                    )
                }
            }
        }

        item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

        if (policiesByAgent.isEmpty() && proposalsUiState?.isLoading == false) {
            item {
                EmptyState(
                    icon = Icons.Filled.Inbox,
                    title = "No proposals found",
                    message = "Try adjusting the search or filters."
                )
            }
        } else {
            policiesByAgent.forEach { (agentIdentifier, policies) ->
                val (agentCode, agentName) = agentIdentifier
                val isExpanded = agentCode in expandedAgentCodes

                item {
                    val title = agentName.ifEmpty { agentCodeToEmailMap[agentCode] ?: "Unknown Advisor" }
                    val advisor = agentCodeToUserMap[agentCode]
                    ExpandableGroupCard(
                        title = title,
                        subtitle = "$agentCode · ${policies.size} policies",
                        isExpanded = isExpanded,
                        onToggle = {
                            expandedAgentCodes = if (isExpanded) {
                                expandedAgentCodes - agentCode
                            } else {
                                expandedAgentCodes + agentCode
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)) {
                            FilledTonalButton(
                                onClick = {
                                    coroutineScope.launch {
                                        AdvisorPolicyPdfSharer.share(
                                            context = context,
                                            advisor = advisor,
                                            advisorName = title,
                                            advisorCode = agentCode,
                                            policies = policies
                                        )
                                    }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(Dimens.GutterXs))
                                Text("Share PDF")
                            }
                            policies.forEach { policy ->
                                DetailedPolicyCard(policy = policy)
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showDatePicker.value) {
        // --- FIX: Use rememberDateRangePickerState ---
        val dateRangePickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker.value = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker.value = false
                    adminViewModel.onDateRangeSelected(
                        dateRangePickerState.selectedStartDateMillis,
                        dateRangePickerState.selectedEndDateMillis
                    )
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker.value = false }) { Text("Cancel") } }
        ) {
            // --- FIX: Use DateRangePicker ---
            DateRangePicker(state = dateRangePickerState)
        }
    }
}

@Composable
fun PremiumSummaryTab(adminViewModel: AdminViewModel) {
    val summaryState by adminViewModel.premiumSummaryUiState.collectAsState()

    // --- NEW: Error Handling ---
    val context = LocalContext.current
    LaunchedEffect(summaryState.error) {
        summaryState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    val summariesToShow = remember(summaryState.summariesByMonth, summaryState.selectedMonth, summaryState.summarySortOption, summaryState.summarySortOrder) {
        val allSummaries = summaryState.summariesByMonth[summaryState.selectedMonth] ?: emptyList()

        when (summaryState.summarySortOption) {
            AdminViewModel.SummarySortOption.CODE -> {
                if (summaryState.summarySortOrder == AdminViewModel.SortOrder.ASC) {
                    allSummaries.sortedBy { it.agencyCode }
                } else {
                    allSummaries.sortedByDescending { it.agencyCode }
                }
            }
            AdminViewModel.SummarySortOption.PREMIUM -> {
                if (summaryState.summarySortOrder == AdminViewModel.SortOrder.ASC) {
                    allSummaries.sortedBy { it.totalScheduledPremium }
                } else {
                    allSummaries.sortedByDescending { it.totalScheduledPremium }
                }
            }
        }
    }

    if (summaryState.duplicateSummaries != null && summaryState.pendingSummaryUpload != null) {
        val duplicateCount = summaryState.duplicateSummaries!!.size
        AlertDialog(
            onDismissRequest = { adminViewModel.cancelSummaryUpload() },
            title = { Text("Duplicates Found") },
            text = { Text("The file contains $duplicateCount premium summar(ies) for advisors that already exist in this month. How would you like to proceed?") },
            confirmButton = {
                Button(onClick = { adminViewModel.confirmSummaryUpload(overwrite = true) }) {
                    Text("Overwrite All")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { adminViewModel.cancelSummaryUpload() }) { Text("Cancel") }
                    TextButton(onClick = { adminViewModel.confirmSummaryUpload(overwrite = false) }) { Text("Skip Duplicates") }
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        FilterDropdown(
            label = "Select Month",
            options = summaryState.availableMonths,
            selectedOption = summaryState.selectedMonth,
            onOptionSelected = { adminViewModel.onMonthSelected(it) }
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text("Sort By:", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.width(8.dp))
            SortChip(
                text = "Code",
                isSelected = summaryState.summarySortOption == AdminViewModel.SummarySortOption.CODE,
                sortOrder = summaryState.summarySortOrder,
                onClick = { adminViewModel.onSummarySortChanged(AdminViewModel.SummarySortOption.CODE) }
            )
            Spacer(modifier = Modifier.width(8.dp))
            SortChip(
                text = "Premium",
                isSelected = summaryState.summarySortOption == AdminViewModel.SummarySortOption.PREMIUM,
                sortOrder = summaryState.summarySortOrder,
                onClick = { adminViewModel.onSummarySortChanged(AdminViewModel.SummarySortOption.PREMIUM) }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        MovedAgentPremiumCard(summaryState.movedAgentPremium, summaryState.selectedMonth)

        when {
            summaryState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            summaryState.error != null && summariesToShow.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(summaryState.error!!) }
            else -> {
                if (summariesToShow.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No summaries found for the selected month/year.")
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 120.dp)
                        ) {
                            items(summariesToShow) { summary ->
                                PremiumSummaryCard(summary = summary)
                            }
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                            shadowElevation = 3.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Monthly Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "₹${String.format("%.2f", summaryState.monthlyTotalPremium)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Period Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "₹${String.format("%.2f", summaryState.appraisalYearTotalPremium)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdvisorManagementTab(adminViewModel: AdminViewModel) {
    val agentState by adminViewModel.agentListState.collectAsState()
    val adminState by adminViewModel.currentAdminState.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.ScreenHPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.GutterLg)
    ) {
        item {
            adminState?.let { admin ->
                AdminProfileCard(
                    admin = admin,
                    onSaveClick = { uid, newDate ->
                        adminViewModel.updateAdminStartDate(uid, newDate)
                    }
                )
            }
        }
        item {
            when (val state = agentState) {
                is AdminViewModel.AgentListUiState.Loading -> CircularProgressIndicator()
                is AdminViewModel.AgentListUiState.Error -> Text(text = state.message)
                is AdminViewModel.AgentListUiState.Success -> {
                    AgentList(
                        agents = state.agents,
                        onApproveClick = { uid, agency, attached -> adminViewModel.approveAgentWithDates(uid, agency, attached) },
                        onDeleteClick = { adminViewModel.deleteAgent(it) },
                        onSaveClick = { uid, agency, attached -> adminViewModel.updateAgentDates(uid, agency, attached) }
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsTab(adminViewModel: AdminViewModel) {
    val analyticsState by adminViewModel.analyticsUiState.collectAsState()
    Box(
        modifier = Modifier.fillMaxSize().padding(Dimens.ScreenHPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        when (val state = analyticsState) {
            is AdminViewModel.AnalyticsUiState.Loading -> CircularProgressIndicator()
            is AdminViewModel.AnalyticsUiState.Success -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.GutterLg)) {
                    item {
                        SectionCard(title = "Policy Count by Plan") {
                            state.planCounts.forEach { planCount ->
                                MetricRow(
                                    label = planCount.planName,
                                    value = planCount.count.toString()
                                )
                            }
                        }
                    }
                    item {
                        SectionCard(title = "Policy Count by Financial Advisor") {
                            state.agentPerformance.forEach { agentData ->
                                MetricRow(
                                    label = agentData.agentEmail,
                                    value = agentData.policyCount.toString()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.GutterXs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.GutterMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Text(
                text = value,
                modifier = Modifier.padding(horizontal = Dimens.GutterSm, vertical = Dimens.GutterXs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AgentList(
    agents: List<User>,
    onApproveClick: (uid: String, agencyDate: Long?, attachedSince: Long?) -> Unit,
    onDeleteClick: (String) -> Unit,
    onSaveClick: (uid: String, agencyDate: Long?, attachedSince: Long?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.GutterLg)) {
        SectionCard(title = "Pending Advisor Registrations") {
            if (agents.none { !it.isApproved }) {
                EmptyState(
                    icon = Icons.Default.PersonAdd,
                    title = "No pending advisors",
                    message = "New advisor registrations will appear here."
                )
            } else {
                agents.filter { !it.isApproved }.forEach { agent ->
                    AgentCard(user = agent, onApproveClick = onApproveClick, onDeleteClick = {}, onSaveClick = { _, _, _ -> })
                }
            }
        }

        SectionCard(title = "Registered Financial Advisors") {
            if (agents.none { it.isApproved }) {
                EmptyState(
                    icon = Icons.Default.Groups,
                    title = "No registered advisors",
                    message = "Approved advisors will be listed here."
                )
            } else {
                agents.filter { it.isApproved }.forEach { agent ->
                    AgentCard(user = agent, onApproveClick = { _, _, _ -> }, onDeleteClick = onDeleteClick, onSaveClick = onSaveClick)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminProfileCard(admin: User, onSaveClick: (String, Long) -> Unit) {
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedStartDate by remember { mutableStateOf(admin.startDate) }
    val hasChanges = selectedStartDate != admin.startDate

    SectionCard(title = "My Profile") {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)) {
            Text("DO Code: ${admin.doCode}", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { showDatePicker = true }) {
                val dateText = selectedStartDate?.let {
                    SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(it))
                } ?: "Set Appraisal Start Date"
                Text(dateText)
            }
            if (hasChanges) {
                Button(
                    onClick = { selectedStartDate?.let { onSaveClick(admin.uid, it) } },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Save")
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedStartDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    selectedStartDate = datePickerState.selectedDateMillis
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun AgentCard(
    user: User,
    onApproveClick: (uid: String, agencyDate: Long?, attachedSince: Long?) -> Unit,
    onDeleteClick: (String) -> Unit,
    onSaveClick: (uid: String, agencyDate: Long?, attachedSince: Long?) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDatesDialog by remember { mutableStateOf(false) }
    val dayFormat = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text(text = user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!user.isApproved) {
                    Button(onClick = { showDatesDialog = true }) { Text("Approve") }
                } else {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, "Delete Advisor", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (user.isApproved) {
                HorizontalDivider()
                Text(
                    "Advisor's Code: ${user.agencyCode.ifEmpty { "Not set" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val agency = user.startDate?.let { "Agency: ${dayFormat.format(Date(it))}" } ?: "Agency date not set"
                val kind = user.doAttachedSince?.let { "Attached agent, with you since ${dayFormat.format(Date(it))}" } ?: "Fresh agent"
                Text("$agency · $kind", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { showDatesDialog = true }, modifier = Modifier.align(Alignment.End)) { Text("Edit dates") }
            }
        }
    }

    if (showDatesDialog) {
        AgentDatesDialog(
            user = user,
            confirmLabel = if (user.isApproved) "Save" else "Approve",
            onDismiss = { showDatesDialog = false },
            onConfirm = { agency, attached ->
                showDatesDialog = false
                if (user.isApproved) onSaveClick(user.uid, agency, attached) else onApproveClick(user.uid, agency, attached)
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Advisor") },
            text = { Text("Are you sure you want to delete advisor ${user.email}? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClick(user.uid)
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Fresh agent: only the agency date. Attached agent (came from another DO): the agency date and
 * the date he joined this DO; his older policies then stay with the previous DO.
 */
@Composable
fun AgentDatesDialog(
    user: User,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (agencyDate: Long?, attachedSince: Long?) -> Unit
) {
    val digitsFormat = remember { SimpleDateFormat("ddMMyyyy", Locale.US).apply { isLenient = false } }
    val dayFormat = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
    fun toDigits(millis: Long?) = millis?.let { digitsFormat.format(Date(it)) } ?: ""
    fun parse(digits: String): Long? =
        if (digits.length != 8) null else try { digitsFormat.parse(digits)?.time } catch (_: Exception) { null }

    var attached by remember { mutableStateOf(user.doAttachedSince != null) }
    var agencyDigits by remember { mutableStateOf(toDigits(user.startDate)) }
    var attachDigits by remember { mutableStateOf(toDigits(user.doAttachedSince)) }
    val agencyDate = parse(agencyDigits)
    val attachDate = parse(attachDigits)
    val agencyError = agencyDigits.isNotEmpty() && agencyDate == null
    val attachError = attached && attachDigits.isNotEmpty() && attachDate == null
    val canSave = !agencyError && (!attached || attachDate != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (user.isApproved) user.name else "Approve ${user.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(user.agencyCode.ifBlank { user.email }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Is agent ka DO pehle koi aur tha?", fontWeight = FontWeight.SemiBold)
                AgentKindOption("Fresh agent", "Agency abhi mere saath shuru hui", selected = !attached) { attached = false }
                AgentKindOption("Attached agent", "Pehle kisi aur DO ke saath tha", selected = attached) { attached = true }
                OutlinedTextField(
                    value = agencyDigits,
                    onValueChange = { agencyDigits = it.filter(Char::isDigit).take(8) },
                    label = { Text("Agency date (DD-MM-YYYY)") },
                    visualTransformation = DateDashes,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = agencyError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (attached) {
                    OutlinedTextField(
                        value = attachDigits,
                        onValueChange = { attachDigits = it.filter(Char::isDigit).take(8) },
                        label = { Text("Mere saath attach hone ki date") },
                        visualTransformation = DateDashes,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = attachError,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    when {
                        !attached -> "Agent ki saari policies aapko dikhengi."
                        attachDate != null -> "${dayFormat.format(Date(attachDate))} se pehle ke DOC wali policies sirf agent ko dikhengi. Jo policies aap proposal file se upload karenge, wo hamesha aapki. Pehle saal ki jo kisht is date ke baad jama hogi, wo aapke FY premium card me judegi."
                        else -> "Attach hone ki date daaliye."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(enabled = canSave, onClick = { onConfirm(agencyDate, if (attached) attachDate else null) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentKindOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick)
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDateAnalysisTab(adminViewModel: AdminViewModel) {
    var analysisMode by remember { mutableStateOf("single") } // "single", "compare", or "period"

    // Default: today's date pre-selected so stats show immediately on tab open
    val todayMidnight = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    var selectedDate1 by remember { mutableStateOf<Long?>(todayMidnight) }
    var selectedDate2 by remember { mutableStateOf<Long?>(null) }
    var periodStartDate1 by remember { mutableStateOf<Long?>(null) }
    var periodEndDate1 by remember { mutableStateOf<Long?>(null) }
    var periodStartDate2 by remember { mutableStateOf<Long?>(null) }
    var periodEndDate2 by remember { mutableStateOf<Long?>(null) }
    var showDatePicker1 by remember { mutableStateOf(false) }
    var showDatePicker2 by remember { mutableStateOf(false) }
    var showPeriodPicker1 by remember { mutableStateOf(false) }
    var showPeriodPicker2 by remember { mutableStateOf(false) }
    var showPeriod1StartPicker by remember { mutableStateOf(false) }
    var showPeriod1EndPicker by remember { mutableStateOf(false) }
    var showPeriod2StartPicker by remember { mutableStateOf(false) }
    var showPeriod2EndPicker by remember { mutableStateOf(false) }

    // Pre-compute current month boundaries for the default month comparison card
    val (currentMonthStart, currentMonthEnd) = remember {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        start to cal.timeInMillis
    }
    val (lastYearMonthStart, lastYearMonthEnd) = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.YEAR, -1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        start to cal.timeInMillis
    }

    val proposalsState by adminViewModel.proposalsUiState.collectAsState()
    val proposalsUiState = proposalsState as? AdminViewModel.ProposalsUiState
    val agentListState by adminViewModel.agentListState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mode Selection
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FilterChip(
                    selected = analysisMode == "single",
                    onClick = { analysisMode = "single" },
                    label = { Text("Single Day") }
                )
                FilterChip(
                    selected = analysisMode == "compare",
                    onClick = { analysisMode = "compare" },
                    label = { Text("Compare Dates") }
                )
                FilterChip(
                    selected = analysisMode == "period",
                    onClick = { analysisMode = "period" },
                    label = { Text("Compare Periods") }
                )
            }
        }

        // Date Selection
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Date Selection", style = MaterialTheme.typography.titleMedium)
                    
                    when (analysisMode) {
                        "single" -> {
                            OutlinedButton(
                                onClick = { showDatePicker1 = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DateRange, "Select Date", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(selectedDate1?.let { formatDate(it) } ?: "Select Date")
                            }
                        }
                        "compare" -> {
                            OutlinedButton(
                                onClick = { showDatePicker1 = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DateRange, "Select Date", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(selectedDate1?.let { formatDate(it) } ?: "Select Date 1")
                            }
                            OutlinedButton(
                                onClick = { showDatePicker2 = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DateRange, "Select Date 2", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(selectedDate2?.let { formatDate(it) } ?: "Select Date 2")
                            }
                        }
                        "period" -> {
                            Text("Period 1", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = { showPeriodPicker1 = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DateRange, "Period 1", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (periodStartDate1 != null && periodEndDate1 != null) {
                                        "${formatDate(periodStartDate1!!)} - ${formatDate(periodEndDate1!!)}"
                                    } else "Select Period 1"
                                )
                            }
                            
                            Spacer(Modifier.height(8.dp))
                            Text("Period 2", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = { showPeriodPicker2 = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DateRange, "Period 2", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (periodStartDate2 != null && periodEndDate2 != null) {
                                        "${formatDate(periodStartDate2!!)} - ${formatDate(periodEndDate2!!)}"
                                    } else "Select Period 2"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Statistics Display
        when (analysisMode) {
            "single" -> {
                if (selectedDate1 != null && proposalsUiState != null) {
                    val allPolicies = proposalsUiState.allPolicies
                    val agents = when (val state = agentListState) {
                        is AdminViewModel.AgentListUiState.Success -> state.agents
                        else -> emptyList()
                    }
                    item {
                        AgentBreakdownCard(
                            title = "Agent Performance on ${formatDate(selectedDate1!!)}",
                            policies = allPolicies,
                            agents = agents,
                            dateMillis = selectedDate1!!
                        )
                    }
                    // Default month comparison: always show this month vs same month last year
                    item {
                        val currentMonthLabel = SimpleDateFormat("MMM yyyy", Locale.getDefault())
                            .format(java.util.Date(currentMonthStart))
                        val lastYearMonthLabel = SimpleDateFormat("MMM yyyy", Locale.getDefault())
                            .format(java.util.Date(lastYearMonthStart))
                        AgentPeriodComparisonCard(
                            period1Start = currentMonthLabel,
                            period1End = "",
                            period2Start = lastYearMonthLabel,
                            period2End = "",
                            policies = allPolicies,
                            agents = agents,
                            period1StartMillis = currentMonthStart,
                            period1EndMillis = currentMonthEnd,
                            period2StartMillis = lastYearMonthStart,
                            period2EndMillis = lastYearMonthEnd
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Select a date to view agent statistics",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            "compare" -> {
                if (selectedDate1 != null && selectedDate2 != null && proposalsUiState != null) {
                    val allPolicies = proposalsUiState.allPolicies
                    val agents = when (val state = agentListState) {
                        is AdminViewModel.AgentListUiState.Success -> state.agents
                        else -> emptyList()
                    }
                    item {
                        AgentComparisonCard(
                            date1 = formatDate(selectedDate1!!),
                            date2 = formatDate(selectedDate2!!),
                            policies = allPolicies,
                            agents = agents,
                            date1Millis = selectedDate1!!,
                            date2Millis = selectedDate2!!
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Select two dates to compare",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            "period" -> {
                if (periodStartDate1 != null && periodEndDate1 != null && 
                    periodStartDate2 != null && periodEndDate2 != null && proposalsUiState != null) {
                    val allPolicies = proposalsUiState.allPolicies
                    val agents = when (val state = agentListState) {
                        is AdminViewModel.AgentListUiState.Success -> state.agents
                        else -> emptyList()
                    }
                    item {
                        AgentPeriodComparisonCard(
                            period1Start = formatDate(periodStartDate1!!),
                            period1End = formatDate(periodEndDate1!!),
                            period2Start = formatDate(periodStartDate2!!),
                            period2End = formatDate(periodEndDate2!!),
                            policies = allPolicies,
                            agents = agents,
                            period1StartMillis = periodStartDate1!!,
                            period1EndMillis = periodEndDate1!!,
                            period2StartMillis = periodStartDate2!!,
                            period2EndMillis = periodEndDate2!!
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Select two periods to compare",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Date Pickers
    if (showDatePicker1) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker1 = false },
            confirmButton = {
                TextButton(onClick = {
                    selectedDate1 = datePickerState.selectedDateMillis
                    showDatePicker1 = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker1 = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDatePicker2) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker2 = false },
            confirmButton = {
                TextButton(onClick = {
                    selectedDate2 = datePickerState.selectedDateMillis
                    showDatePicker2 = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker2 = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Date Range Picker 1 (Period 1) - Using sequential dialogs
    if (showPeriodPicker1) {
        showPeriod1StartPicker = true
        showPeriodPicker1 = false
    }
    
    if (showPeriod1StartPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showPeriod1StartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    periodStartDate1 = datePickerState.selectedDateMillis
                    showPeriod1StartPicker = false
                    showPeriod1EndPicker = true
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { showPeriod1StartPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }
    
    if (showPeriod1EndPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showPeriod1EndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    periodEndDate1 = datePickerState.selectedDateMillis
                    showPeriod1EndPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPeriod1EndPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Date Range Picker 2 (Period 2) - Using sequential dialogs
    if (showPeriodPicker2) {
        showPeriod2StartPicker = true
        showPeriodPicker2 = false
    }
    
    if (showPeriod2StartPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showPeriod2StartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    periodStartDate2 = datePickerState.selectedDateMillis
                    showPeriod2StartPicker = false
                    showPeriod2EndPicker = true
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { showPeriod2StartPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }
    
    if (showPeriod2EndPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showPeriod2EndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    periodEndDate2 = datePickerState.selectedDateMillis
                    showPeriod2EndPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPeriod2EndPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun AgentBreakdownCard(
    title: String,
    policies: List<Policy>,
    agents: List<User>,
    dateMillis: Long
) {
    // First, filter policies for the selected date
    val policiesOnDate = policies.filter { policy ->
        val policyCal = Calendar.getInstance().apply { timeInMillis = policy.dateOfCompletion }
        val targetCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        policyCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        policyCal.get(Calendar.MONTH) == targetCal.get(Calendar.MONTH) &&
        policyCal.get(Calendar.DAY_OF_MONTH) == targetCal.get(Calendar.DAY_OF_MONTH)
    }

    // Group policies by agent code
    val agentStats = policiesOnDate.groupBy { it.agentCode }
        .map { (agentCode, agentPolicies) ->
            // Priority: 1) Registered user name, 2) agentName from policy, 3) agent code
            val agentName = agents.find { it.agencyCode == agentCode }?.name 
                ?: agentPolicies.firstOrNull()?.agentName?.takeIf { it.isNotBlank() } 
                ?: agentCode
            val stats = DateStats(
                policyCount = agentPolicies.size,
                totalPremium = agentPolicies.sumOf { it.premium.toLong() },
                anandaCount = agentPolicies.count { it.isAnanda }
            )
            Triple(agentName, agentCode, stats)
        }
        .sortedByDescending { it.third.policyCount } // Sort by policy count

    val totalStats = calculateDateStats(policies, dateMillis)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider()

            if (agentStats.isEmpty()) {
                Text(
                    "No policies found on this date",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Header
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Agent", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Policies", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Premium", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                HorizontalDivider()

                // Agent rows
                agentStats.forEach { (name, code, stats) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(modifier = Modifier.weight(2f)) {
                            Text(name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(code, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${stats.policyCount}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text("₹${formatPremium(stats.totalPremium)}", modifier = Modifier.weight(1.5f), fontSize = 13.sp)
                    }
                }

                HorizontalDivider()

                // Total row
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("TOTAL", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("${totalStats.policyCount}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("₹${formatPremium(totalStats.totalPremium)}", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun AgentComparisonCard(
    date1: String,
    date2: String,
    policies: List<Policy>,
    agents: List<User>,
    date1Millis: Long,
    date2Millis: Long
) {
    // Get policies for both dates
    val policiesDate1 = policies.filter { policy ->
        val policyCal = Calendar.getInstance().apply { timeInMillis = policy.dateOfCompletion }
        val targetCal = Calendar.getInstance().apply { timeInMillis = date1Millis }
        policyCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        policyCal.get(Calendar.MONTH) == targetCal.get(Calendar.MONTH) &&
        policyCal.get(Calendar.DAY_OF_MONTH) == targetCal.get(Calendar.DAY_OF_MONTH)
    }
    
    val policiesDate2 = policies.filter { policy ->
        val policyCal = Calendar.getInstance().apply { timeInMillis = policy.dateOfCompletion }
        val targetCal = Calendar.getInstance().apply { timeInMillis = date2Millis }
        policyCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        policyCal.get(Calendar.MONTH) == targetCal.get(Calendar.MONTH) &&
        policyCal.get(Calendar.DAY_OF_MONTH) == targetCal.get(Calendar.DAY_OF_MONTH)
    }

    // Get all unique agent codes from both dates
    val allAgentCodes = (policiesDate1.map { it.agentCode } + policiesDate2.map { it.agentCode }).distinct()

    val agentComparisons = allAgentCodes.map { agentCode ->
        // Priority: 1) Registered user name, 2) agentName from policy, 3) agent code
        val agentName = agents.find { it.agencyCode == agentCode }?.name
            ?: (policiesDate1 + policiesDate2).find { it.agentCode == agentCode }?.agentName?.takeIf { it.isNotBlank() }
            ?: agentCode
        val stats1 = DateStats(
            policyCount = policiesDate1.count { it.agentCode == agentCode },
            totalPremium = policiesDate1.filter { it.agentCode == agentCode }.sumOf { it.premium.toLong() },
            anandaCount = policiesDate1.count { it.agentCode == agentCode && it.isAnanda }
        )
        val stats2 = DateStats(
            policyCount = policiesDate2.count { it.agentCode == agentCode },
            totalPremium = policiesDate2.filter { it.agentCode == agentCode }.sumOf { it.premium.toLong() },
            anandaCount = policiesDate2.count { it.agentCode == agentCode && it.isAnanda }
        )
        Triple(agentName, stats1, stats2)
    }.sortedByDescending { it.second.policyCount + it.third.policyCount }

    val totalStats1 = calculateDateStats(policies, date1Millis)
    val totalStats2 = calculateDateStats(policies, date2Millis)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Agent Comparison: $date1 vs $date2", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider()

            if (agentComparisons.isEmpty()) {
                Text(
                    "No policies found on these dates",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Header
                Row(modifier = Modifier.fillMaxWidth().padding(vertical =4.dp)) {
                    Text("Agent", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(date1.substring(0, 6), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(date2.substring(0, 6), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("Δ", modifier = Modifier.weight(0.7f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                HorizontalDivider()

                // Agent comparison rows
                agentComparisons.forEach { (name, stats1, stats2) ->
                    val diff = stats1.policyCount - stats2.policyCount
                    val diffColor = when {
                        diff > 0 -> BrandSuccess
                        diff < 0 -> BrandDanger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, modifier = Modifier.weight(2f), fontSize = 12.sp)
                        Text("${stats1.policyCount}", modifier = Modifier.weight(1f), fontSize = 12.sp)
                        Text("${stats2.policyCount}", modifier = Modifier.weight(1f), fontSize = 12.sp)
                        Text(
                            when {
                                diff > 0 -> "+$diff↑"
                                diff < 0 -> "$diff↓"
                                else -> "—"
                            },
                            modifier = Modifier.weight(0.7f),
                            color = diffColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider()

                // Total comparison row
                val totalDiff = totalStats1.policyCount - totalStats2.policyCount
                val totalDiffColor = when {
                    totalDiff > 0 -> BrandSuccess
                    totalDiff < 0 -> BrandDanger
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TOTAL", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("${totalStats1.policyCount}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("${totalStats2.policyCount}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        when {
                            totalDiff > 0 -> "+$totalDiff↑"
                            totalDiff < 0 -> "$totalDiff↓"
                            else -> "—"
                        },
                        modifier = Modifier.weight(0.7f),
                        color = totalDiffColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable  
fun AgentPeriodComparisonCard(
    period1Start: String,
    period1End: String,
    period2Start: String,
    period2End: String,
    policies: List<Policy>,
    agents: List<User>,
    period1StartMillis: Long,
    period1EndMillis: Long,
    period2StartMillis: Long,
    period2EndMillis: Long
) {
    // Get policies for both periods
    val policiesPeriod1 = policies.filter { policy ->
        policy.dateOfCompletion >= period1StartMillis && policy.dateOfCompletion <= period1EndMillis
    }
    
    val policiesPeriod2 = policies.filter { policy ->
        policy.dateOfCompletion >= period2StartMillis && policy.dateOfCompletion <= period2EndMillis
    }

    // Get all unique agent codes from both periods
    val allAgentCodes = (policiesPeriod1.map { it.agentCode } + policiesPeriod2.map { it.agentCode }).distinct()

    val agentComparisons = allAgentCodes.map { agentCode ->
        val agentName = agents.find { it.agencyCode == agentCode }?.name
            ?: (policiesPeriod1 + policiesPeriod2).find { it.agentCode == agentCode }?.agentName?.takeIf { it.isNotBlank() }
            ?: agentCode
        val stats1 = DateStats(
            policyCount = policiesPeriod1.count { it.agentCode == agentCode },
            totalPremium = policiesPeriod1.filter { it.agentCode == agentCode }.sumOf { it.premium.toLong() },
            anandaCount = policiesPeriod1.count { it.agentCode == agentCode && it.isAnanda }
        )
        val stats2 = DateStats(
            policyCount = policiesPeriod2.count { it.agentCode == agentCode },
            totalPremium = policiesPeriod2.filter { it.agentCode == agentCode }.sumOf { it.premium.toLong() },
            anandaCount = policiesPeriod2.count {  it.agentCode == agentCode && it.isAnanda }
        )
        Triple(agentName, stats1, stats2)
    }.sortedByDescending { it.second.policyCount + it.third.policyCount }

    val totalStats1 = DateStats(
        policyCount = policiesPeriod1.size,
        totalPremium = policiesPeriod1.sumOf { it.premium.toLong() },
        anandaCount = policiesPeriod1.count { it.isAnanda }
    )
    val totalStats2 = DateStats(
        policyCount = policiesPeriod2.size,
        totalPremium = policiesPeriod2.sumOf { it.premium.toLong() },
        anandaCount = policiesPeriod2.count { it.isAnanda }
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Period Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("$period1Start - $period1End vs $period2Start - $period2End", style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()

            if (agentComparisons.isEmpty()) {
                Text(
                    "No policies found in these periods",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Header
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Agent", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("Period 1", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("Period 2", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("Δ", modifier = Modifier.weight(0.7f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                HorizontalDivider()

                // Total row first
                val totalPolicyDiff = totalStats1.policyCount - totalStats2.policyCount
                val totalDiffColor = when {
                    totalPolicyDiff > 0 -> BrandSuccess
                    totalPolicyDiff < 0 -> BrandDanger
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("TOTAL", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        "${totalStats1.policyCount} / ₹${formatPremium(totalStats1.totalPremium)}",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        "${totalStats2.policyCount} / ₹${formatPremium(totalStats2.totalPremium)}",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        when {
                            totalPolicyDiff > 0 -> "+$totalPolicyDiff↑"
                            totalPolicyDiff < 0 -> "$totalPolicyDiff↓"
                            else -> "—"
                        },
                        modifier = Modifier.weight(0.7f),
                        color = totalDiffColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider()

                // Agent rows
                agentComparisons.forEach { (agentName, stats1, stats2) ->
                    val policyDiff = stats1.policyCount - stats2.policyCount
                    val policyDiffColor = when {
                        policyDiff > 0 -> BrandSuccess
                        policyDiff < 0 -> BrandDanger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(agentName, modifier = Modifier.weight(1.5f), fontSize = 10.sp, maxLines = 1)
                        Text("${stats1.policyCount} / ₹${formatPremium(stats1.totalPremium)}", modifier = Modifier.weight(1f), fontSize = 9.sp)
                        Text("${stats2.policyCount} / ₹${formatPremium(stats2.totalPremium)}", modifier = Modifier.weight(1f), fontSize = 9.sp)
                        Text(
                            when {
                                policyDiff > 0 -> "+$policyDiff↑"
                                policyDiff < 0 -> "$policyDiff↓"
                                else -> "—"
                            },
                            modifier = Modifier.weight(0.7f),
                            color = policyDiffColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}


/**
 * First-year premium this DO gets from agents who moved to him: first-year instalments of their
 * previous DO's policies, paid after the move. Shown apart from LIC's own premium statement.
 */
@Composable
fun MovedAgentPremiumCard(rows: List<com.viplove.licadvisornative.network.MovedAgentPremiumRow>, selectedMonth: String) {
    if (rows.isEmpty()) return
    val monthFormat = remember { java.text.SimpleDateFormat("MM/yyyy", java.util.Locale.US) }
    val dateFormat = remember { java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.US) }
    val inMonth = if (selectedMonth == "All") rows else rows.filter { monthFormat.format(it.paidDate) == selectedMonth }
    val byAgent = rows.groupBy { it.agentCode }
    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Agents who moved to you · first year premium", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "First-year instalments of their previous DO's policies, paid after they joined you. Worked out from commission bills; not part of LIC's statement below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            byAgent.forEach { (code, agentRows) ->
                val monthTotal = inMonth.filter { it.agentCode == code }.sumOf { it.premium }
                val sinceTotal = agentRows.sumOf { it.premium }
                val first = agentRows.first()
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(first.agentName.ifBlank { code }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("$code · since ${dateFormat.format(first.attachedSince)} · total ₹${String.format("%,.0f", sinceTotal)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("₹${String.format("%,.0f", monthTotal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (selectedMonth == "All") "Total" else "Total for $selectedMonth", fontWeight = FontWeight.SemiBold)
                Text("₹${String.format("%,.0f", inMonth.sumOf { it.premium })}", fontWeight = FontWeight.Bold)
            }
        }
    }
}
