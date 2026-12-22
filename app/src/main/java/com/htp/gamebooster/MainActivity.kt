package com.htp.gamebooster

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.htp.gamebooster.adb.HtpAdbManager
import com.htp.gamebooster.ui.screens.AdbTweaksScreen
import com.htp.gamebooster.ui.screens.DashboardScreen
import com.htp.gamebooster.ui.screens.MacroScreen
import com.htp.gamebooster.ui.screens.SensitivityScreen
import com.htp.gamebooster.ui.screens.TouchAndCrosshairScreen
import com.htp.gamebooster.ui.theme.BgDark
import com.htp.gamebooster.ui.theme.CardDark
import com.htp.gamebooster.ui.theme.HtpTheme
import com.htp.gamebooster.ui.theme.NeonCyan
import com.htp.gamebooster.ui.theme.TextMuted

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val adbManager = HtpAdbManager.getInstance(applicationContext)
        setContent {
            HtpTheme {
                HtpMainApp(adbManager = adbManager)
            }
        }
    }
}

@Composable
private fun HtpMainApp(adbManager: HtpAdbManager) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )

    LaunchedEffect(Unit) {
        adbManager.refreshConnectionFlag()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val tabs = listOf(
        NavTab("Trang chủ", Icons.Default.Home),
        NavTab("ADB", Icons.Default.WifiTethering),
        NavTab("Tâm & Vuốt", Icons.Default.MyLocation),
        NavTab("Macro", Icons.Default.TouchApp),
        NavTab("Độ nhạy", Icons.Default.Tune)
    )

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = CardDark) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = NeonCyan,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = NeonCyan.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> DashboardScreen(
                    adbManager = adbManager,
                    onNavigateToAdb = { selectedTab = 1 },
                    onNavigateToCrosshair = { selectedTab = 2 }
                )
                1 -> AdbTweaksScreen(adbManager = adbManager)
                2 -> TouchAndCrosshairScreen()
                3 -> MacroScreen(adbManager = adbManager)
                4 -> SensitivityScreen(adbManager = adbManager)
            }
        }
    }
}
