package com.viplove.licadvisornative.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.viplove.licadvisornative.ui.components.SectionCard
import com.viplove.licadvisornative.ui.theme.Dimens
import com.viplove.licadvisornative.ui.viewmodel.SuperadminViewModel
import java.text.SimpleDateFormat
import java.util.Locale

/** Superadmin: attach each advisor to a DO, from a date (for agents who moved from another DO). */
@Composable
fun AgentDoTab(viewModel: SuperadminViewModel) {
    val state by viewModel.agentsState.collectAsState()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<SuperadminViewModel.AgentRow?>(null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearAgentsMessage()
        }
    }

    if (state.isLoading && state.agents.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val shown = state.agents.filter {
        search.isBlank() || it.user.name.contains(search, true) || it.user.agencyCode.contains(search, true)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.ScreenHPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.GutterSm)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search agent name or code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(shown, key = { it.user.uid }) { row ->
            SectionCard(modifier = Modifier.clickable { editing = row }) {
                Text(row.user.name.ifBlank { row.user.agencyCode }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${row.user.agencyCode} · DO: ${row.doName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                row.user.doAttachedSince?.let {
                    Text("Attached since ${formatDdMmYyyy(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    editing?.let { row ->
        AgentDoDialog(
            row = row,
            admins = state.admins,
            onDismiss = { editing = null },
            onSave = { adminId, since, previousId ->
                viewModel.saveAgentDo(row.user.uid, adminId, since, previousId)
                editing = null
            }
        )
    }
}

@Composable
private fun AgentDoDialog(
    row: SuperadminViewModel.AgentRow,
    admins: List<com.viplove.licadvisornative.model.User>,
    onDismiss: () -> Unit,
    onSave: (adminId: String, attachedSince: Long?, previousAdminId: String?) -> Unit
) {
    val names = admins.map { it.name.ifBlank { it.email } }
    var doIndex by remember { mutableStateOf(admins.indexOfFirst { it.uid == row.user.adminId }) }
    var previousIndex by remember { mutableStateOf(admins.indexOfFirst { it.uid == row.user.previousAdminId }) }
    var dateDigits by remember { mutableStateOf(row.user.doAttachedSince?.let { formatDdMmYyyy(it).replace("-", "") } ?: "") }
    val parsedDate = parseDigits(dateDigits)
    val dateError = dateDigits.isNotEmpty() && parsedDate == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.user.name.ifBlank { row.user.agencyCode }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(row.user.agencyCode, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterDropdown(
                    label = "Development Officer",
                    options = names,
                    selectedOption = names.getOrNull(doIndex) ?: "Choose DO",
                    onOptionSelected = { doIndex = names.indexOf(it) }
                )
                OutlinedTextField(
                    value = dateDigits,
                    onValueChange = { dateDigits = it.filter(Char::isDigit).take(8) },
                    label = { Text("Attached to this DO since (DD-MM-YYYY)") },
                    placeholder = { Text("Leave empty if never moved") },
                    visualTransformation = DateDashes,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = dateError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilterDropdown(
                    label = "Previous DO (optional)",
                    options = listOf("None") + names,
                    selectedOption = names.getOrNull(previousIndex) ?: "None",
                    onOptionSelected = { previousIndex = names.indexOf(it) }
                )
                Text(
                    if (parsedDate != null)
                        "Policies with DOC before ${formatDdMmYyyy(parsedDate)} stay with the previous DO: only the agent sees them. Policies this DO uploaded from a proposal file are always his."
                    else "No date: the DO sees all of this agent's policies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                Text("This agent's policies", fontWeight = FontWeight.SemiBold)
                CountLine("Current DO's", row.currentDoPolicies)
                CountLine("Previous DO's (agent only)", row.previousDoPolicies)
                CountLine("DOC not known yet (agent only)", row.docUnknownPolicies)
                Text("Counts are for the saved date; they update after Save.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(
                enabled = doIndex >= 0 && !dateError,
                onClick = { onSave(admins[doIndex].uid, parsedDate, admins.getOrNull(previousIndex)?.uid) }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CountLine(label: String, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatDdMmYyyy(millis: Long): String = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(millis)

private fun parseDigits(digits: String): Long? {
    if (digits.length != 8) return null
    return try {
        SimpleDateFormat("ddMMyyyy", Locale.US).apply { isLenient = false }.parse(digits)?.time
    } catch (_: Exception) { null }
}
