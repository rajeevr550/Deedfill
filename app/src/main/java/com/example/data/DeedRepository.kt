package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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
import java.net.URI

class DeedRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your deeds.")

    fun observeDeeds(userId: String): Flow<List<RegisteredDeed>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/deeds"
        emitAll(
            db.collection("users").document(userId).collection("deeds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RegisteredDeed::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTemplates(userId: String): Flow<List<PortalTemplate>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/portal_templates"
        emitAll(
            db.collection("users").document(userId).collection("portal_templates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PortalTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveDeed(deed: RegisteredDeed): Result<String> {
        val isNew = deed.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/deeds"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("deeds")
            val docRef = if (isNew) col.document() else col.document(deed.id)
            docPath = docRef.path
            if (isNew) {
                docRef.set(deed.toCreateMap()).await()
            } else {
                docRef.update(deed.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isNew) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteDeed(deedId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/deeds/$deedId"
        return try {
            val uid = requireUserId()
            require(deedId.isNotBlank()) { "Deed ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("deeds").document(deedId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTemplate(template: PortalTemplate): Result<String> {
        val isNew = template.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/portal_templates"
        return try {
            val uid = requireUserId()
            val normalizedUrl = normalizeHttpUrl(template.url)
                ?: throw IllegalArgumentException("URL must start with http:// or https://")
            val domain = extractDomain(normalizedUrl)
            require(domain.isNotBlank()) { "Invalid website URL" }
            require(template.name.trim().isNotEmpty()) { "Template name is required" }

            val prepared = template.copy(url = normalizedUrl, domain = domain)
            val col = db.collection("users").document(uid).collection("portal_templates")
            val docRef = if (isNew) col.document() else col.document(template.id)
            docPath = docRef.path
            if (isNew) {
                docRef.set(prepared.toCreateMap()).await()
            } else {
                docRef.update(prepared.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isNew) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteTemplate(templateId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/portal_templates/$templateId"
        return try {
            val uid = requireUserId()
            require(templateId.isNotBlank()) { "Template ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("portal_templates").document(templateId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun normalizeHttpUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"
            return try {
                val uri = URI(candidate)
                val scheme = uri.scheme?.lowercase()
                if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                    uri.toString()
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

        fun extractDomain(url: String): String = try {
            URI(url).host?.lowercase()?.removePrefix("www.") ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
