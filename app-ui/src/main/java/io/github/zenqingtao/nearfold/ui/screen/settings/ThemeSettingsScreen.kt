package io.github.zenqingtao.nearfold.ui.screen.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.data.model.AppState
import io.github.zenqingtao.nearfold.ui.theme.AccentBlue
import io.github.zenqingtao.nearfold.ui.theme.AppColors
import io.github.zenqingtao.nearfold.ui.theme.noRippleClickable
import io.github.zenqingtao.nearfold.ui.util.LauncherIconSwitcher
import io.github.zenqingtao.nearfold.utils.AppIconStyle
import io.github.zenqingtao.nearfold.utils.AppThemeMode
import io.github.zenqingtao.nearfold.viewmodel.MainViewModel
import io.github.zenqingtao.nearfold.viewmodel.selectAppIconStyle
import io.github.zenqingtao.nearfold.viewmodel.selectThemeMode
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

/**
 * 深浅色模式设置页（对应 issue #5）。
 *
 * 背景：早期版本整个界面固定跟随系统深浅色，深色模式下地图底图偏暗，
 * 户外强光下反而不易辨认。这里提供三档手动覆盖，让用户可以锁定浅色。
 *
 * 选项三档，语义与 [AppThemeMode] 一致：
 * - 跟随系统（默认，兼容升级用户）
 * - 始终浅色
 * - 始终深色
 */
@Composable
fun ThemeSettingsScreen(
    viewModel: MainViewModel,
    uiState: AppState,
    isDark: Boolean = isSystemInDarkTheme(),
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 顶部标题栏，与语言设置页保持一致的圆形返回按钮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF22272E) else Color.White)
                        .border(
                            width = 1.dp,
                            color = if (isDark) Color.White.copy(alpha = 0.14f)
                            else Color(0xFFE5E8EC),
                            shape = CircleShape
                        )
                        .noRippleClickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = if (isDark) Color.White else Color(0xFF1A1D20),
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = stringResource(R.string.theme_mode_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.theme_mode_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MiuixCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(AccentBlue.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.BrightnessAuto,
                                    null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.theme_mode_title),
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.theme_mode_desc),
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeOptionRow(
                                icon = Icons.Rounded.BrightnessAuto,
                                titleRes = R.string.theme_mode_system,
                                subtitleRes = R.string.theme_mode_system_desc,
                                selected = uiState.themeMode == AppThemeMode.SYSTEM,
                                isDark = isDark,
                                onSelect = { viewModel.selectThemeMode(AppThemeMode.SYSTEM) }
                            )
                            ThemeOptionRow(
                                icon = Icons.Rounded.LightMode,
                                titleRes = R.string.theme_mode_light,
                                subtitleRes = R.string.theme_mode_light_desc,
                                selected = uiState.themeMode == AppThemeMode.LIGHT,
                                isDark = isDark,
                                onSelect = { viewModel.selectThemeMode(AppThemeMode.LIGHT) }
                            )
                            ThemeOptionRow(
                                icon = Icons.Rounded.DarkMode,
                                titleRes = R.string.theme_mode_dark,
                                subtitleRes = R.string.theme_mode_dark_desc,
                                selected = uiState.themeMode == AppThemeMode.DARK,
                                isDark = isDark,
                                onSelect = { viewModel.selectThemeMode(AppThemeMode.DARK) }
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // 说明这一项只改界面配色，不涉及地图引擎本身
                        Text(
                            text = stringResource(R.string.theme_mode_note),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                        )
                    }

                    // 桌面图标配色（两档，互为反色）
                    AppIconCard(
                        uiState = uiState,
                        isDark = isDark,
                        viewModel = viewModel
                    )
                    Spacer(Modifier.height(16.dp))
                }

                // 顶部渐隐遮罩，与其它二级页面一致
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    AppColors.background(isDark),
                                    AppColors.background(isDark).copy(alpha = 0.85f),
                                    AppColors.background(isDark).copy(alpha = 0.40f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun AppIconCard(
    uiState: AppState,
    isDark: Boolean,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AccentBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Apps,
                    null,
                    tint = AccentBlue,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_icon_title),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.app_icon_desc),
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIconOptionRow(
                titleRes = R.string.app_icon_light,
                subtitleRes = R.string.app_icon_light_desc,
                previewBg = Color.White,
                previewInk = Color(0xFF101012),
                selected = uiState.appIconStyle == AppIconStyle.LIGHT,
                isDark = isDark,
                onSelect = {
                    // 先写偏好与状态，再让系统切换组件启用状态
                    viewModel.selectAppIconStyle(AppIconStyle.LIGHT)
                    val ok = LauncherIconSwitcher.apply(context, AppIconStyle.LIGHT)
                    Toast.makeText(
                        context,
                        context.getString(
                            if (ok) R.string.app_icon_applied else R.string.app_icon_failed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
            AppIconOptionRow(
                titleRes = R.string.app_icon_dark,
                subtitleRes = R.string.app_icon_dark_desc,
                previewBg = Color(0xFF101012),
                previewInk = Color.White,
                selected = uiState.appIconStyle == AppIconStyle.DARK,
                isDark = isDark,
                onSelect = {
                    viewModel.selectAppIconStyle(AppIconStyle.DARK)
                    val ok = LauncherIconSwitcher.apply(context, AppIconStyle.DARK)
                    Toast.makeText(
                        context,
                        context.getString(
                            if (ok) R.string.app_icon_applied else R.string.app_icon_failed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        // 说明作用范围：桌面 / 最近任务会变，通知栏与系统设置页不变
        Text(
            text = stringResource(R.string.app_icon_note),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
        )
    }
}

/**
 * 图标选项行：左侧用一个小方块实时预览该档配色，避免用户只凭文字猜测。
 *
 * 预览直接用底色 + 前景线条色手工绘制，不额外打包预览图，
 * 与真实图标的配色保持同源（#101012 / #FFFFFF）。
 */
@Composable
private fun AppIconOptionRow(
    titleRes: Int,
    subtitleRes: Int,
    previewBg: Color,
    previewInk: Color,
    selected: Boolean,
    isDark: Boolean,
    onSelect: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) AccentBlue.copy(alpha = if (isDark) 0.14f else 0.09f)
                else if (isDark) Color.White.copy(alpha = 0.04f)
                else Color.Black.copy(alpha = 0.03f)
            )
            .border(
                width = if (selected) 1.2.dp else 0.5.dp,
                color = if (selected) AccentBlue
                else MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.08f else 0.04f),
                shape = RoundedCornerShape(12.dp)
            )
            .noRippleClickable(onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 小尺寸图标预览：底色 + 一条斜向示意线条，足够表达配色关系
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(previewBg)
                    .border(
                        width = 0.5.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.18f)
                        else Color.Black.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = previewInk,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(subtitleRes),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    icon: ImageVector,
    titleRes: Int,
    subtitleRes: Int,
    selected: Boolean,
    isDark: Boolean,
    onSelect: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) AccentBlue.copy(alpha = if (isDark) 0.14f else 0.09f)
                else if (isDark) Color.White.copy(alpha = 0.04f)
                else Color.Black.copy(alpha = 0.03f)
            )
            .border(
                width = if (selected) 1.2.dp else 0.5.dp,
                color = if (selected) AccentBlue
                else MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.08f else 0.04f),
                shape = RoundedCornerShape(12.dp)
            )
            .noRippleClickable(onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(subtitleRes),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}