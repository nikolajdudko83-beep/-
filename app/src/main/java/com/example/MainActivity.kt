package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.MechCloudRepository
import com.example.firebase.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AiEngineerScreen
import com.example.ui.screens.BallisticsScreen
import com.example.ui.screens.EnginesScreen
import com.example.ui.screens.MaterialsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.MechAmber
import com.example.ui.theme.MechBorder
import com.example.ui.theme.MechCyan
import com.example.ui.theme.MechLabTheme
import com.example.ui.theme.MechObsidian
import com.example.ui.theme.MechPanel
import com.example.ui.theme.MechTextPrimary
import com.example.ui.theme.MechTextSecondary
import com.example.ui.theme.MechVoid
import com.example.viewmodel.MechLabViewModel
import com.example.viewmodel.MechTab
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MechLabTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MechVoid) {
                    MechLabAppRoot()
                }
            }
        }
    }
}

@Composable
private fun MechLabAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser?.displayName ?: currentUser?.email ?: "Инженер"
        key(uid) {
            MechLabMainShell(userId = uid, userLabel = displayName)
        }
    }
}

@Composable
private fun MechLabMainShell(userId: String, userLabel: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: MechLabViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                MechLabViewModel(repository = MechCloudRepository(context))
            }
        },
    )

    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        val msg = statusMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    // Back press on secondary tabs returns to 3D Studio
    BackHandler(enabled = activeTab != MechTab.STUDIO) {
        vm.selectTab(MechTab.STUDIO)
    }

    Scaffold(
        containerColor = MechVoid,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MechPanel,
                    contentColor = MechCyan,
                )
            }
        },
        topBar = {
            Surface(color = MechObsidian, tonalElevation = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Engineering,
                            contentDescription = "MECHLAB",
                            tint = MechCyan,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "MECHLAB",
                            style = MaterialTheme.typography.titleMedium,
                            color = MechTextPrimary,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SANDBOX",
                            style = MaterialTheme.typography.labelSmall,
                            color = MechAmber,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = userLabel.substringBefore("@").take(14),
                            style = MaterialTheme.typography.labelSmall,
                            color = MechTextSecondary,
                        )
                        IconButton(
                            onClick = { signOutUser(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Выйти из аккаунта",
                                tint = MechTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MechObsidian,
                windowInsets = WindowInsets.navigationBars,
                tonalElevation = 0.dp,
            ) {
                val navItems: List<Triple<MechTab, ImageVector, String>> = listOf(
                    Triple(MechTab.STUDIO, Icons.Rounded.ViewInAr, "nav_studio"),
                    Triple(MechTab.MATERIALS, Icons.Rounded.Science, "nav_materials"),
                    Triple(MechTab.ENGINES, Icons.Rounded.PrecisionManufacturing, "nav_engines"),
                    Triple(MechTab.BALLISTICS, Icons.Rounded.RocketLaunch, "nav_ballistics"),
                    Triple(MechTab.AI, Icons.Rounded.AutoAwesome, "nav_ai"),
                )
                navItems.forEach { (tab, icon, tag) ->
                    val selected = activeTab == tab
                    val tint = if (tab == MechTab.AI) MechAmber else MechCyan
                    NavigationBarItem(
                        selected = selected,
                        onClick = { vm.selectTab(tab) },
                        icon = {
                            Icon(icon, contentDescription = tab.labelRu, modifier = Modifier.size(22.dp))
                        },
                        label = {
                            Text(
                                text = tab.labelRu,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = tint,
                            selectedTextColor = tint,
                            indicatorColor = tint.copy(alpha = 0.16f),
                            unselectedIconColor = MechTextSecondary,
                            unselectedTextColor = MechTextSecondary,
                        ),
                        modifier = Modifier.testTag(tag),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MechVoid)
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MechTab.STUDIO -> StudioScreen(vm)
                MechTab.MATERIALS -> MaterialsScreen(vm)
                MechTab.ENGINES -> EnginesScreen(vm)
                MechTab.BALLISTICS -> BallisticsScreen(vm)
                MechTab.AI -> AiEngineerScreen(vm)
            }
        }
    }
}
