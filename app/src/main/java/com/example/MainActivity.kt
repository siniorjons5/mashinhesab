package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.di.AppContainer
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.theme.VoiceCalculatorTheme
import com.example.ui.viewmodel.CalculatorViewModel

private enum class AppTab {
    CALCULATOR,
    RULES
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = AppContainer(applicationContext)

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                VoiceCalculatorTheme {
                    val viewModel: CalculatorViewModel = viewModel(
                        factory = CalculatorViewModel.factory(
                            application = application,
                            ruleRepository = appContainer.ruleRepository
                        )
                    )
                    VoiceCalculatorApp(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCalculatorApp(viewModel: CalculatorViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CALCULATOR) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionChanged(granted)
    }

    LaunchedEffect(Unit) {
        val initiallyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionChanged(initiallyGranted)
        if (!initiallyGranted) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onPermissionChanged(granted)
                    viewModel.onForegroundChanged(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onForegroundChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = currentTab != AppTab.CALCULATOR) {
        currentTab = AppTab.CALCULATOR
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.CALCULATOR -> stringResource(R.string.app_name)
                                AppTab.RULES -> stringResource(R.string.nav_rules)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NavigationBarItem(
                            selected = currentTab == AppTab.CALCULATOR,
                            onClick = { currentTab = AppTab.CALCULATOR },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.CALCULATOR)
                                        Icons.Rounded.Calculate else Icons.Outlined.Calculate,
                                    contentDescription = stringResource(R.string.nav_calculator)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_calculator)) },
                            modifier = Modifier.testTag("nav_tab_calculator")
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.RULES,
                            onClick = { currentTab = AppTab.RULES },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.RULES)
                                        Icons.Rounded.Tune else Icons.Outlined.Tune,
                                    contentDescription = stringResource(R.string.nav_rules)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rules)) },
                            modifier = Modifier.testTag("nav_tab_rules")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = currentTab == AppTab.CALCULATOR,
                            onClick = { currentTab = AppTab.CALCULATOR },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.CALCULATOR)
                                        Icons.Rounded.Calculate else Icons.Outlined.Calculate,
                                    contentDescription = stringResource(R.string.nav_calculator)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_calculator)) },
                            modifier = Modifier.testTag("nav_tab_calculator")
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.RULES,
                            onClick = { currentTab = AppTab.RULES },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.RULES)
                                        Icons.Rounded.Tune else Icons.Outlined.Tune,
                                    contentDescription = stringResource(R.string.nav_rules)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rules)) },
                            modifier = Modifier.testTag("nav_tab_rules")
                        )
                    }
                }

                when (currentTab) {
                    AppTab.CALCULATOR -> CalculatorScreen(
                        uiState = uiState,
                        onRequestMicPermission = {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onOpenAppSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        },
                        onToggleMic = viewModel::toggleMicListening,
                        onToggleTts = viewModel::toggleTts,
                        onToggleSoundFeedback = viewModel::toggleSoundFeedback,
                        onCancelCollecting = viewModel::cancelCollecting,
                        onClearResult = viewModel::clearResult,
                        onManualInputChanged = viewModel::updateManualTestInput,
                        onSubmitManualInput = viewModel::submitManualTestInput,
                        onQuickSampleClick = viewModel::sendQuickSampleText,
                        modifier = Modifier.weight(1f)
                    )

                    AppTab.RULES -> RulesScreen(
                        rules = uiState.rules,
                        onSaveRule = viewModel::saveRule,
                        onDeleteRule = viewModel::deleteRule,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
