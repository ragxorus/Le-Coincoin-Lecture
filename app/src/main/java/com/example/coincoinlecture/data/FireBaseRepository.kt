package com.example.coincoinlecture.data

import android.util.Log
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.ChatMessage
import com.example.coincoinlecture.model.Group
import com.example.coincoinlecture.model.GroupLoan
import com.example.coincoinlecture.model.House
import com.example.coincoinlecture.model.Member
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.util.UUID

class FireBaseRepository(
    private val auth: AuthRepository
) {
    private val db = Firebase.firestore

    //renvoie l'id de l'utilisateur connecte
    fun userId(): String = auth.currentUserId ?: throw IllegalStateException("Not connected")

    //renvoie l'email de l'utilisateur connecte
    fun userEmail(): String = auth.currentUserEmail ?: throw IllegalStateException("Not connected")

    //ajoute un nouvelle utilisateur dans la collections Users de la DB
    suspend fun newUser(pseudo: String) {
        val user = hashMapOf(
            "pseudo" to pseudo
        )
        db.collection("Users").document(userId())
            .set(user).await()
    }

    //vérifie si l'utilisateur connecte existe dans la DB
    suspend fun userExist(): Boolean =
        db.collection("Users").document(userId())
            .get()
            .await()
            .exists()

    suspend fun pseudoExists(pseudo: String): Boolean =
        !db.collection("Users")
            .whereEqualTo("pseudo", pseudo)
            .limit(1)
            .get()
            .await()
            .isEmpty

    suspend fun userPseudo(): String? =
        db.collection("Users").document(userId())
            .get()
            .await()
            .getString("pseudo")

    // ---------------------------------------------------------------- LIVRES

    private fun booksCollection() =
        db.collection("Users").document(userId()).collection("Books")

    //ajoute un nouveau livre dans la sous collections Books de l'utilisateur connecte
    suspend fun newBook(b: Book) {
        val book = hashMapOf(
            "isbn" to b.isbn,
            "title" to b.title,
            "author" to b.author,
            "cover" to b.cover,
            "tags" to b.tags
        )
        booksCollection().add(book).await()
    }

    suspend fun updateTags(id: String, tags: List<String>) {
        booksCollection().document(id).update("tags", tags).await()
    }

    suspend fun deleteBook(id: String) {
        booksCollection().document(id).delete().await()
    }

//    //marque un livre comme prêté à un membre d'un groupe
//    suspend fun lendBook(bookId: String, lender: String, borrower: String, maxDays: Int?) {
//        val today = LocalDate.now()
//        val data = hashMapOf<String, Any?>(
//            "lender" to lender,
//            "borrower" to borrower,
//            "startDate" to today.toString(),
//            "endDate" to maxDays?.let { today.plusDays(it.toLong()).toString() },
//            "maxDays" to maxDays
//        )
//        booksCollection().document(bookId).update(data).await()
//    }
//
//    //le livre est rendu : on efface les infos de prêt
//    suspend fun returnBook(bookId: String) {
//        val data = hashMapOf<String, Any?>(
//            "lender" to null,
//            "borrower" to null,
//            "startDate" to null,
//            "endDate" to null,
//            "maxDays" to null
//        )
//        booksCollection().document(bookId).update(data).await()
//    }

    private fun DocumentSnapshot.toBook() = Book(
        id = id,
        isbn = getString("isbn") ?: "",
        title = getString("title") ?: "",
        author = getString("author") ?: "",
        cover = getString("cover") ?: "",
        tags = (get("tags") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        categoryId = getString("categoryId")
    )

    fun booksFlow(uid: String): Flow<List<Book>> = callbackFlow {
        val registration = db.collection("Users").document(uid)
            .collection("Books")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.toBook() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

//    suspend fun updateBookLoan(
//        bookId: String,
//        lender: String?,
//        borrower: String?,
//        startDate: LocalDate?,
//        maxDays: Int?
//    ) {
//        val changes = hashMapOf<String, Any?>(
//            "lender" to lender,
//            "borrower" to borrower,
//            "startDate" to startDate?.toString(),   // même format que newBook
//            "maxDays" to maxDays
//        )
//        db.collection("Users").document(userId())
//            .collection("Books").document(bookId)
//            .update(changes)
//            .await()
//    }
    // --------------------------------------------------------------- GROUPES
    // Les groupes sont dans la collection racine "Groups" pour pouvoir être partagés.
    // Champs : name, ownerId, memberUids (comptes qui ont rejoint), members (liste de {id, name, uid}).

    private val groups = db.collection("Groups")

    private fun parseMembers(raw: Any?): List<Member> =
        (raw as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            Member(
                id = m["id"] as? String ?: return@mapNotNull null,
                name = m["name"] as? String ?: "",
                uid = m["uid"] as? String
            )
        } ?: emptyList()

    private fun DocumentSnapshot.toGroup() = Group(
        id = id,
        name = getString("name") ?: "",
        ownerId = getString("ownerId") ?: "",
        members = parseMembers(get("members"))
    )

    suspend fun newGroup(name: String, memberNames: List<String>) {
        val members = memberNames.map { Member(id = UUID.randomUUID().toString(), name = it) }
        val data = hashMapOf(
            "name" to name,
            "ownerId" to userId(),
            "memberUids" to listOf(userId()),
            "members" to members.map { it.toMap() }
        )
        groups.add(data).await()
    }

    suspend fun deleteGroup(id: String) {
        groups.document(id).delete().await()
    }

    suspend fun addMember(groupId: String, name: String) {
        val member = Member(id = UUID.randomUUID().toString(), name = name)
        groups.document(groupId)
            .update("members", FieldValue.arrayUnion(member.toMap()))
            .await()
    }

    suspend fun removeMember(groupId: String, member: Member) {
        groups.document(groupId)
            .update("members", FieldValue.arrayRemove(member.toMap()))
            .await()
    }

    //charge un groupe à partir de son id (utilisé quand on ouvre un lien d'invitation)
    suspend fun getGroup(groupId: String): Group? {
        val snap = groups.document(groupId).get().await()
        return if (snap.exists()) snap.toGroup() else null
    }

    //"je suis cette personne" : lie le compte connecté à un membre du groupe
    suspend fun claimMember(groupId: String, memberId: String) {
        val uid = userId()
        val ref = groups.document(groupId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (!snap.exists()) fail("Ce groupe n'existe plus")
            val members = parseMembers(snap.get("members"))
            if (members.any { it.uid == uid }) fail("Tu es déjà assigné à quelqu'un dans ce groupe")
            val target =
                members.firstOrNull { it.id == memberId } ?: fail("Cette personne n'existe plus")
            if (target.uid != null) fail("Quelqu'un s'est déjà assigné à ${target.name}")

            val updated = members.map { if (it.id == memberId) it.copy(uid = uid) else it }
            tx.update(
                ref,
                mapOf<String, Any>(
                    "members" to updated.map { it.toMap() },
                    "memberUids" to FieldValue.arrayUnion(uid)
                )
            )
            null
        }.await()
    }

    private fun fail(message: String): Nothing =
        throw FirebaseFirestoreException(
            message,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION
        )

    //tous les groupes dont l'utilisateur fait partie
    fun groupsFlow(uid: String): Flow<List<Group>> = callbackFlow {
        val registration = groups
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.toGroup() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    // ------------------------------------------------ PRÊTS PARTAGÉS (collection "Loans")
    // Un document par livre prêté, avec pour id l'id du livre. Visible par tous les membres du groupe.

    private val loans = db.collection("Loans")

    suspend fun createLoan(
        book: Book,
        groupId: String,
        ownerName: String,
        member: Member,
        maxDays: Int?
    ) {
        val today = LocalDate.now()
        val data = hashMapOf<String, Any?>(
            "groupId" to groupId,
            "ownerUid" to userId(),
            "ownerName" to ownerName,
            "borrowerMemberId" to member.id,
            "borrowerName" to member.name,
            "startDate" to today.toString(),
            "endDate" to maxDays?.let { today.plusDays(it.toLong()).toString() },
            "maxDays" to maxDays
        )
        loans.document(book.id).set(data).await()
    }

    //le livre est rendu (ou supprimé) : on retire le prêt partagé
    suspend fun returnLoan(bookId: String) {
        loans.document(bookId).delete().await()
    }

    private fun DocumentSnapshot.toGroupLoan() = GroupLoan(
        id = id,
        groupId = getString("groupId") ?: "",
        ownerUid = getString("ownerUid") ?: "",
        ownerName = getString("ownerName") ?: "",
        borrowerMemberId = getString("borrowerMemberId") ?: "",
        borrowerName = getString("borrowerName") ?: "",
        startDate = getString("startDate")?.let(LocalDate::parse),
        endDate = getString("endDate")?.let(LocalDate::parse),
        maxDays = getLong("maxDays")?.toInt()
    )

    private fun loansOfGroup(groupId: String): Flow<List<GroupLoan>> = callbackFlow {
        val registration = loans
            .whereEqualTo("groupId", groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.toGroupLoan() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }.catch { e ->
        Log.e("FireBaseRepository", "Erreur lecture des prêts du groupe $groupId", e)
        emit(emptyList())
    }

    suspend fun bookOfLoan(loan: GroupLoan): Book? {
        val snap = db.collection("Users").document(loan.ownerUid)
            .collection("Books").document(loan.id)
            .get()
            .await()
        return if (snap.exists()) snap.toBook() else null
    }

    //tous les prêts de tous mes groupes
    fun loansFlow(groupIds: List<String>): Flow<List<GroupLoan>> =
        if (groupIds.isEmpty()) flowOf(emptyList())
        else combine(groupIds.map { loansOfGroup(it) }) { arrays -> arrays.flatMap { it } }

    // ------------------------------------------------------- RANGEMENT (MAISON)
    // Toute la maison (étages > pièces > catégories) tient dans un seul document :
    // Users/{uid}/House/layout

    private fun houseDoc(uid: String) =
        db.collection("Users").document(uid).collection("House").document("layout")

    suspend fun saveHouse(house: House) {
        houseDoc(userId()).set(house.toMap()).await()
    }

    fun houseFlow(uid: String): Flow<House> = callbackFlow {
        val registration = houseDoc(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(House.fromMap(snapshot?.data))
        }
        awaitClose { registration.remove() }
    }

    //range un livre dans une catégorie (null = le sortir de la maison)
    suspend fun setBookCategory(bookId: String, categoryId: String?) {
        booksCollection().document(bookId)
            .update("categoryId", categoryId ?: FieldValue.delete())
            .await()
    }

    // --------------------------------------------------------------- CHAT
    // Groups/{groupId}/Messages/{messageId}

    private fun messagesCollection(groupId: String) =
        groups.document(groupId).collection("Messages")

    suspend fun sendMessage(groupId: String, senderName: String, text: String) {
        val data = hashMapOf<String, Any>(
            "senderUid" to userId(),
            "senderName" to senderName,
            "text" to text,
            "createdAt" to FieldValue.serverTimestamp()
        )
        messagesCollection(groupId).add(data).await()
    }

    private fun DocumentSnapshot.toChatMessage() = ChatMessage(
        id = id,
        senderUid = getString("senderUid") ?: "",
        senderName = getString("senderName") ?: "",
        text = getString("text") ?: "",
        // ESTIMATE : un message qu'on vient d'envoyer a déjà une heure avant la confirmation du serveur
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
    )

    //les 200 derniers messages, du plus récent au plus ancien
    fun messagesFlow(groupId: String): Flow<List<ChatMessage>> = callbackFlow {
        val registration = messagesCollection(groupId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.toChatMessage() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

}