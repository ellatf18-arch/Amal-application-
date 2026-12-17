package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.AmalLocalization
import com.example.core.OperationType
import com.example.core.handleFirestoreError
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
import com.example.data.model.PublicMenuItem
import com.example.data.model.PublicMenuSnapshot
import com.example.data.model.SubscriptionRequest
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.toUrlSlug
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AmalFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun <T> safeSnapshotsFlow(
        path: String,
        uid: String,
        flowProducer: () -> Flow<T>,
    ): Flow<T> = flow {
        if (uid.isBlank()) throw IllegalStateException("Missing authenticated user ID.")
        emitAll(
            flowProducer().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> = safeSnapshotsFlow("users/$uid", uid) {
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        languageCode: String,
        lowBandwidthMode: Boolean,
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users") {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid)
        val existing = ref.get().await()
        if (!existing.exists()) {
            val safeName = displayName.trim().take(100).ifBlank { "AMAL Partner" }
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to email.trim().take(150),
                "role" to UserRole.BUSINESS_OWNER.name,
                "preferredLanguage" to languageCode.takeIf { it in listOf("en", "am", "om") }.orEmpty().ifBlank { "en" },
                "lowBandwidthMode" to lowBandwidthMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
        } else {
            ref.update(
                mapOf(
                    "preferredLanguage" to languageCode.takeIf { it in listOf("en", "am", "om") }.orEmpty().ifBlank { "en" },
                    "lowBandwidthMode" to lowBandwidthMode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun updateUserRole(role: UserRole): Result<Unit> {
        val safeRole = if (role == UserRole.CUSTOMER || role == UserRole.BUSINESS_OWNER) {
            role
        } else {
            UserRole.BUSINESS_OWNER
        }
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return runCatchingFirestore(OperationType.UPDATE, "users/$uid") {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).update(
                mapOf(
                    "role" to safeRole.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    // --- BUSINESSES ---
    fun observeOwnerBusinesses(uid: String): Flow<List<Business>> = safeSnapshotsFlow("businesses", uid) {
        db.collection("businesses")
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun registerBusiness(
        name: String,
        slugInput: String,
        type: BusinessType,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirrAccount: String,
        cbeAccount: String,
        branchCount: Long,
    ): Result<String> {
        val cleanName = name.trim().take(80)
        require(cleanName.length >= 2) { "Business name must be at least 2 characters." }
        val slug = slugInput.ifBlank { cleanName }.toUrlSlug()
        val cleanCity = city.trim().take(80).ifBlank { "Jimma, Oromia" }
        require(cleanCity.length >= 2) { "City must be at least 2 characters." }

        return runCatchingFirestore(OperationType.CREATE, "businesses") {
            val uid = requireUserId()
            val docRef = db.collection("businesses").document()
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "slug" to slug,
                "businessType" to type.name,
                "description" to description.trim().take(500),
                "city" to cleanCity,
                "address" to address.trim().take(200),
                "phone" to phone.trim().take(40),
                "paymentMethods" to paymentMethods.take(6),
                "telebirrAccount" to telebirrAccount.trim().take(60),
                "cbeAccount" to cbeAccount.trim().take(60),
                "planTier" to PlanTier.STANDARD.firestoreValue,
                "approvalStatus" to ApprovalStatus.APPROVED.name,
                "menuPublished" to false,
                "qrVersion" to 1L,
                "menuViewsCount" to 0L,
                "qrScansCount" to 0L,
                "primaryBrandColor" to "#0F3D2E",
                "branchCount" to branchCount.coerceIn(1L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            writeAuditLogInternal(
                actorUid = uid,
                businessId = docRef.id,
                action = "BUSINESS_REGISTERED",
                targetType = "BUSINESS",
                targetId = docRef.id,
                summary = "Registered $cleanName ($slug) in $cleanCity",
            )
            docRef.id
        }
    }

    suspend fun updateBusinessProfile(
        businessId: String,
        name: String,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirrAccount: String,
        cbeAccount: String,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "businesses/$businessId") {
        val uid = requireUserId()
        require(businessId.isNotBlank()) { "Business ID required." }
        val cleanName = name.trim().take(80)
        require(cleanName.length >= 2) { "Business name must be at least 2 characters." }
        val cleanCity = city.trim().take(80).ifBlank { "Jimma, Oromia" }
        db.collection("businesses").document(businessId).update(
            mapOf(
                "name" to cleanName,
                "description" to description.trim().take(500),
                "city" to cleanCity,
                "address" to address.trim().take(200),
                "phone" to phone.trim().take(40),
                "paymentMethods" to paymentMethods.take(6),
                "telebirrAccount" to telebirrAccount.trim().take(60),
                "cbeAccount" to cbeAccount.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            actorUid = uid,
            businessId = businessId,
            action = "BUSINESS_PROFILE_UPDATED",
            targetType = "BUSINESS",
            targetId = businessId,
            summary = "Updated profile & payment channels for $cleanName",
        )
    }

    suspend fun recordQrScanOrView(businessId: String, isQrScan: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "businesses/$businessId") {
            requireUserId()
            val field = if (isQrScan) "qrScansCount" else "menuViewsCount"
            db.collection("businesses").document(businessId).update(
                mapOf(
                    field to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    suspend fun regenerateQrCode(business: Business): Result<Long> =
        runCatchingFirestore(OperationType.UPDATE, "businesses/${business.id}") {
            val uid = requireUserId()
            val nextVersion = (business.qrVersion + 1L).coerceAtMost(9999L)
            db.collection("businesses").document(business.id).update(
                mapOf(
                    "qrVersion" to nextVersion,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val publicRef = db.collection("public_menus").document(business.slug)
            val publicSnap = publicRef.get().await()
            if (publicSnap.exists()) {
                publicRef.update(
                    mapOf(
                        "qrVersion" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            writeAuditLogInternal(
                actorUid = uid,
                businessId = business.id,
                action = "QR_REGENERATED",
                targetType = "BUSINESS",
                targetId = business.id,
                summary = "Regenerated QR code v$nextVersion for ${business.slug}",
            )
            nextVersion
        }

    // --- CATEGORIES ---
    fun observeCategories(uid: String, businessId: String): Flow<List<MenuCategory>> =
        safeSnapshotsFlow("businesses/$businessId/categories", uid) {
            db.collection("businesses").document(businessId).collection("categories")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MenuCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
        }

    suspend fun addCategory(
        businessId: String,
        name: String,
        description: String,
        sortOrder: Long,
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "businesses/$businessId/categories") {
        val uid = requireUserId()
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
        val ref = db.collection("businesses").document(businessId).collection("categories").document()
        ref.set(
            mapOf(
                "ownerId" to uid,
                "businessId" to businessId,
                "name" to cleanName,
                "description" to description.trim().take(200),
                "sortOrder" to sortOrder.coerceIn(0L, 10000L),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun swapCategoryOrder(
        businessId: String,
        first: MenuCategory,
        second: MenuCategory,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "businesses/$businessId/categories") {
        requireUserId()
        val batch = db.batch()
        val col = db.collection("businesses").document(businessId).collection("categories")
        batch.update(col.document(first.id), mapOf("sortOrder" to second.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
        batch.update(col.document(second.id), mapOf("sortOrder" to first.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    suspend fun deleteCategory(businessId: String, categoryId: String): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "businesses/$businessId/categories/$categoryId") {
            requireUserId()
            db.collection("businesses").document(businessId).collection("categories").document(categoryId).delete().await()
        }

    // --- PRODUCTS ---
    fun observeProducts(uid: String, businessId: String): Flow<List<MenuProduct>> =
        safeSnapshotsFlow("businesses/$businessId/products", uid) {
            db.collection("businesses").document(businessId).collection("products")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MenuProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
        }

    suspend fun addProduct(
        businessId: String,
        categoryId: String,
        name: String,
        description: String,
        priceEtb: Double,
        imageKey: String,
        dietaryTag: String,
        sortOrder: Long,
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "businesses/$businessId/products") {
        val uid = requireUserId()
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Product name cannot be empty." }
        require(priceEtb >= 0.0) { "Price must be zero or positive." }
        val ref = db.collection("businesses").document(businessId).collection("products").document()
        ref.set(
            mapOf(
                "ownerId" to uid,
                "businessId" to businessId,
                "categoryId" to categoryId,
                "name" to cleanName,
                "description" to description.trim().take(400),
                "priceEtb" to priceEtb.coerceIn(0.0, 1_000_000.0),
                "available" to true,
                "sortOrder" to sortOrder.coerceIn(0L, 10000L),
                "imageKey" to imageKey.trim().take(300),
                "dietaryTag" to dietaryTag.trim().take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun toggleProductAvailability(
        businessId: String,
        productId: String,
        available: Boolean,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "businesses/$businessId/products/$productId") {
        requireUserId()
        db.collection("businesses").document(businessId).collection("products").document(productId)
            .update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun swapProductOrder(
        businessId: String,
        first: MenuProduct,
        second: MenuProduct,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "businesses/$businessId/products") {
        requireUserId()
        val batch = db.batch()
        val col = db.collection("businesses").document(businessId).collection("products")
        batch.update(col.document(first.id), mapOf("sortOrder" to second.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
        batch.update(col.document(second.id), mapOf("sortOrder" to first.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    suspend fun deleteProduct(businessId: String, productId: String): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "businesses/$businessId/products/$productId") {
            requireUserId()
            db.collection("businesses").document(businessId).collection("products").document(productId).delete().await()
        }

    // --- BRANCHES ---
    fun observeBranches(uid: String, businessId: String): Flow<List<BusinessBranch>> =
        safeSnapshotsFlow("businesses/$businessId/branches", uid) {
            db.collection("businesses").document(businessId).collection("branches")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BusinessBranch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        }

    suspend fun addBranch(
        businessId: String,
        name: String,
        city: String,
        address: String,
        phone: String,
        currentTotalBranches: Long,
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "businesses/$businessId/branches") {
        val uid = requireUserId()
        val cleanName = name.trim().take(80)
        require(cleanName.length >= 2) { "Branch name must be at least 2 characters." }
        val ref = db.collection("businesses").document(businessId).collection("branches").document()
        ref.set(
            mapOf(
                "ownerId" to uid,
                "businessId" to businessId,
                "name" to cleanName,
                "city" to city.trim().take(80).ifBlank { "Jimma, Oromia" },
                "address" to address.trim().take(200),
                "phone" to phone.trim().take(40),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        db.collection("businesses").document(businessId).update(
            mapOf(
                "branchCount" to (currentTotalBranches + 1L).coerceIn(1L, 100L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- PUBLIC MENU PUBLISHING (SANITIZED NON-PII SNAPSHOT) ---
    suspend fun publishPublicMenu(
        business: Business,
        categories: List<MenuCategory>,
        products: List<MenuProduct>,
        publish: Boolean,
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "public_menus/${business.slug}") {
        val uid = requireUserId()
        val catNames = categories.associate { it.id to it.name }
        val publicItems = products.take(100).map { product ->
            PublicMenuItem(
                categoryName = catNames[product.categoryId] ?: "Specials",
                name = product.name,
                description = product.description,
                priceEtb = product.priceEtb,
                available = product.available,
                imageKey = product.imageKey,
                dietaryTag = product.dietaryTag,
            ).toMap()
        }

        val publicRef = db.collection("public_menus").document(business.slug)
        val existingSnap = publicRef.get().await()
        if (!existingSnap.exists()) {
            publicRef.set(
                mapOf(
                    "ownerId" to uid,
                    "businessId" to business.id,
                    "slug" to business.slug,
                    "businessName" to business.name,
                    "businessType" to business.businessType,
                    "description" to business.description,
                    "city" to business.city,
                    "address" to business.address,
                    "contactPhone" to business.phone,
                    "paymentMethods" to business.paymentMethods.take(6),
                    "published" to publish,
                    "qrVersion" to business.qrVersion,
                    "items" to publicItems,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            publicRef.update(
                mapOf(
                    "businessName" to business.name,
                    "businessType" to business.businessType,
                    "description" to business.description,
                    "city" to business.city,
                    "address" to business.address,
                    "contactPhone" to business.phone,
                    "paymentMethods" to business.paymentMethods.take(6),
                    "published" to publish,
                    "qrVersion" to business.qrVersion,
                    "items" to publicItems,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

        db.collection("businesses").document(business.id).update(
            mapOf(
                "menuPublished" to publish,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()

        writeAuditLogInternal(
            actorUid = uid,
            businessId = business.id,
            action = if (publish) "MENU_PUBLISHED" else "MENU_UNPUBLISHED",
            targetType = "PUBLIC_MENU",
            targetId = business.slug,
            summary = if (publish) "Published amal.et/m/${business.slug} (${publicItems.size} items)" else "Unpublished ${business.slug}",
        )
    }

    fun observePublishedPublicMenus(uid: String): Flow<List<PublicMenuSnapshot>> =
        safeSnapshotsFlow("public_menus", uid) {
            db.collection("public_menus")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicMenuSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        }

    // --- SUBSCRIPTION REQUESTS (MANUAL ETHIOPIAN BANK VERIFICATION) ---
    fun observeOwnerSubscriptionRequests(uid: String): Flow<List<SubscriptionRequest>> =
        safeSnapshotsFlow("subscription_requests", uid) {
            db.collection("subscription_requests")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun submitSubscriptionRequest(
        business: Business,
        requestedPlan: PlanTier,
        paymentMethod: EthiopianPaymentMethod,
        transactionRef: String,
        amountNote: String,
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "subscription_requests") {
        val uid = requireUserId()
        val cleanRef = transactionRef.trim().take(80)
        require(cleanRef.length >= 3) { "Transaction reference must be at least 3 characters." }
        val docRef = db.collection("subscription_requests").document()
        docRef.set(
            mapOf(
                "ownerId" to uid,
                "businessId" to business.id,
                "businessName" to business.name,
                "requestedPlan" to requestedPlan.firestoreValue,
                "paymentMethod" to paymentMethod.name,
                "transactionRef" to cleanRef,
                "amountNote" to amountNote.trim().take(80),
                "status" to VerificationStatus.PENDING_VERIFICATION.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            actorUid = uid,
            businessId = business.id,
            action = "SUBSCRIPTION_REQUEST_SUBMITTED",
            targetType = "SUBSCRIPTION_REQUEST",
            targetId = docRef.id,
            summary = "Submitted manual ${requestedPlan.title} verification (${paymentMethod.label}: $cleanRef)",
        )
    }

    suspend fun downgradeToStandard(business: Business): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "businesses/${business.id}") {
            val uid = requireUserId()
            db.collection("businesses").document(business.id).update(
                mapOf(
                    "planTier" to PlanTier.STANDARD.firestoreValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLogInternal(
                actorUid = uid,
                businessId = business.id,
                action = "PLAN_DOWNGRADED",
                targetType = "BUSINESS",
                targetId = business.id,
                summary = "Downgraded ${business.name} to STANDARD",
            )
        }

    // --- AMAL PAY DIRECT PAYMENT VERIFICATION SUPPORT ---
    fun observeOwnerPaymentVerifications(uid: String): Flow<List<BusinessPaymentVerification>> =
        safeSnapshotsFlow("payment_verifications", uid) {
            db.collection("payment_verifications")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BusinessPaymentVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun logDirectCustomerPaymentVerification(
        businessId: String,
        channel: String,
        customerReference: String,
        amountEtb: Double,
        usedFreeTodayCount: Int,
        configuredFreeDailyQuota: Int,
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "payment_verifications") {
        val uid = requireUserId()
        val cleanRef = customerReference.trim().take(80)
        require(cleanRef.length >= 2) { "Reference must be at least 2 characters." }
        val dayKey = AmalLocalization.addisAbabaQuotaDayKey()
        val tierUsed = if (usedFreeTodayCount < configuredFreeDailyQuota) "FREE_DAILY_QUOTA" else "PAID_QUOTA"
        val ref = db.collection("payment_verifications").document()
        ref.set(
            mapOf(
                "ownerId" to uid,
                "businessId" to businessId,
                "channel" to channel,
                "customerReference" to cleanRef,
                "amountEtb" to amountEtb.coerceIn(0.0, 10_000_000.0),
                "quotaDayKey" to dayKey,
                "tierUsed" to tierUsed,
                "status" to "VERIFIED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- AUDIT LOGS ---
    fun observeOwnerAuditLogs(uid: String): Flow<List<AuditLogEntry>> =
        safeSnapshotsFlow("audit_logs", uid) {
            db.collection("audit_logs")
                .whereEqualTo("actorUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    private suspend fun writeAuditLogInternal(
        actorUid: String,
        businessId: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String,
    ) {
        val logRef = db.collection("audit_logs").document()
        logRef.set(
            mapOf(
                "actorUid" to actorUid,
                "businessId" to businessId,
                "action" to action.take(80),
                "targetType" to targetType.take(40),
                "targetId" to targetId.take(128),
                "summary" to summary.take(240),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- PLATFORM ADMIN OPERATIONS (VERIFIED ADMIN ONLY) ---
    fun observeAdminAllBusinesses(uid: String): Flow<List<Business>> =
        safeSnapshotsFlow("businesses_admin", uid) {
            db.collection("businesses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAdminSubscriptionRequests(uid: String): Flow<List<SubscriptionRequest>> =
        safeSnapshotsFlow("subscription_requests_admin", uid) {
            db.collection("subscription_requests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun adminUpdateBusinessApproval(
        business: Business,
        newStatus: ApprovalStatus,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "businesses/${business.id}") {
        val adminUid = requireUserId()
        db.collection("businesses").document(business.id).update(
            mapOf(
                "approvalStatus" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            actorUid = adminUid,
            businessId = business.id,
            action = "ADMIN_BUSINESS_${newStatus.name}",
            targetType = "BUSINESS",
            targetId = business.id,
            summary = "Admin updated ${business.name} status to ${newStatus.label}",
        )
    }

    suspend fun adminReviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        notes: String,
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "subscription_requests/${request.id}") {
        val adminUid = requireUserId()
        require(request.ownerId != adminUid) {
            "Compliance policy: Platform administrators cannot approve or review their own payment."
        }
        val nextStatus = if (approve) VerificationStatus.APPROVED.name else VerificationStatus.REJECTED.name
        db.collection("subscription_requests").document(request.id).update(
            mapOf(
                "status" to nextStatus,
                "reviewedByUid" to adminUid,
                "reviewNotes" to notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        if (approve) {
            db.collection("businesses").document(request.businessId).update(
                mapOf(
                    "planTier" to request.requestedPlan,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        writeAuditLogInternal(
            actorUid = adminUid,
            businessId = request.businessId,
            action = "ADMIN_SUBSCRIPTION_$nextStatus",
            targetType = "SUBSCRIPTION_REQUEST",
            targetId = request.id,
            summary = "Admin $nextStatus ${request.requestedPlan} for ${request.businessName}",
        )
    }

    private suspend inline fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> T,
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
