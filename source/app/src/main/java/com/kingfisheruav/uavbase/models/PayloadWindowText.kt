package com.kingfisheruav.uavbase.models

internal class PayloadWindowText private constructor(private val readings: String, private val full: String) {
    fun display(showSettings: Boolean): String = if (showSettings) full else readings

    companion object {
        fun fromReadings(readings: String, settings: String) = PayloadWindowText(readings, "$readings\n$settings")

        // Some payloads supply a formatted hint before the first telemetry packet.
        private val settingField = Regex(
            """^\s*(?:设置(?:参数)?|settings?|扫摆|swing|灵敏度|sensitivity|单圈时间|lap time|(?:旋转|转动)(?:角度|速度)|rotation (?:angle|speed))\s*[:：=]""",
            RegexOption.IGNORE_CASE
        )
        private val fieldSeparator = Regex("[,，;；]")

        fun fromPayloadHint(text: String): PayloadWindowText {
            val readings = text.lineSequence().mapNotNull { line ->
                val fields = line.split(fieldSeparator)
                val visible = fields.filterNot(settingField::containsMatchIn)
                when {
                    visible.size == fields.size -> line
                    visible.all { it.isBlank() } -> null
                    else -> visible.filter { it.isNotBlank() }.joinToString(", ") { it.trim() }
                }
            }.joinToString("\n").trimEnd()
            return PayloadWindowText(readings, text)
        }
    }
}
