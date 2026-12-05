package io.github.zenqingtao.nearfold.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.data.model.AppMapType
import io.github.zenqingtao.nearfold.data.model.MapEngine
import io.github.zenqingtao.nearfold.data.model.MapPickMode
import io.github.zenqingtao.nearfold.ui.theme.AccentBlue

@Composable
fun MapTypeDialog(
    currentMapType: AppMapType,
    onMapTypeSelected: (AppMapType) -> Unit,
    currentMapEngine: MapEngine,
    onMapEngineSelected: (MapEngine) -> Unit,
    currentPickMode: MapPickMode,
    onPickModeSelected: (MapPickMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 顶部标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentBlue.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.layers_and_engine_title),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.layers_and_engine_desc),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // 地图图层类型
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.map_layers),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiuixTypeOptionCard(
                            title = stringResource(R.string.map_type_standard),
                            icon = Icons.Rounded.Map,
                            isSelected = currentMapType == AppMapType.NORMAL,
                            onClick = {
                                onMapTypeSelected(AppMapType.NORMAL)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        MiuixTypeOptionCard(
                            title = stringResource(R.string.map_type_satellite),
                            icon = Icons.Rounded.SatelliteAlt,
                            isSelected = currentMapType == AppMapType.SATELLITE,
                            onClick = {
                                onMapTypeSelected(AppMapType.SATELLITE)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        MiuixTypeOptionCard(
                            title = stringResource(R.string.map_type_3d),
                            icon = Icons.Rounded.ViewInAr,
                            isSelected = currentMapType == AppMapType.MAP_3D,
                            onClick = {
                                onMapTypeSelected(AppMapType.MAP_3D)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                // 地图服务引擎
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.map_engine_service),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // 5 个引擎分两行展示，避免单行 5 列过窄导致标题截断。
                    listOf(
                        listOf(
                            Triple(MapEngine.OSM, stringResource(R.string.engine_osm_short), Icons.Rounded.Public),
                            Triple(MapEngine.AUTO, stringResource(R.string.auto_match), Icons.Rounded.AutoMode)
                        ),
                        listOf(
                            Triple(MapEngine.AMAP, stringResource(R.string.map_engine_amap), Icons.Rounded.Navigation),
                            Triple(MapEngine.BAIDU, stringResource(R.string.map_engine_baidu), Icons.Rounded.Explore)
                        ),
                        listOf(
                            Triple(MapEngine.GOOGLE, stringResource(R.string.map_engine_google), Icons.Rounded.Language)
                        )
                    ).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { (engine, title, icon) ->
                                MiuixEngineOptionCard(
                                    title = title,
                                    icon = icon,
                                    isSelected = currentMapEngine == engine,
                                    onClick = {
                                        onMapEngineSelected(engine)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Spacer(Modifier.height(4.dp))

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                // 选点方式
                //
                // 刻意不在这里调用 onDismiss：选点方式是高频切换项，
                // 用户可能想对比两种模式，或接着调地图图层/引擎，关掉弹窗会逼他再点开一次。
                // 地图图层与引擎保持原有的「选完即关闭」不变。
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.map_pick_mode_section),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiuixTypeOptionCard(
                            title = stringResource(R.string.map_pick_mode_center),
                            icon = Icons.Rounded.CenterFocusStrong,
                            isSelected = currentPickMode == MapPickMode.CENTER,
                            onClick = { onPickModeSelected(MapPickMode.CENTER) },
                            modifier = Modifier.weight(1f)
                        )
                        MiuixTypeOptionCard(
                            title = stringResource(R.string.map_pick_mode_tap),
                            icon = Icons.Rounded.TouchApp,
                            isSelected = currentPickMode == MapPickMode.TAP,
                            onClick = { onPickModeSelected(MapPickMode.TAP) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = stringResource(R.string.map_pick_mode_hint),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text(
                        stringResource(R.string.close),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixTypeOptionCard(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) AccentBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(
            alpha = 0.35f
        ),
        border = if (isSelected) BorderStroke(1.5.dp, AccentBlue) else null,
        modifier = modifier.height(90.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface.copy(
                    alpha = 0.7f
                ),
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MiuixEngineOptionCard(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) AccentBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(
            alpha = 0.35f
        ),
        border = if (isSelected) BorderStroke(1.5.dp, AccentBlue) else null,
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface.copy(
                    alpha = 0.7f
                ),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
