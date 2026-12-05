package io.github.zenqingtao.nearfold

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.ui.screen.BlockingScreen
import io.github.zenqingtao.nearfold.ui.screen.InitializingScreen
import io.github.zenqingtao.nearfold.ui.screen.LanguageSelectionScreen
import io.github.zenqingtao.nearfold.ui.theme.AppColorSchemeDark
import io.github.zenqingtao.nearfold.ui.theme.AppColorSchemeLight
import io.github.zenqingtao.nearfold.utils.AppThemeMode
import io.github.zenqingtao.nearfold.utils.LocaleUtils
import io.github.zenqingtao.nearfold.viewmodel.MainViewModel
import io.github.zenqingtao.nearfold.viewmodel.getSavedLanguage
import org.koin.androidx.viewmodel.ext.android.viewModel

class LauncherHost : ComponentActivity() {
    private val viewModel: MainViewModel by viewModel()

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val isLangSet = prefs.getBoolean("is_language_set", false)
        val lang = if (isLangSet) prefs.getString("language", "") ?: "" else ""

        val context = if (lang.isNotEmpty()) {
            LocaleUtils.wrap(newBase, lang)
        } else {
            newBase
        }
        super.attachBaseContext(context)
    }

    /**
     * 让 Activity 自身的 resources 也带上深浅色偏好，避免冷启动首帧先按系统配色画一帧再切换。
     *
     * 真正的运行时切换靠 `setContent` 里派生 Configuration 完成（不重建 Activity），
     * 这里只负责「第一次画出来就是对的颜色」。仅覆写 `uiMode`，
     * 不动语言/方向/密度，避免跟 [attachBaseContext] 里的 Locale 包装互相干扰。
     */
    override fun applyOverrideConfiguration(overrideConfiguration: android.content.res.Configuration) {
        super.applyOverrideConfiguration(overrideConfiguration)
        val night = AppThemeMode.uiModeNight(getSavedThemeMode())
        if (night == 0) return
        overrideConfiguration.uiMode =
            (overrideConfiguration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    }

    private fun getSavedThemeMode(): String {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        return prefs.getString("theme_mode", AppThemeMode.SYSTEM) ?: AppThemeMode.SYSTEM
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // 仅在初始启动或语言变更后同步系统 Locale
        // AppCompatDelegate.setApplicationLocales 会自动处理持久化
        val savedLang = viewModel.getSavedLanguage()
        val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        if (savedLang.isNotEmpty() && (currentLocales.isEmpty || currentLocales.toLanguageTags() != savedLang)) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(savedLang)
            )
        }

        // 语言切换、旋转等导致的重建不重复跳转授权页，只在冷启动时检查一次
        overlayPromptHandled = savedInstanceState != null
        checkAndRequestPermissions()

        setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides this@LauncherHost
            ) {
                val uiState by viewModel.uiState.collectAsState()
                // 顶部配色只关心「是否深色」，由偏好与系统状态共同决定
                val systemIsDark = isSystemInDarkTheme()
                val isDark = AppThemeMode.resolveIsDark(uiState.themeMode, systemIsDark)
                val colorScheme = if (isDark) AppColorSchemeDark else AppColorSchemeLight
                val baseDensity = LocalDensity.current
                val appDensity = remember(baseDensity.density, baseDensity.fontScale) {
                    Density(baseDensity.density, baseDensity.fontScale.coerceAtMost(1.15f))
                }

                // 核心：在 Compose 层级内部通过 CompositionLocalProvider 动态刷新
                // 使用 remember(uiState.currentLanguage) 确保语言切换时重新计算 Context
                val context = LocalContext.current
                val wrappedContext = remember(uiState.currentLanguage) {
                    if (uiState.currentLanguage.isNotEmpty()) {
                        LocaleUtils.wrap(context, uiState.currentLanguage)
                    } else {
                        context
                    }
                }
                // 关键一步：把深浅色偏好写进交给 CompositionLocalProvider 的 Configuration。
                //
                // isSystemInDarkTheme() 读的就是 LocalConfiguration.uiMode，UI 层 30 多处
                // 直接调用它（含地图引擎的 isDark 入参）。在这里派生一份 uiMode 已改写的
                // Configuration，那些调用点无需改动就全部跟着变，且切换档位时不会触发
                // Activity.recreate()，滚动位置、地图状态、正在进行的模拟都不受影响。
                //
                // 只在偏好为 system 时保持原样，交回系统原生行为。
                val configuration = remember(wrappedContext, uiState.themeMode) {
                    val base = wrappedContext.resources.configuration
                    val night = AppThemeMode.uiModeNight(uiState.themeMode)
                    if (night == 0) {
                        base
                    } else {
                        android.content.res.Configuration(base).apply {
                            uiMode = (uiMode and
                                android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                        }
                    }
                }

                CompositionLocalProvider(
                    LocalContext provides wrappedContext,
                    LocalConfiguration provides configuration,
                    LocalDensity provides appDensity
                ) {
                    MaterialTheme(colorScheme = colorScheme) {
                        top.yukonga.miuix.kmp.theme.MiuixTheme(
                            colors = if (isDark) {
                                top.yukonga.miuix.kmp.theme.darkColorScheme()
                            } else {
                                top.yukonga.miuix.kmp.theme.lightColorScheme()
                            }
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                MainScreen(
                                    viewModel = viewModel,
                                    uiState = uiState,
                                    isDark = isDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val notGranted = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isNotEmpty()) {
            requestPermissions(notGranted.toTypedArray(), 100)
        } else {
            checkBackgroundLocation()
            requestOverlayPermissionIfNeeded()
            requestIgnoreBatteryOptimizations()
        }
    }

    private var overlayPromptHandled = false

    /** 悬浮摇杆需要"显示在其他应用上层"权限：启动时检查，没有就直接跳到系统授权页 */
    private fun requestOverlayPermissionIfNeeded() {
        if (overlayPromptHandled || android.provider.Settings.canDrawOverlays(this)) return
        overlayPromptHandled = true
        android.widget.Toast.makeText(
            this,
            getString(io.github.zenqingtao.nearfold.ui.R.string.overlay_permission_on_launch),
            android.widget.Toast.LENGTH_LONG
        ).show()
        try {
            startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
        }
    }

    private fun checkBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 101)
            }
        }
    }

    private fun requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return
            if (!powerManager.isIgnoringBatteryOptimizations(packageName)) {
                try {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = android.net.Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                    try {
                        val intent = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        startActivity(intent)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) checkBackgroundLocation()
            // 悬浮窗权限与运行时权限无关，被拒绝时也照样检查
            requestOverlayPermissionIfNeeded()
            if (granted) requestIgnoreBatteryOptimizations()
        }
    }
}

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    uiState: io.github.zenqingtao.nearfold.data.model.AppState,
    isDark: Boolean
) {
    when {
        uiState.isInitializing -> InitializingScreen(isDark)
        !uiState.isLanguageSet -> LanguageSelectionScreen(viewModel)
        !uiState.hasRootAccess -> io.github.zenqingtao.nearfold.ui.screen.DataCollectionAssistScreen(
            viewModel = viewModel,
            uiState = uiState,
            isDark = isDark
        )
        // 框架回调还没到就先继续显示初始化页，而不是直接判定「模块未激活」。
        // 否则首启时 isInitializing 先结束、回调后到时，用户会看到阻断页闪一下
        // 再自动回到主界面，容易误判成装坏了。宽限期只在小窗口内生效。
        uiState.isFrameworkCheckPending && !uiState.isLSPosedActive -> InitializingScreen(isDark)
        !uiState.isLSPosedActive -> BlockingScreen(
            icon = Icons.Rounded.Extension,
            title = stringResource(R.string.lsposed_not_active),
            message = stringResource(R.string.lsposed_message),
            isDark = isDark
        )
        else -> io.github.zenqingtao.nearfold.ui.screen.MainScaffoldScreen(
            viewModel = viewModel,
            uiState = uiState
        )
    }
    io.github.zenqingtao.nearfold.ui.screen.CollectionInfoDialogHost(viewModel, uiState)
}
