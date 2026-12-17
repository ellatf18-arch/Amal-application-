package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface AmalUiState<out T> {
    data object Loading : AmalUiState<Nothing>
    data class Success<T>(val data: T) : AmalUiState<T>
    data class Error(val message: String) : AmalUiState<Nothing>
}

enum class UserRole(val displayName: String) {
    BUSINESS_OWNER("Business Owner"),
    CUSTOMER("Customer"),
    RESTAURANT_MANAGER("Restaurant Manager"),
    HOTEL_MANAGER("Hotel Manager"),
    EMPLOYEE("Employee / Staff"),
    DELIVERY("Delivery Partner"),
    PLATFORM_ADMIN("Platform Administrator"),
    SUPPORT("Support Specialist");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: BUSINESS_OWNER
    }
}

enum class BusinessType(val label: String) {
    RESTAURANT("Restaurant"),
    HOTEL("Hotel"),
    CAFE("Coffee House / Café"),
    JUICE_SHOP("Juice Shop"),
    FAST_FOOD("Fast Food"),
    BAKERY("Bakery"),
    TRADITIONAL("Traditional Ethiopian"),
    COMBO("Hotel, Restaurant & Café");

    companion object {
        fun fromRaw(raw: String?): BusinessType =
            entries.firstOrNull { it.name == raw } ?: CAFE
    }
}

enum class PlanTier(val title: String, val subtitle: String) {
    STANDARD("STANDARD", "Digital Business Presence — Menu + QR MVP"),
    PREMIUM("PREMIUM", "Customer Growth & Sales — Ordering, Loyalty & Analytics"),
    PREMIUM_PLUS("PREMIUM++", "Complete Business Operating System — Multi-Branch, Hotel & AI");

    val firestoreValue: String
        get() = when (this) {
            STANDARD -> "STANDARD"
            PREMIUM -> "PREMIUM"
            PREMIUM_PLUS -> "PREMIUM_PLUS"
        }

    companion object {
        fun fromRaw(raw: String?): PlanTier = when (raw) {
            "PREMIUM" -> PREMIUM
            "PREMIUM_PLUS" -> PREMIUM_PLUS
            else -> STANDARD
        }
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: APPROVED
    }
}

enum class EthiopianPaymentMethod(val label: String) {
    TELEBIRR("Telebirr"),
    CBE_BIRR("CBE Birr"),
    CBE_BANK("Commercial Bank of Ethiopia"),
    OTHER_ETHIOPIAN_BANK("Other Ethiopian Bank");

    companion object {
        fun fromRaw(raw: String?): EthiopianPaymentMethod =
            entries.firstOrNull { it.name == raw } ?: TELEBIRR
    }
}

enum class VerificationStatus(val label: String) {
    PENDING_VERIFICATION("Pending Verification"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_VERIFICATION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.BUSINESS_OWNER.name,
    val preferredLanguage: String = "en",
    val lowBandwidthMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val slug: String = "",
    val businessType: String = BusinessType.CAFE.name,
    val description: String = "",
    val city: String = "Jimma, Oromia",
    val address: String = "",
    val phone: String = "",
    val paymentMethods: List<String> = listOf("Telebirr", "CBE Birr"),
    val telebirrAccount: String = "",
    val cbeAccount: String = "",
    val planTier: String = "STANDARD",
    val approvalStatus: String = "APPROVED",
    val menuPublished: Boolean = false,
    val qrVersion: Long = 1L,
    val menuViewsCount: Long = 0L,
    val qrScansCount: Long = 0L,
    val primaryBrandColor: String = "#0F3D2E",
    val branchCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val publicMenuUrl: String get() = "https://amal.et/m/$slug?v=$qrVersion"
}

@Keep
@IgnoreExtraProperties
data class MenuCategory(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val name: String = "",
    val description: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MenuProduct(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val categoryId: String = "",
    val name: String = "",
    val description: String = "",
    val priceEtb: Double = 0.0,
    val available: Boolean = true,
    val sortOrder: Long = 0L,
    val imageKey: String = "coffee",
    val dietaryTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BusinessBranch(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val name: String = "",
    val city: String = "Jimma, Oromia",
    val address: String = "",
    val phone: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicMenuItem(
    val categoryName: String = "",
    val name: String = "",
    val description: String = "",
    val priceEtb: Double = 0.0,
    val available: Boolean = true,
    val imageKey: String = "coffee",
    val dietaryTag: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "categoryName" to categoryName,
        "name" to name,
        "description" to description,
        "priceEtb" to priceEtb,
        "available" to available,
        "imageKey" to imageKey,
        "dietaryTag" to dietaryTag,
    )
}

@Keep
@IgnoreExtraProperties
data class PublicMenuSnapshot(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val slug: String = "",
    val businessName: String = "",
    val businessType: String = BusinessType.CAFE.name,
    val description: String = "",
    val city: String = "",
    val address: String = "",
    val contactPhone: String = "",
    val paymentMethods: List<String> = emptyList(),
    val published: Boolean = false,
    val qrVersion: Long = 1L,
    val items: List<Map<String, Any?>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedItems(): List<PublicMenuItem> = items.map { map ->
        PublicMenuItem(
            categoryName = map["categoryName"] as? String ?: "",
            name = map["name"] as? String ?: "",
            description = map["description"] as? String ?: "",
            priceEtb = (map["priceEtb"] as? Number)?.toDouble() ?: 0.0,
            available = map["available"] as? Boolean ?: true,
            imageKey = map["imageKey"] as? String ?: "coffee",
            dietaryTag = map["dietaryTag"] as? String ?: "",
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionRequest(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val businessName: String = "",
    val requestedPlan: String = "PREMIUM",
    val paymentMethod: String = EthiopianPaymentMethod.TELEBIRR.name,
    val transactionRef: String = "",
    val amountNote: String = "",
    val status: String = VerificationStatus.PENDING_VERIFICATION.name,
    val reviewedByUid: String = "",
    val reviewNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BusinessPaymentVerification(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String = "",
    val channel: String = "TELEBIRR",
    val customerReference: String = "",
    val amountEtb: Double = 0.0,
    val quotaDayKey: String = "",
    val tierUsed: String = "FREE_DAILY_QUOTA",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val businessId: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

fun String.toUrlSlug(): String =
    lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(48)
        .ifBlank { "amal-business" }

fun serverNow(): FieldValue = FieldValue.serverTimestamp()
