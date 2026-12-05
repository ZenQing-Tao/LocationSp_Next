package io.github.zenqingtao.nearfold.ui.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.zenqingtao.nearfold.utils.AppIconStyle

/**
 * 桌面图标样式切换。
 *
 * 原理：manifest 里为两套图标各声明一个 `activity-alias`，两者都指向
 * 同一个 `LauncherHost`，并且都带 `MAIN` / `LAUNCHER` intent-filter。
 * 同一时刻只允许启用其中一个：
 *
 * ```
 * .MainActivity      ← 白底黑线（默认，沿用旧组件名以保住老用户桌面图标）
 * .MainActivityDark  ← 黑底白线
 * ```
 *
 * 桌面读取的是「当前启用别名」的 `android:icon`，切换启用状态后图标
 * 随之改变。`LauncherHost` 自身不再声明 LAUNCHER，避免出现两个入口。
 *
 * 全部操作带 `DONT_KILL_APP`，不会杀掉进程；但桌面需要重新读取组件
 * 信息，部分启动器会有短暂刷新延迟。
 *
 * 平台限制：通知栏小图标与「设置 → 应用信息」的图标来自
 * `<application android:icon>`，不随别名切换，两档都保持不变。
 */
object LauncherIconSwitcher {

    /** 白底黑线别名：刻意沿用旧的 MainActivity 组件名，保证老用户桌面图标不消失 */
    private const val ALIAS_LIGHT =
        "io.github.zenqingtao.nearfold.MainActivity"

    /** 黑底白线别名 */
    private const val ALIAS_DARK =
        "io.github.zenqingtao.nearfold.MainActivityDark"

    /**
     * 按偏好同步桌面图标。
     *
     * 幂等：可以反复调用。启动时调用一次即可保证状态与偏好一致
     * （例如备份恢复、或用户从旧版本升级后首次启动）。
     *
     * @return true 表示设置成功；false 表示系统拒绝（极少数定制 ROM）
     */
    fun apply(context: Context, style: String): Boolean {
        val target = when (AppIconStyle.normalize(style)) {
            AppIconStyle.DARK -> ALIAS_DARK
            else -> ALIAS_LIGHT
        }
        // 另一个别名需要被禁用，保证桌面只有一个入口
        val other = if (target == ALIAS_LIGHT) ALIAS_DARK else ALIAS_LIGHT

        val pm = context.packageManager
        return try {
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, target),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            true
        } catch (e: Exception) {
            // 某些定制 ROM 会对隐藏/显示组件做限制，失败时保持原状态即可，
            // 不影响应用正常使用，只是图标不切换。
            false
        }
    }

    /**
     * 读取当前实际启用的别名，返回 `light` / `dark` / null（都没启用）。
     *
     * 仅用于诊断显示，正常流程以偏好值为准。
     */
    fun currentEnabled(context: Context): String? {
        val pm = context.packageManager
        return try {
            val light = pm.getComponentEnabledSetting(
                ComponentName(context.packageName, ALIAS_LIGHT)
            )
            val dark = pm.getComponentEnabledSetting(
                ComponentName(context.packageName, ALIAS_DARK)
            )
            when {
                dark == PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> AppIconStyle.DARK
                light == PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> AppIconStyle.LIGHT
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}