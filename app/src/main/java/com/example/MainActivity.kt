package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.accounting.AccountingScreen
import com.example.ui.activation.ActivationScreen
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.pos.PosScreen
import com.example.ui.products.ProductListScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AccountingViewModel
import com.example.ui.viewmodel.MainTab

class MainActivity : ComponentActivity() {

    private val viewModel: AccountingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainAppScreen(viewModel: AccountingViewModel) {
    val isActivated by viewModel.isActivated.collectAsState()
    val activationError by viewModel.activationError.collectAsState()
    val currentTab by viewModel.currentTab.collectAsState()
    val isScannerOpen by viewModel.isScannerOpen.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // 1. Loading splash while checking database activation status
    if (isActivated == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
        }
        return
    }

    // 2. First launch activation screen (Protected by master password "Braindj2026**")
    if (isActivated == false) {
        ActivationScreen(
            errorMessage = activationError,
            onActivate = { password ->
                viewModel.activateSystem(password)
            }
        )
        return
    }

    // 3. Activated Main Application
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == MainTab.POS,
                    onClick = { viewModel.setTab(MainTab.POS) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.PointOfSale,
                            contentDescription = "Ventas",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = { Text("Ventas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("nav_pos")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.CONTABILIDAD,
                    onClick = { viewModel.setTab(MainTab.CONTABILIDAD) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Contabilidad",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = { Text("Contabilidad", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("nav_accounting")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.INVENTARIO,
                    onClick = { viewModel.setTab(MainTab.INVENTARIO) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = "Inventario",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = { Text("Inventario", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("nav_inventory")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.AJUSTES,
                    onClick = { viewModel.setTab(MainTab.AJUSTES) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Ajustes",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = { Text("Ajustes", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tabTransition") { tab ->
                when (tab) {
                    MainTab.POS -> PosScreen(viewModel = viewModel)
                    MainTab.CONTABILIDAD -> AccountingScreen(viewModel = viewModel)
                    MainTab.INVENTARIO -> ProductListScreen(viewModel = viewModel)
                    MainTab.AJUSTES -> SettingsScreen(viewModel = viewModel)
                }
            }
        }
    }

    // Full-screen Barcode Scanner modal with CameraX & ML Kit
    if (isScannerOpen) {
        BarcodeScannerDialog(
            onDismissRequest = { viewModel.closeScanner() },
            onBarcodeScanned = { barcode ->
                viewModel.onBarcodeDetected(barcode)
            }
        )
    }
}
