package com.example.coincoinlecture.navigation

import android.content.Context
import android.net.Uri
import android.widget.Toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

import com.example.coincoinlecture.data.AuthRepository
import com.example.coincoinlecture.data.FireBaseRepository
import com.example.coincoinlecture.model.GroupLoan

import com.example.coincoinlecture.ui.scanner.IsbnScannerScreen
import com.example.coincoinlecture.ui.view.AccountCreationView
import com.example.coincoinlecture.ui.view.AccountView
import com.example.coincoinlecture.ui.view.BookFormView
import com.example.coincoinlecture.ui.view.BookLoanView
import com.example.coincoinlecture.ui.view.BookActions
import com.example.coincoinlecture.ui.view.GroupChatView
import com.example.coincoinlecture.ui.view.BookSearchView
import com.example.coincoinlecture.ui.view.allTags
import com.example.coincoinlecture.ui.view.GroupFormView
import com.example.coincoinlecture.ui.view.GroupInfoView
import com.example.coincoinlecture.ui.view.GroupView
import com.example.coincoinlecture.ui.view.HouseView
import com.example.coincoinlecture.ui.view.JoinGroupView
import com.example.coincoinlecture.ui.view.LoginView
import com.example.coincoinlecture.ui.view.NewLoanDialog
import com.example.coincoinlecture.ui.view.RoomView
import com.example.coincoinlecture.ui.view.UnplacedView

import com.example.coincoinlecture.viewmodel.AuthViewModel
import com.example.coincoinlecture.viewmodel.FireBaseViewModel


// Routes
private const val BOOK = "book"
private const val BOOK_FORM = "book_form"
private const val BOOK_FORM_ROUTE = "book_form?isbn={isbn}"
private const val BOOK_LOAN = "book/{id}"
private const val SCAN = "scan"
private const val BOOK_SEARCH = "book_search"
private const val GROUP = "group"
private const val GROUP_FORM = "group_form"
private const val ACCOUNT = "account"
private const val GROUP_CHAT = "group/{groupId}"
private const val GROUP_INFO = "group_info/{groupId}"
private const val ROOM = "room/{roomId}?categoryId={categoryId}"
private const val UNPLACED = "unplaced"


