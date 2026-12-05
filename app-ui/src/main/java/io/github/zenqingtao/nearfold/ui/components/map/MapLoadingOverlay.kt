package io.github.zenqingtao.nearfold.ui.components.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zenqingtao.nearfold.ui.R

/**
 * 底图加载中的占位提示。
 *
 * 存在的理由：四个地图引擎的「可用」回调时机差别很大——
 * 高德 / 百度给的是真正的地图绘制完成回调，而 MapLibre / Google 的
 * `getMapAsync` 只表示地图对象就绪，此时样式还没解析、瓦片一块都没拉回来。
 * 全新安装（缓存全空）时这段空窗期尤其长，屏幕上只有一块纯底色，
 * 看起来像卡死或渲染失败。这里盖一层居中进度提示，让等待过程有解释。
 *
 * 设计取舍：
 *  - 只盖底色和提示，不铺全屏遮罩，底图出来后用户仍能立刻看到瓦片渐显；
 *  - 用 [AnimatedVisibility] 淡出，避免「提示突然消失 → 地图突然出现」的跳变；
 *  - 背景用 `MaterialTheme.colorScheme.background`，与深/浅主题同步，
 *    和 MapLibre 自己铺的画布底色属于同一色系，不会出现明显的色块边界。
 */
@Composable
fun MapLoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    stringResource(R.string.map_loading_tiles),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }
        }
    }
}