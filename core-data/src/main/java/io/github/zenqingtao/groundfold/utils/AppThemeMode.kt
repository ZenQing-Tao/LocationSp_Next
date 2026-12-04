package io.github.zenqingtao.groundfold.utils

/**
 * 界面深浅色偏好。
 *
 * 刻意用字符串常量而不是 enum：这里的值直接写进 SharedPreferences，
 * 字符串能保证与既有存储格式一致，也便于在 [io.github.zenqingtao.groundfold.utils.SettingsManager]
 * 里对未知历史值做容错回落。
 *
 * 默认 [SYSTEM] 保持向后兼容——升级上来的用户第一次打开仍然跟着系统走，
 * 不会因为本功能上线而突然换掉界面配色。
 */
object AppThemeMode {
    /** 跟随系统（默认） */
    const val SYSTEM = "system"

    /** 始终浅色 */
    const val LIGHT = "light"

    /** 始终深色 */
    const val DARK = "dark"

    fun all(): List<String> = listOf(SYSTEM, LIGHT, DARK)

    /**
     * 把偏好解析成「是否深色」。
     *
     * @param mode 用户选择的三档之一
     * @param systemIsDark 当前系统是否为深色（只在 [SYSTEM] 档用到）
     */
    fun resolveIsDark(mode: String, systemIsDark: Boolean): Boolean = when (mode) {
        LIGHT -> false
        DARK -> true
        else -> systemIsDark
    }

    /**
     * 把偏好换算成 `Configuration.UI_MODE_NIGHT_*` 值，供 Activity 的
     * `resources.configuration` 覆写使用。
     *
     * 只影响应用自身的 resources 解析，不写系统设置，也不触碰其他应用。
     * 返回 `0` 表示「不覆写」，交回系统原生行为。
     */
    fun uiModeNight(mode: String): Int = when (mode) {
        LIGHT -> android.content.res.Configuration.UI_MODE_NIGHT_NO.toInt()
        DARK -> android.content.res.Configuration.UI_MODE_NIGHT_YES.toInt()
        else -> 0
    }
}