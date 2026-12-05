package io.github.zenqingtao.nearfold.data.model

/**
 * 导入/导出时用户勾选了哪些分类。
 * API 密钥默认不勾选：分享场景下带上密钥等于泄露个人开发者配额，
 * 需要迁移设备的用户可以自己主动勾上。
 */
data class ImportExportSelection(
    val locations: Boolean = true,
    val savedLocations: Boolean = true,
    val savedRoutes: Boolean = true,
    val appCoordinateSystems: Boolean = true,
    /** 地图配置 + 路线模拟 + 运动真实度，作为同一板块「模拟设置」整体导出 */
    val settings: Boolean = true,
    /**
     * 个人步态模板。
     *
     * 默认关闭：它是用户真实走路时采样的生理特征，与地图源、配速档位这类
     * 偏好设置性质不同。分享设置文件给他人时不应连带带出。
     */
    val gaitTemplate: Boolean = false,
    val apiKeys: Boolean = false
) {
    /** 一项都没勾时不应该允许继续 */
    val hasAny: Boolean
        get() = locations || savedLocations || savedRoutes ||
                appCoordinateSystems || settings || gaitTemplate || apiKeys
}

/**
 * 各分类的条目数量。
 * 导出时是"当前设备上有多少"，导入时是"文件里有多少"，对话框据此显示数量并禁用空分类。
 * settings / apiKeys 是标量配置，用 0/1 表示有没有。
 */
data class ImportExportCounts(
    val locations: Int = 0,
    val savedLocations: Int = 0,
    val savedRoutes: Int = 0,
    val appCoordinateSystems: Int = 0,
    val settings: Int = 0,
    /** 有录制的步态模板时为 1，否则 0（0 会让对话框禁用该项） */
    val gaitTemplate: Int = 0,
    val apiKeys: Int = 0
)
