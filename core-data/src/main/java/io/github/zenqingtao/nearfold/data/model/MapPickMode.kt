package io.github.zenqingtao.nearfold.data.model

/**
 * 地图选点方式。
 *
 * 图上有两种把「屏幕上的位置」变成「要模拟的坐标」的方式，二者互斥：
 *
 * - [CENTER]（默认）：拖动地图，停手后屏幕正中心那个点被确认。
 *   屏幕中央有十字准心，视野即选框。这是历史行为，升级用户默认落在这里，感知不到变化。
 * - [TAP]：直接点地图上任意位置，该点被确认。
 *   此时拖动地图只是平移视野，不改变已选点，因此十字准心隐藏。
 *
 * 之所以默认 [CENTER] 而不是 [TAP]：换包名会让所有用户重装，
 * 但即便不考虑这一点，选点方式属于核心交互，默认值一变就会被当成 bug 上报。
 *
 * 存储形式见 [io.github.zenqingtao.nearfold.utils.SettingsManager.mapPickMode]：
 * 落盘用 `name` 字符串，读取时对未知历史值容错回落 [CENTER]。
 */
enum class MapPickMode {
    /** 视觉中心选点：拖动地图，中心点即选点。默认。 */
    CENTER,

    /** 点击选点：点哪里选哪里，拖动只平移视野。 */
    TAP;

    /** 是否由「拖动地图」驱动选点。 */
    val picksByCamera: Boolean get() = this == CENTER

    /** 是否由「点击地图」驱动选点。 */
    val picksByTap: Boolean get() = this == TAP

    companion object {
        /** 容错解析：任何无法识别的历史值都退回 [CENTER]，保证升级后行为不变。 */
        fun fromName(raw: String?): MapPickMode =
            entries.firstOrNull { it.name == raw } ?: CENTER
    }
}