@Composable
fun CoinCoinNavigation(
    authRepository: AuthRepository,
    dbRepository: FireBaseRepository,
    pendingGroupId: String?,
    onJoinHandled: () -> Unit
) {
    val authViewModel: AuthViewModel =
        viewModel(factory = AuthViewModel.factory(authRepository))

    val userId by authViewModel.userId.collectAsStateWithLifecycle()

    val fireBaseViewModel: FireBaseViewModel =
        viewModel(factory = FireBaseViewModel.factory(authRepository, dbRepository))

    val userExist by fireBaseViewModel.userExist.collectAsStateWithLifecycle()

    val context = LocalContext.current

    when {
        userId == null -> {
            LoginView(
                onSignIn = {
                    authViewModel.signIn(context) { message ->
                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            )
        }

        userExist == null -> {
            LoadingScreen()
        }

        userExist == false -> {
            val pseudoTaken by fireBaseViewModel.pseudoTaken.collectAsStateWithLifecycle()

            AccountCreationView(
                pseudoTaken,
                fireBaseViewModel::checkPseudo,
                fireBaseViewModel::newUser
            )
        }

        else -> {
            MainApp(
                userId = userId!!,
                authViewModel = authViewModel,
                fireBaseViewModel = fireBaseViewModel,
                pendingGroupId = pendingGroupId,
                onJoinHandled = onJoinHandled
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    userId: String,
    authViewModel: AuthViewModel,
    fireBaseViewModel: FireBaseViewModel,
    pendingGroupId: String?,
    onJoinHandled: () -> Unit
) {
    val context = LocalContext.current

    val nav = rememberNavController()
    val navStart by nav.currentBackStackEntryAsState()
    val route = navStart?.destination?.route

    val account by fireBaseViewModel.accountState.collectAsStateWithLifecycle()
    val groups by fireBaseViewModel.groups.collectAsStateWithLifecycle()
    val groupLoans by fireBaseViewModel.groupLoans.collectAsStateWithLifecycle()
    val borrowedLoans by fireBaseViewModel.borrowedLoans.collectAsStateWithLifecycle()
    val house by fireBaseViewModel.house.collectAsStateWithLifecycle()
    val messages by fireBaseViewModel.messages.collectAsStateWithLifecycle()


    // Prêts dont l'utilisateur n'a pas encore été averti.
    // On conserve les identifiants des prêts déjà vus sur l'appareil.
    val prefs = remember {
        context.getSharedPreferences("seen_loans", Context.MODE_PRIVATE)
    }

    var newLoans by remember {
        mutableStateOf<List<GroupLoan>>(emptyList())
    }

    LaunchedEffect(borrowedLoans) {
        val seen = prefs.getStringSet(
            "keys",
            mutableSetOf()
        ) ?: mutableSetOf()

        newLoans = borrowedLoans.filter { loan ->
            loan.key !in seen
        }
    }

    if (newLoans.isNotEmpty()) {
        NewLoanDialog(
            loans = newLoans,
            onDismiss = {
                val seen = (
                        prefs.getStringSet(
                            "keys",
                            mutableSetOf()
                        ) ?: mutableSetOf()
                        ).toMutableSet()

                seen.addAll(newLoans.map { it.key })

                prefs.edit()
                    .putStringSet("keys", seen)
                    .apply()

                newLoans = emptyList()
            },
            loanToBook = fireBaseViewModel::loanToBook,
        )
    }


    // Ouvre l'écran d'invitation lorsqu'on arrive via un lien.
    LaunchedEffect(pendingGroupId) {
        if (pendingGroupId != null) {
            nav.navigate("join/${Uri.encode(pendingGroupId)}")
            onJoinHandled()
        }
    }


    // Navigation générale.
    fun navigateTo(destination: String) {
        nav.navigate(destination) {
            popUpTo(nav.graph.findStartDestination().id) {
                saveState = true
            }

            launchSingleTop = true
            restoreState = true
        }
    }


    // Tout ce que peut faire une carte de livre (prêter, ranger, supprimer...)
    val bookActions = BookActions(
        groups = groups,
        currentUid = userId,
        house = house,
        onLend = fireBaseViewModel::lendBook,
        onLendToUser = { id -> navigateTo("book/${Uri.encode(id)}") },
        onReturn = fireBaseViewModel::returnBook,
        onDelete = fireBaseViewModel::deleteBook,
        onMove = fireBaseViewModel::moveBook,
        onMoveToNewCategory = fireBaseViewModel::moveBookToNewCategory,
        onUpdateTags = fireBaseViewModel::updateTags,
        availableTags = allTags(account.books),
        bookToLoan = fireBaseViewModel::bookToLoan
    )

    val showBar = route in setOf(BOOK, SCAN, GROUP)


    Scaffold(
        topBar = {
            if (showBar) {
                CenterAlignedTopAppBar(
                    title = {
                        Text("")
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                navigateTo(ACCOUNT)
                            },
                            modifier = Modifier.size(76.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profil",
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                )
            }
        },

        bottomBar = {
            if (showBar) {
                NavigationBar {

                    NavigationBarItem(
                        selected = route == SCAN,
                        onClick = {
                            navigateTo(SCAN)
                        },
                        icon = {
                            Icon(
                                Icons.Default.QrCode,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text("Scan ISBN")
                        }
                    )

                    NavigationBarItem(
                        selected = route == BOOK,
                        onClick = {
                            navigateTo(BOOK)
                        },
                        icon = {
                            Icon(
                                Icons.Default.Book,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text("Livres")
                        }
                    )

                    NavigationBarItem(
                        selected = route == GROUP,
                        onClick = {
                            navigateTo(GROUP)
                        },
                        icon = {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text("Groupe")
                        }
                    )
                }
            }
        }

    ) { innerPadding ->

        NavHost(
            navController = nav,
            startDestination = BOOK,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {

            // SCANNER ISBN
            composable(SCAN) {
                IsbnScannerScreen(
                    onIsbnDetected = { isbn ->

                        nav.navigate(
                            "$BOOK_FORM?isbn=${Uri.encode(isbn)}"
                        ) {
                            popUpTo(SCAN) {
                                inclusive = true
                            }

                            launchSingleTop = true
                        }
                    },

                    onClose = {
                        navigateTo(BOOK)
                    }
                )
            }


            // GROUPES : liste des groupes
            composable(GROUP) {
                GroupView(
                    groups = groups,
                    loans = groupLoans,

                    onOpenGroup = { id ->
                        nav.navigate("group/${Uri.encode(id)}")
                    },

                    onCreateGroup = {
                        navigateTo(GROUP_FORM)
                    },

                    onJoinWithCode = { code ->
                        nav.navigate("join/${Uri.encode(code)}")
                    }
                )
            }


            // DISCUSSION D'UN GROUPE
            composable(
                route = GROUP_CHAT,
                arguments = listOf(
                    navArgument("groupId") {
                        type = NavType.StringType
                    }
                )
            ) { entry ->

                val groupId = entry.arguments?.getString("groupId").orEmpty()

                LaunchedEffect(groupId) {
                    fireBaseViewModel.openChat(groupId)
                }

                GroupChatView(
                    group = groups.firstOrNull { it.id == groupId },
                    messages = messages,
                    currentUid = userId,
                    onSend = { text ->
                        fireBaseViewModel.sendMessage(groupId, text)
                    },
                    onBack = { nav.popBackStack() },
                    onOpenInfo = {
                        nav.navigate("group_info/${Uri.encode(groupId)}")
                    }
                )
            }


            // INFOS D'UN GROUPE (membres, prêts, partage)
            composable(
                route = GROUP_INFO,
                arguments = listOf(
                    navArgument("groupId") {
                        type = NavType.StringType
                    }
                )
            ) { entry ->

                val groupId = entry.arguments?.getString("groupId").orEmpty()

                GroupInfoView(
                    group = groups.firstOrNull { it.id == groupId },
                    loans = groupLoans.filter { it.groupId == groupId },
                    currentUid = userId,
                    onBack = { nav.popBackStack() },

                    onAddMember = fireBaseViewModel::addMember,
                    onRemoveMember = fireBaseViewModel::removeMember,

                    onDeleteGroup = { id ->
                        fireBaseViewModel.deleteGroup(id)
                        nav.popBackStack(GROUP, false)      // retour à la liste des groupes
                    },

                    onClaim = { gid, memberId ->
                        fireBaseViewModel.claimMember(gid, memberId) { error ->
                            error?.let {
                                Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                            }
                        }
                    },

                    loanToBook = fireBaseViewModel::loanToBook
                )
            }


            // REJOINDRE UN GROUPE
            composable(
                route = "join/{groupId}",
                arguments = listOf(
                    navArgument("groupId") {
                        type = NavType.StringType
                    }
                )
            ) { entry ->

                val groupId = entry.arguments
                    ?.getString("groupId")
                    .orEmpty()

                val joinState by fireBaseViewModel.join.collectAsStateWithLifecycle()

                LaunchedEffect(groupId) {
                    fireBaseViewModel.loadJoin(groupId)
                }

                JoinGroupView(
                    state = joinState,
                    currentUid = userId,

                    onClaim = { memberId ->

                        fireBaseViewModel.claimMember(groupId, memberId) { error ->

                            if (error == null) {
                                navigateTo(GROUP)
                            } else {
                                Toast.makeText(
                                    context,
                                    error,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },

                    onCancel = {
                        navigateTo(GROUP)
                    }
                )
            }


            // CRÉATION D'UN GROUPE
            composable(GROUP_FORM) {
                GroupFormView(
                    onCreate = fireBaseViewModel::newGroup,
                    onDone = {
                        navigateTo(GROUP)
                    }
                )
            }


            // MA MAISON : étages, pièces, livres à ranger, emprunts
            composable(BOOK) {
                HouseView(
                    books = account.books,
                    house = house,
                    borrowedLoans = borrowedLoans,
                    loanToBook = fireBaseViewModel::loanToBook,

                    onAddBook = { navigateTo(BOOK_FORM) },
                    onSearch = { nav.navigate(BOOK_SEARCH) },
                    onOpenRoom = { id -> nav.navigate("room/${Uri.encode(id)}") },
                    onOpenUnplaced = { nav.navigate(UNPLACED) },

                    onAddFloor = fireBaseViewModel::addFloor,
                    onRenameFloor = fireBaseViewModel::renameFloor,
                    onDeleteFloor = fireBaseViewModel::deleteFloor,
                    onAddRoom = fireBaseViewModel::addRoom
                )
            }


            // UNE PIÈCE
            composable(
                route = ROOM,
                arguments = listOf(
                    navArgument("roomId") {
                        type = NavType.StringType
                    },
                    navArgument("categoryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->

                val roomId = entry.arguments?.getString("roomId").orEmpty()
                val found = house.findRoom(roomId)

                RoomView(
                    floor = found?.first,
                    room = found?.second,
                    books = account.books,
                    actions = bookActions,
                    onBack = { nav.popBackStack() },

                    onRenameRoom = { name -> fireBaseViewModel.renameRoom(roomId, name) },
                    onDeleteRoom = {
                        fireBaseViewModel.deleteRoom(roomId)
                        nav.popBackStack()
                    },

                    onAddCategory = { name -> fireBaseViewModel.addCategory(roomId, name) },
                    onRenameCategory = fireBaseViewModel::renameCategory,
                    onDeleteCategory = fireBaseViewModel::deleteCategory,
                    focusCategoryId = entry.arguments?.getString("categoryId")
                )
            }


            // LIVRES PAS ENCORE RANGÉS
            composable(UNPLACED) {
                UnplacedView(
                    books = account.books,
                    actions = bookActions,
                    onBack = { nav.popBackStack() }
                )
            }


            // FORMULAIRE D'AJOUT D'UN LIVRE
            composable(
                route = BOOK_FORM_ROUTE,
                arguments = listOf(
                    navArgument("isbn") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->

                // onBack : retour à l'écran précédent. onScanIsbn : ouvre le scanner en remplaçant le formulaire (pour ne pas empiler deux formulaires).
                BookFormView(newBook = fireBaseViewModel::newBook, onAdd = { navigateTo(BOOK) }, searchBookInfo = fireBaseViewModel::searchBookInfo, initialIsbn = entry.arguments?.getString("isbn"), onBack = { nav.popBackStack() }, onScanIsbn = { nav.navigate(SCAN) { popUpTo(BOOK_FORM_ROUTE) { inclusive = true } } }, availableTags = allTags(account.books))
            }


            // RECHERCHE DANS MA BIBLIOTHÈQUE
            composable(BOOK_SEARCH) {
                BookSearchView(
                    books = account.books,
                    house = house,
                    onOpenCategory = { roomId, categoryId ->
                        nav.navigate("room/${Uri.encode(roomId)}?categoryId=${Uri.encode(categoryId)}")
                    },
                    onBack = { nav.popBackStack() }
                )
            }


            // COMPTE UTILISATEUR
            composable(ACCOUNT) {
                AccountView(
                    account,
                    authViewModel::signOut
                )
            }


            // PRÊT D'UN LIVRE À UN UTILISATEUR
            composable(
                route = BOOK_LOAN,
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.StringType
                    }
                )
            ) { entry ->

                val id = entry.arguments?.getString("id")

                if (id != null) {
                    val pseudoTaken by fireBaseViewModel.pseudoTaken
                        .collectAsStateWithLifecycle()

                    BookLoanView(
                        id,
                        pseudoTaken,
                        account,
//                        fireBaseViewModel::updateBookLoan,
                        fireBaseViewModel::checkPseudo,
                        {
                            navigateTo(BOOK)
                        }
                    )
                }
            }
        }
    }
}


// ÉCRAN DE CHARGEMENT
@Composable
fun LoadingScreen() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
    }
}


// DÉCONNEXION POUR DEBUG
@Composable
fun debugDisconnect(authViewModel: AuthViewModel) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = authViewModel::signOut
        ) {
            Text("Déconnexion (debug)")
        }
    }
}