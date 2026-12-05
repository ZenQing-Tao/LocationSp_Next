package io.github.zenqingtao.nearfold.utils

/**
 * 桌面图标样式偏好。
 *
 * 本项目提供两套桌面图标，配色互为反色：
 * - [LIGHT] 白底黑线（默认档）
 * - [DARK]  黑底白线
 *
 * 与 [AppThemeMode] 一样刻意用字符串常量而非 enum，值直接写进
 * SharedPreferences，便于对未知历史值做容错回落。
 *
 * 实现方式基于 `activity-alias`：manifest 里为两套图标各声明一个
 * 指向同一 Activity 的别名，同一时刻只启用其中一个。桌面读的是
 * 「当前启用别名」的 icon，所以切换后桌面图案会跟着变。
 *
 * 注意：通知栏小图标与「设置 → 应用信息」页的图标取自
 * `<application android:icon>`，不随别名切换而变化，这是平台限制。
 */
object AppIconStyle {
    /** 白底黑线（默认） */
    const val LIGHT = "light"

    /** 黑底白线 */
    const val DARK = "dark"

    fun all(): List<String> = listOf(LIGHT, DARK)

    /**
     * 归一到合法值。
     *
     * 历史版本没有这个配置项，[raw] 为 null 时回落到默认 [LIGHT]；
     * 出现任何无法识别的值时同样回落，避免 manifest 里两个别名
     * 都不匹配导致桌面无图标。
     */
    fun normalize(raw: String?): String =
        if (raw != null && all().contains(raw)) raw else LIGHT
}