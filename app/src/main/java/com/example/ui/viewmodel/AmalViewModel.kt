package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AmalLocalization
import com.example.core.AppLanguage
import com.example.core.LocalUserPrefs
import com.example.core.UserPreferencesRepository
import com.example.data.model.AmalUiState
import com.example.data.model.ApprovalStatus
import com.example.data.model.AuditLogEntry
import com.example.data.model.Business
import com.example.data.model.BusinessBranch
import com.example.data.model.BusinessPaymentVerification
import com.example.data.model.BusinessType
import com.example.data.model.EthiopianPaymentMethod
import com.example.data.model.MenuCategory
import com.example.data.model.MenuProduct
import com.example.data.model.PlanTier
import com.example.data.model.PublicMenuSnapshot
import com.example.data.model.SubscriptionRequest
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.AiChatRole
import com.example.data.repository.AiMenuSuggestion
import com.example.data.repository.AmalAiRepository
import com.example.data.repository.AmalFirestoreRepository
import com.example.data.repository.GroundedSearchAnswer
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatMessageUi(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val roleLabel: String = "",
)

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class AmalViewModel(
    private val firestoreRepo: AmalFirestoreRepository,
    private val aiRepo: AmalAiRepository,
    private val prefsRepo: UserPreferencesRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String,
    val isVerifiedPlatformAdmin: Boolean,
) : ViewModel() {

    private val _selectedBusinessId = MutableStateFlow<String?>(null)
    val selectedBusinessId: StateFlow<String?> = _selectedBusinessId.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    // Configurable AMAL Pay free daily quota (subject to approved founder policy)
    private val _dailyFreeVerificationQuota = MutableStateFlow(10)
    val dailyFreeVerificationQuota: StateFlow<Int> = _dailyFreeVerificationQuota.asStateFlow()

    val localPrefs: StateFlow<LocalUserPrefs> = prefsRepo.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalUserPrefs())

    val userProfileState: StateFlow<AmalUiState<UserProfile?>> =
        firestoreRepo.observeUserProfile(currentUserId)
            .toUiStateFlow("observeUserProfile")

    val businessesState: StateFlow<AmalUiState<List<Business>>> =
        firestoreRepo.observeOwnerBusinesses(currentUserId)
            .toUiStateFlow("observeOwnerBusinesses")

    val activeBusiness: StateFlow<Business?> = kotlinx.coroutines.flow.combine(
        businessesState,
        _selectedBusinessId,
    ) { state, selectedId ->
        val list = (state as? AmalUiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val categoriesState: StateFlow<AmalUiState<List<MenuCategory>>> = activeBusiness
        .flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else firestoreRepo.observeCategories(currentUserId, biz.id)
        }
        .toUiStateFlow("observeCategories")

    val productsState: StateFlow<AmalUiState<List<MenuProduct>>> = activeBusiness
        .flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else firestoreRepo.observeProducts(currentUserId, biz.id)
        }
        .toUiStateFlow("observeProducts")

    val branchesState: StateFlow<AmalUiState<List<BusinessBranch>>> = activeBusiness
        .flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else firestoreRepo.observeBranches(currentUserId, biz.id)
        }
        .toUiStateFlow("observeBranches")

    val publicMenusState: StateFlow<AmalUiState<List<PublicMenuSnapshot>>> =
        firestoreRepo.observePublishedPublicMenus(currentUserId)
            .toUiStateFlow("observePublishedPublicMenus")

    val subscriptionRequestsState: StateFlow<AmalUiState<List<SubscriptionRequest>>> =
        firestoreRepo.observeOwnerSubscriptionRequests(currentUserId)
            .toUiStateFlow("observeSubscriptionRequests")

    val paymentVerificationsState: StateFlow<AmalUiState<List<BusinessPaymentVerification>>> =
        firestoreRepo.observeOwnerPaymentVerifications(currentUserId)
            .toUiStateFlow("observePaymentVerifications")

    val auditLogsState: StateFlow<AmalUiState<List<AuditLogEntry>>> =
        firestoreRepo.observeOwnerAuditLogs(currentUserId)
            .toUiStateFlow("observeAuditLogs")

    val adminBusinessesState: StateFlow<AmalUiState<List<Business>>> =
        if (isVerifiedPlatformAdmin) {
            firestoreRepo.observeAdminAllBusinesses(currentUserId)
                .toUiStateFlow("observeAdminAllBusinesses")
        } else {
            MutableStateFlow(AmalUiState.Success(emptyList()))
        }

    val adminSubscriptionRequestsState: StateFlow<AmalUiState<List<SubscriptionRequest>>> =
        if (isVerifiedPlatformAdmin) {
            firestoreRepo.observeAdminSubscriptionRequests(currentUserId)
                .toUiStateFlow("observeAdminSubscriptionRequests")
        } else {
            MutableStateFlow(AmalUiState.Success(emptyList()))
        }

    // --- AI STATE ---
    private val _selectedChatRole = MutableStateFlow(AiChatRole.HOSPITALITY_STRATEGIST)
    val selectedChatRole: StateFlow<AiChatRole> = _selectedChatRole.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessageUi>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessageUi>> = _chatMessages.asStateFlow()

    private val _chatStreamingText = MutableStateFlow<String?>(null)
    val chatStreamingText: StateFlow<String?> = _chatStreamingText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _menuAiState = MutableStateFlow<AiTaskState<AiMenuSuggestion>>(AiTaskState.Idle)
    val menuAiState: StateFlow<AiTaskState<AiMenuSuggestion>> = _menuAiState.asStateFlow()

    private val _searchAiState = MutableStateFlow<AiTaskState<GroundedSearchAnswer>>(AiTaskState.Idle)
    val searchAiState: StateFlow<AiTaskState<GroundedSearchAnswer>> = _searchAiState.asStateFlow()

    private val _deepThinkingState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val deepThinkingState: StateFlow<AiTaskState<String>> = _deepThinkingState.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    init {
        viewModelScope.launch {
            val prefs = localPrefs.value
            firestoreRepo.ensureUserProfile(
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                languageCode = prefs.language.code,
                lowBandwidthMode = prefs.lowBandwidthMode,
            )
        }
    }

    fun selectBusiness(businessId: String) {
        _selectedBusinessId.value = businessId
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language)
            firestoreRepo.ensureUserProfile(
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                languageCode = language.code,
                lowBandwidthMode = localPrefs.value.lowBandwidthMode,
            )
        }
    }

    fun setLowBandwidthMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setLowBandwidthMode(enabled)
            firestoreRepo.ensureUserProfile(
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                languageCode = localPrefs.value.language.code,
                lowBandwidthMode = enabled,
            )
        }
    }

    fun switchRole(role: UserRole) {
        viewModelScope.launch {
            val result = firestoreRepo.updateUserRole(role)
            _actionBanner.value = result.fold(
                onSuccess = { "Active profile updated to ${role.displayName}" },
                onFailure = { it.localizedMessage ?: "Failed to update role" },
            )
        }
    }

    fun registerBusiness(
        name: String,
        slug: String,
        type: BusinessType,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirrAccount: String,
        cbeAccount: String,
        branchCount: Long,
        onCreated: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.registerBusiness(
                name = name,
                slugInput = slug,
                type = type,
                description = description,
                city = city,
                address = address,
                phone = phone,
                paymentMethods = paymentMethods,
                telebirrAccount = telebirrAccount,
                cbeAccount = cbeAccount,
                branchCount = branchCount,
            )
            res.fold(
                onSuccess = { newId ->
                    _selectedBusinessId.value = newId
                    _actionBanner.value = "Business registered! Next: add categories & publish your QR menu."
                    onCreated()
                },
                onFailure = {
                    _actionBanner.value = it.localizedMessage ?: "Could not register business."
                },
            )
        }
    }

    fun updateBusinessProfile(
        businessId: String,
        name: String,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirrAccount: String,
        cbeAccount: String,
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.updateBusinessProfile(
                businessId = businessId,
                name = name,
                description = description,
                city = city,
                address = address,
                phone = phone,
                paymentMethods = paymentMethods,
                telebirrAccount = telebirrAccount,
                cbeAccount = cbeAccount,
            )
            _actionBanner.value = res.fold(
                onSuccess = { "Business profile saved." },
                onFailure = { it.localizedMessage ?: "Failed to update business profile." },
            )
        }
    }

    fun addCategory(businessId: String, name: String, description: String, currentCount: Int) {
        viewModelScope.launch {
            val res = firestoreRepo.addCategory(businessId, name, description, currentCount.toLong())
            _actionBanner.value = res.fold(
                onSuccess = { "Category \"$name\" added." },
                onFailure = { it.localizedMessage ?: "Failed to add category." },
            )
        }
    }

    fun moveCategory(businessId: String, categories: List<MenuCategory>, index: Int, up: Boolean) {
        val targetIdx = if (up) index - 1 else index + 1
        if (index !in categories.indices || targetIdx !in categories.indices) return
        viewModelScope.launch {
            firestoreRepo.swapCategoryOrder(businessId, categories[index], categories[targetIdx])
        }
    }

    fun deleteCategory(businessId: String, categoryId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteCategory(businessId, categoryId)
            res.onFailure { _actionBanner.value = it.localizedMessage ?: "Failed to delete category." }
        }
    }

    fun addProduct(
        businessId: String,
        categoryId: String,
        name: String,
        description: String,
        priceEtb: Double,
        imageKey: String,
        dietaryTag: String,
        currentCount: Int,
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.addProduct(
                businessId = businessId,
                categoryId = categoryId,
                name = name,
                description = description,
                priceEtb = priceEtb,
                imageKey = imageKey,
                dietaryTag = dietaryTag,
                sortOrder = currentCount.toLong(),
            )
            _actionBanner.value = res.fold(
                onSuccess = { "Added \"$name\" to menu." },
                onFailure = { it.localizedMessage ?: "Failed to add product." },
            )
        }
    }

    fun toggleProductAvailability(businessId: String, product: MenuProduct) {
        viewModelScope.launch {
            val res = firestoreRepo.toggleProductAvailability(businessId, product.id, !product.available)
            res.onFailure { _actionBanner.value = it.localizedMessage ?: "Failed to update availability." }
        }
    }

    fun moveProduct(businessId: String, products: List<MenuProduct>, index: Int, up: Boolean) {
        val targetIdx = if (up) index - 1 else index + 1
        if (index !in products.indices || targetIdx !in products.indices) return
        viewModelScope.launch {
            firestoreRepo.swapProductOrder(businessId, products[index], products[targetIdx])
        }
    }

    fun deleteProduct(businessId: String, productId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteProduct(businessId, productId)
            res.onFailure { _actionBanner.value = it.localizedMessage ?: "Failed to delete product." }
        }
    }

    fun addBranch(
        businessId: String,
        name: String,
        city: String,
        address: String,
        phone: String,
        currentTotalBranches: Long,
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.addBranch(businessId, name, city, address, phone, currentTotalBranches)
            _actionBanner.value = res.fold(
                onSuccess = { "Branch \"$name\" added." },
                onFailure = { it.localizedMessage ?: "Failed to add branch." },
            )
        }
    }

    fun publishMenu(business: Business, categories: List<MenuCategory>, products: List<MenuProduct>, publish: Boolean) {
        viewModelScope.launch {
            val res = firestoreRepo.publishPublicMenu(business, categories, products, publish)
            _actionBanner.value = res.fold(
                onSuccess = {
                    if (publish) "Published to amal.et/m/${business.slug}!"
                    else "Public menu unpublished."
                },
                onFailure = { it.localizedMessage ?: "Failed to publish public menu." },
            )
        }
    }

    fun regenerateQr(business: Business) {
        viewModelScope.launch {
            val res = firestoreRepo.regenerateQrCode(business)
            _actionBanner.value = res.fold(
                onSuccess = { v -> "QR code regenerated (v$v). Old printed links invalidated cleanly." },
                onFailure = { it.localizedMessage ?: "Failed to regenerate QR code." },
            )
        }
    }

    fun simulateOrRecordMenuTraffic(businessId: String, isQrScan: Boolean) {
        viewModelScope.launch {
            firestoreRepo.recordQrScanOrView(businessId, isQrScan)
        }
    }

    fun submitSubscriptionUpgradeRequest(
        business: Business,
        plan: PlanTier,
        method: EthiopianPaymentMethod,
        transactionRef: String,
        amountNote: String,
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.submitSubscriptionRequest(business, plan, method, transactionRef, amountNote)
            _actionBanner.value = res.fold(
                onSuccess = { "Manual verification submitted. Plan upgrades only after admin verification." },
                onFailure = { it.localizedMessage ?: "Failed to submit subscription request." },
            )
        }
    }

    fun downgradePlanToStandard(business: Business) {
        viewModelScope.launch {
            val res = firestoreRepo.downgradeToStandard(business)
            _actionBanner.value = res.fold(
                onSuccess = { "Plan downgraded to STANDARD." },
                onFailure = { it.localizedMessage ?: "Failed to downgrade plan." },
            )
        }
    }

    fun logDirectCustomerPayment(
        businessId: String,
        channel: String,
        customerReference: String,
        amountEtb: Double,
        existingLogs: List<BusinessPaymentVerification>,
    ) {
        val todayKey = AmalLocalization.addisAbabaQuotaDayKey()
        val usedToday = existingLogs.count { it.businessId == businessId && it.quotaDayKey == todayKey }
        viewModelScope.launch {
            val res = firestoreRepo.logDirectCustomerPaymentVerification(
                businessId = businessId,
                channel = channel,
                customerReference = customerReference,
                amountEtb = amountEtb,
                usedFreeTodayCount = usedToday,
                configuredFreeDailyQuota = _dailyFreeVerificationQuota.value,
            )
            _actionBanner.value = res.fold(
                onSuccess = { "Direct payment verification logged for $todayKey (Africa/Addis_Ababa)." },
                onFailure = { it.localizedMessage ?: "Failed to log payment verification." },
            )
        }
    }

    fun adminUpdateApproval(business: Business, status: ApprovalStatus) {
        viewModelScope.launch {
            val res = firestoreRepo.adminUpdateBusinessApproval(business, status)
            _actionBanner.value = res.fold(
                onSuccess = { "Updated ${business.name} to ${status.label}." },
                onFailure = { it.localizedMessage ?: "Admin update failed." },
            )
        }
    }

    fun adminReviewSubscription(request: SubscriptionRequest, approve: Boolean, notes: String) {
        viewModelScope.launch {
            val res = firestoreRepo.adminReviewSubscriptionRequest(request, approve, notes)
            _actionBanner.value = res.fold(
                onSuccess = { if (approve) "Approved ${request.requestedPlan} upgrade." else "Rejected request." },
                onFailure = { it.localizedMessage ?: "Review failed." },
            )
        }
    }

    // --- GEMINI AI ACTIONS ---
    fun selectChatRole(role: AiChatRole) {
        _selectedChatRole.value = role
    }

    fun clearChatHistory() {
        chatHistory.clear()
        _chatMessages.value = emptyList()
        _chatStreamingText.value = null
        _chatError.value = null
    }

    fun sendChatMessage(message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val role = _selectedChatRole.value
        _chatError.value = null
        val userEntry = ChatMessageUi(
            id = "u_${System.nanoTime()}",
            isUser = true,
            text = trimmed,
            roleLabel = "You",
        )
        _chatMessages.value = _chatMessages.value + userEntry
        _chatStreamingText.value = ""

        viewModelScope.launch {
            try {
                var finalReply = ""
                aiRepo.streamChatTurn(role, chatHistory.toList(), trimmed).collect { partial ->
                    finalReply = partial
                    _chatStreamingText.value = partial
                }
                if (finalReply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(finalReply) })
                    _chatMessages.value = _chatMessages.value + ChatMessageUi(
                        id = "m_${System.nanoTime()}",
                        isUser = false,
                        text = finalReply,
                        roleLabel = role.label,
                    )
                } else {
                    _chatError.value = "AI returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatError.value = "AI request timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatError.value = e.localizedMessage ?: "Chat generation failed."
            } finally {
                _chatStreamingText.value = null
            }
        }
    }

    fun generateMenuCopySuggestion(
        businessName: String,
        businessType: String,
        rawDishName: String,
    ) {
        if (rawDishName.isBlank()) {
            _menuAiState.value = AiTaskState.Error("Enter a dish or drink name first.")
            return
        }
        viewModelScope.launch {
            _menuAiState.value = AiTaskState.Loading
            try {
                val langLabel = localPrefs.value.language.name
                val suggestion = aiRepo.generateMenuSuggestion(businessName, businessType, rawDishName, langLabel)
                _menuAiState.value = AiTaskState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                _menuAiState.value = AiTaskState.Error("Menu AI timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Menu AI error", e)
                _menuAiState.value = AiTaskState.Error(e.localizedMessage ?: "Menu AI generation failed.")
            }
        }
    }

    fun runMarketSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _searchAiState.value = AiTaskState.Loading
            try {
                val answer = aiRepo.searchMarketIntel(trimmed)
                _searchAiState.value = AiTaskState.Success(answer)
            } catch (e: TimeoutCancellationException) {
                _searchAiState.value = AiTaskState.Error("Search grounding timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search grounding failed", e)
                _searchAiState.value = AiTaskState.Error(e.localizedMessage ?: "Search grounding failed.")
            }
        }
    }

    fun runDeepStrategicThinking(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _deepThinkingState.value = AiTaskState.Loading
            try {
                var finalResult = ""
                aiRepo.streamDeepThinkingAnalysis(trimmed).collect { partial ->
                    finalResult = partial
                    _deepThinkingState.value = AiTaskState.Streaming(partial)
                }
                if (finalResult.isNotBlank()) {
                    _deepThinkingState.value = AiTaskState.Success(finalResult)
                } else {
                    _deepThinkingState.value = AiTaskState.Error("Deep thinking returned an empty result.")
                }
            } catch (e: TimeoutCancellationException) {
                _deepThinkingState.value = AiTaskState.Error("Deep reasoning timed out. Please refine your prompt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep thinking failed", e)
                _deepThinkingState.value = AiTaskState.Error(e.localizedMessage ?: "Deep reasoning failed.")
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<AmalUiState<T>> =
        this.map<T, AmalUiState<T>> { AmalUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error in $label", rootError)
                emit(AmalUiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AmalUiState.Loading,
            )

    private companion object {
        const val TAG = "AmalViewModel"
    }
}
