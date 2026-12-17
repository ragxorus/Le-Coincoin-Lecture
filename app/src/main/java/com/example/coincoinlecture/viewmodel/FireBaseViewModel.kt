package com.example.coincoinlecture.viewmodel

import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.coincoinlecture.data.AuthRepository
import com.example.coincoinlecture.data.FireBaseRepository
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.ChatMessage
import com.example.coincoinlecture.model.Group
import com.example.coincoinlecture.model.GroupLoan
import com.example.coincoinlecture.model.House
import com.example.coincoinlecture.model.Member
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import java.util.UUID
import java.time.LocalDate
import com.example.coincoinlecture.data.GoogleBooksRepository
import com.example.coincoinlecture.model.GoogleBookInfo
import com.example.coincoinlecture.BuildConfig
import kotlin.collections.contains

class FireBaseViewModel(
    private val auth: AuthRepository,
    private val db : FireBaseRepository
) : ViewModel() {
    private val _userExist = MutableStateFlow<Boolean?>(null)
    val userExist: StateFlow<Boolean?> = _userExist.asStateFlow()

    private val _pseudo = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            auth.userId.collectLatest { uid ->              //se relance à chaque changement de userId
                _userExist.value = null
                _pseudo.value = null
                if (uid != null) {
                    val pseudo = db.userPseudo()
                    _pseudo.value = pseudo
                    _userExist.value = pseudo != null
                }
            }
        }
    }

    fun newUser(pseudo : String) = viewModelScope.launch {
        val p = pseudo.trim()
        if (db.pseudoExists(p)) {
            _pseudoTaken.value = true
            return@launch
        }
        db.newUser(p)
        _pseudo.value = p
        _userExist.value = true
    }

    private val _pseudoTaken = MutableStateFlow<Boolean?>(null)
    val pseudoTaken: StateFlow<Boolean?> = _pseudoTaken.asStateFlow()

    private var checkJob: Job? = null

    fun checkPseudo(pseudo: String) {
        checkJob?.cancel()
        _pseudoTaken.value = null
        if (pseudo.isBlank()) return
        checkJob = viewModelScope.launch {
            delay(400)
            _pseudoTaken.value = try {
                db.pseudoExists(pseudo.trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    private val googleBooksRepository =
        GoogleBooksRepository(BuildConfig.GOOGLE_BOOKS_API_KEY)

    suspend fun searchBookInfo(isbn: String): GoogleBookInfo? {
        return googleBooksRepository.searchByIsbn(isbn)
    }
    // ---------------------------------------------------------------- LIVRES

    fun newBook(b : Book) = viewModelScope.launch { db.newBook(b) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val books: StateFlow<List<Book>> = auth.userId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())                       // déconnecté : liste vide, aucune écoute
            } else {
                db.booksFlow(uid).catch { emit(emptyList()) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

//    fun updateBookLoan(
//        bookId: String,
//        lender: String?,
//        borrower: String?,
//        startDate: LocalDate?,
//        maxDays: Int?
//    ) = viewModelScope.launch {
//        db.updateBookLoan(bookId, lender, borrower, startDate, maxDays)
//    }

    fun updateTags(bookId: String, tags: List<String>) = launchCatching {
        db.updateTags(bookId, tags)
    }

    fun deleteBook(id: String) = launchCatching {
        db.deleteBook(id)
        db.returnLoan(id)
    }

    // prête un livre à un membre d'un groupe : met à jour le livre ET crée le prêt partagé
    fun lendBook(book: Book, groupId: String, member: Member, maxDays: Int?) = launchCatching {
        val lender = _pseudo.value.orEmpty()
        db.createLoan(book, groupId, lender, member, maxDays)
    }

    fun returnBook(bookId: String) = launchCatching {
        db.returnLoan(bookId)
    }

    // --------------------------------------------------------------- GROUPES

    // lance une coroutine sans faire planter l'appli si Firestore renvoie une erreur
    private fun launchCatching(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FireBaseViewModel", "Erreur Firestore", e)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val groups: StateFlow<List<Group>> = auth.userId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                db.groupsFlow(uid).catch { emit(emptyList()) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // tous les prêts des groupes dont je fais partie
    @OptIn(ExperimentalCoroutinesApi::class)
    val groupLoans: StateFlow<List<GroupLoan>> = groups
        .map { list -> list.map { it.id }.sorted() }
        .distinctUntilChanged()
        .flatMapLatest { ids -> db.loansFlow(ids) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // les livres qu'on m'a prêtés : prêts dont l'emprunteur est un membre lié à mon compte
    val borrowedLoans: StateFlow<List<GroupLoan>> =
        combine(groups, groupLoans, auth.userId) { groupList, allLoans, uid ->
            allLoans.filter { loan ->
                uid != null && groupList.firstOrNull { it.id == loan.groupId }
                    ?.members
                    ?.any { it.id == loan.borrowerMemberId && it.uid == uid } == true
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun newGroup(name: String, members: List<String>) = launchCatching {
        db.newGroup(name.trim(), members.map { it.trim() }.filter { it.isNotEmpty() }.distinct())
    }

    fun deleteGroup(id: String) = launchCatching { db.deleteGroup(id) }

    fun addMember(groupId: String, member: String) = launchCatching {
        val m = member.trim()
        if (m.isNotEmpty()) db.addMember(groupId, m)
    }

    fun removeMember(groupId: String, member: Member) = launchCatching {
        db.removeMember(groupId, member)
    }

    // ---- rejoindre un groupe via un lien / un code

    private val _join = MutableStateFlow(JoinState())
    val join: StateFlow<JoinState> = _join.asStateFlow()

    fun loadJoin(groupId: String) {
        viewModelScope.launch {
            _join.value = JoinState(loading = true)
            _join.value = try {
                val group = db.getGroup(groupId.trim())
                if (group == null) JoinState(loading = false, error = "Groupe introuvable")
                else JoinState(loading = false, group = group)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FireBaseViewModel", "Chargement du groupe impossible", e)
                JoinState(loading = false, error = "Impossible de charger le groupe")
            }
        }
    }

    // "je suis cette personne" ; onDone reçoit null si tout s'est bien passé, sinon le message d'erreur
    fun claimMember(groupId: String, memberId: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val error = try {
                db.claimMember(groupId, memberId)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Erreur"
            }
            onDone(error)
        }
    }

    // --------------------------------------------------------------- CHAT

    // groupe dont le chat est ouvert (null = aucun)
    private val _chatGroupId = MutableStateFlow<String?>(null)

    fun openChat(groupId: String) {
        _chatGroupId.value = groupId
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessage>> = _chatGroupId
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(emptyList())
            } else {
                db.messagesFlow(id)
                    .onStart { emit(emptyList()) }      // évite d'afficher les messages du groupe précédent
                    .catch { e ->
                        Log.e("FireBaseViewModel", "Erreur lecture du chat", e)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // le message est signé du nom du membre auquel l'utilisateur s'est assigné (sinon de son pseudo)
    fun sendMessage(groupId: String, text: String) = launchCatching {
        val clean = text.trim()
        val uid = auth.currentUserId
        if (clean.isEmpty() || uid == null) return@launchCatching
        val name = groups.value.firstOrNull { it.id == groupId }
            ?.members?.firstOrNull { it.uid == uid }?.name
            ?: _pseudo.value.orEmpty()
        db.sendMessage(groupId, name, clean)
    }

    // ------------------------------------------------------ RANGEMENT (MAISON)

    @OptIn(ExperimentalCoroutinesApi::class)
    val house: StateFlow<House> = auth.userId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(House())
            } else {
                db.houseFlow(uid).catch { e ->
                    Log.e("FireBaseViewModel", "Erreur lecture de la maison", e)
                    emit(House())
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = House()
        )

    // applique une modification à la maison puis l'enregistre
    private fun editHouse(change: (House) -> House) = launchCatching {
        db.saveHouse(change(house.value))
    }

    fun addFloor(name: String) = editHouse { it.addFloor(name) }
    fun renameFloor(floorId: String, name: String) = editHouse { it.renameFloor(floorId, name) }
    fun deleteFloor(floorId: String) = editHouse { it.deleteFloor(floorId) }

    fun addRoom(floorId: String, name: String) = editHouse { it.addRoom(floorId, name) }
    fun renameRoom(roomId: String, name: String) = editHouse { it.renameRoom(roomId, name) }
    fun deleteRoom(roomId: String) = editHouse { it.deleteRoom(roomId) }

    fun addCategory(roomId: String, name: String) = editHouse { it.addCategory(roomId, name) }
    fun renameCategory(categoryId: String, name: String) = editHouse { it.renameCategory(categoryId, name) }
    fun deleteCategory(categoryId: String) = editHouse { it.deleteCategory(categoryId) }

    // range un livre dans une catégorie (null = non rangé)
    fun moveBook(bookId: String, categoryId: String?) = launchCatching {
        db.setBookCategory(bookId, categoryId)
    }

    // crée une catégorie dans une pièce ET y range tout de suite le livre
    fun moveBookToNewCategory(bookId: String, roomId: String, name: String) = launchCatching {
        val n = name.trim()
        if (n.isEmpty()) return@launchCatching
        val categoryId = UUID.randomUUID().toString()
        db.saveHouse(house.value.addCategory(roomId, n, categoryId))
        db.setBookCategory(bookId, categoryId)
    }

    val accountState: StateFlow<AccountState> = combine(_pseudo, books) { pseudo, bookList ->
        AccountState(pseudo = pseudo.orEmpty(), books = bookList)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountState(pseudo = "", books = emptyList())
    )

    private val loanBooks = mutableStateMapOf<String, Book>()

    private val bookLoans = mutableStateMapOf<String, GroupLoan>()

    fun loanToBook(loan: GroupLoan): Book? = loanBooks[loan.id]

    fun bookToLoan(book: Book): GroupLoan? = bookLoans[book.id]

    init {
        viewModelScope.launch {
            groupLoans.collect { loans ->
                loanBooks.keys.retainAll(loans.map { it.id }.toSet())   // prêt terminé : on oublie le livre
                loans.filter { it.id !in loanBooks }.forEach { loan ->
                    launch {
                        try {
                            val book = db.bookOfLoan(loan)
                            if (book != null && groupLoans.value.any { it.id == loan.id }) {
                                loanBooks[loan.id] = book
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e("FireBaseViewModel", "Livre du prêt ${loan.id} introuvable", e)
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            groupLoans.collect { loans ->
                val mine = loans.filter { it.ownerUid == auth.currentUserId }.associateBy { it.id }
                bookLoans.keys.retainAll(mine.keys)   // livre rendu : le prêt disparaît
                bookLoans.putAll(mine)
            }
        }
    }

    companion object {
        fun factory(auth: AuthRepository, db: FireBaseRepository) = viewModelFactory {
            initializer { FireBaseViewModel(auth, db) }
        }
    }
}
