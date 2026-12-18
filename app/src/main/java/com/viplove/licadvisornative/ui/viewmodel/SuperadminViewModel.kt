package com.viplove.licadvisornative.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viplove.licadvisornative.model.User
import com.viplove.licadvisornative.network.ApiClient
import com.viplove.licadvisornative.network.TokenManager
import com.viplove.licadvisornative.network.toUser
import com.viplove.licadvisornative.util.DoTransferRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SuperadminViewModel : ViewModel() {

    sealed class UserListUiState {
        object Loading : UserListUiState()
        data class Success(val users: List<User>) : UserListUiState()
        data class Error(val message: String) : UserListUiState()
    }

    private val _uiState = MutableStateFlow<UserListUiState>(UserListUiState.Loading)
    val uiState: StateFlow<UserListUiState> = _uiState

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    /** One advisor in the superadmin's "Agents" tab, with how their policies split between DOs. */
    data class AgentRow(
        val user: User,
        val doName: String,
        val currentDoPolicies: Int,
        val previousDoPolicies: Int,
        val docUnknownPolicies: Int
    )

    data class AgentsUiState(
        val isLoading: Boolean = true,
        val agents: List<AgentRow> = emptyList(),
        val admins: List<User> = emptyList(),
        val message: String? = null
    )

    private val _agentsState = MutableStateFlow(AgentsUiState())
    val agentsState: StateFlow<AgentsUiState> = _agentsState

    init {
        fetchAdmins()
        fetchCurrentUser()
        fetchAgents()
    }

    fun fetchAgents() {
        viewModelScope.launch {
            _agentsState.value = _agentsState.value.copy(isLoading = true)
            try {
                val admins = ApiClient.api.getAllAdmins().body()?.map { it.toUser() } ?: emptyList()
                val advisors = ApiClient.api.getAllAdvisors().body()?.map { it.toUser() } ?: emptyList()
                val policies = ApiClient.api.getPolicies().body() ?: emptyList()
                val adminNames = admins.associate { it.uid to it.name.ifBlank { it.email } }
                val rows = advisors.map { agent ->
                    val own = policies.filter { codesEqual(it.agentCode, agent.agencyCode) }
                        .distinctBy { it.policyNumber.filter(Char::isDigit) }
                    val previous = own.filter {
                        DoTransferRules.isPreviousDoPolicy(agent.doAttachedSince, agent.adminId, it.adminId, it.createdBy, it.proposalNumber, it.doc)
                    }
                    val unknown = previous.count { it.doc == null || it.doc <= 0L }
                    AgentRow(
                        user = agent,
                        doName = adminNames[agent.adminId] ?: "No DO",
                        currentDoPolicies = own.size - previous.size,
                        previousDoPolicies = previous.size - unknown,
                        docUnknownPolicies = unknown
                    )
                }
                _agentsState.value = AgentsUiState(isLoading = false, agents = rows, admins = admins)
            } catch (e: Exception) {
                _agentsState.value = _agentsState.value.copy(isLoading = false, message = e.message ?: "Failed to load agents.")
            }
        }
    }

    fun saveAgentDo(agentId: String, adminId: String, attachedSince: Long?, previousAdminId: String?) {
        viewModelScope.launch {
            try {
                val response = ApiClient.api.updateAgentDo(agentId, adminId, attachedSince, previousAdminId)
                _agentsState.value = _agentsState.value.copy(
                    message = if (response.isSuccessful) "Saved." else "Could not save. Try again."
                )
            } catch (e: Exception) {
                _agentsState.value = _agentsState.value.copy(message = e.message ?: "Could not save.")
            }
            fetchAgents()
        }
    }

    fun clearAgentsMessage() {
        _agentsState.value = _agentsState.value.copy(message = null)
    }

    private fun codesEqual(left: String?, right: String?): Boolean {
        fun norm(code: String?) = code.orEmpty().trim().uppercase().removePrefix("LIC").trimStart('0')
        return norm(left).isNotEmpty() && norm(left) == norm(right)
    }

    private fun fetchCurrentUser() {
        viewModelScope.launch {
            try {
                val response = ApiClient.api.me()
                if (response.isSuccessful) {
                    _currentUser.value = response.body()?.toUser()
                }
            } catch (e: Exception) {
                // Ignore — non-critical
            }
        }
    }

    private fun fetchAdmins() {
        viewModelScope.launch {
            _uiState.value = UserListUiState.Loading
            try {
                val response = ApiClient.api.getAllAdmins()
                if (response.isSuccessful) {
                    val adminList = response.body()?.map { it.toUser() } ?: emptyList()
                    _uiState.value = UserListUiState.Success(adminList)
                } else {
                    _uiState.value = UserListUiState.Error("Failed to fetch admins.")
                }
            } catch (e: Exception) {
                _uiState.value = UserListUiState.Error(e.message ?: "Failed to fetch admins.")
            }
        }
    }

    fun approveAdmin(uid: String) {
        viewModelScope.launch {
            try {
                val response = ApiClient.api.approveUser(uid)
                if (response.isSuccessful) {
                    fetchAdmins()
                }
            } catch (e: Exception) {
                // Refresh list anyway
                fetchAdmins()
            }
        }
    }

    fun logout() {
        TokenManager.clearAll()
    }
}
