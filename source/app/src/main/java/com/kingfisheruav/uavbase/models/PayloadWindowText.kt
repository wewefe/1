package com.kingfisheruav.uavbase.models

internal class PayloadWindowText private constructor(private val readings: String, private val full: String) {
    fun display(showSettings: Boolean): String = if (showSettings) full else readings

    data class Parameters(val scan: Int?, val angle: String?, val speed: String?, val sensitivity: Int?)

    companion object {
        private val hintFields = Regex("""[,，;；\n]""")
        private val heading = Regex("""^\s*(?:设置(?:参数)?|settings?)\s*[:：=]\s*""", RegexOption.IGNORE_CASE)
        private val assignment = Regex("""\s*[:：=]\s*""")

        fun parametersFromHint(text: String): Parameters {
            val fields = text.split(hintFields).mapNotNull { field ->
                val parts = field.replaceFirst(heading, "").trim().split(assignment, limit = 2)
                if (parts.size == 2 && parts[1].isNotBlank()) parts[0].lowercase() to parts[1].trim() else null
            }.toMap()
            fun value(vararg names: String) = names.firstNotNullOfOrNull(fields::get)
            val scan = when (value("环形扫描", "扫摆", "ring scan", "swing")?.lowercase()) {
                "1", "y", "on", "已开启", "开启" -> 1
                "0", "n", "off", "已关闭", "关闭" -> 0
                else -> null
            }
            val sensitivity = when (value("灵敏度", "sensitivity")?.lowercase()) {
                "高", "high", "0" -> 0
                "常规", "normal", "1" -> 1
                else -> null
            }
            return Parameters(scan,
                value("角度", "转动角度", "旋转角度", "扫描角度", "angle", "rotation angle", "scan angle"),
                value("速度", "转动速度", "旋转速度", "扫描速度", "speed", "rotation speed", "scan speed"), sensitivity)
        }

        fun fromReadings(readings: String, settings: String) = PayloadWindowText(readings, "$readings\n$settings")

        // Some payloads supply a formatted hint before the first telemetry packet.
        private val settingField = Regex(
            """^\s*(?:设置(?:参数)?|settings?|扫摆|环形扫描|ring scan|swing|角度|速度|angle|speed|灵敏度|sensitivity|单圈时间|lap time|(?:旋转|转动|扫描)(?:角度|速度)|(?:rotation|scan) (?:angle|speed))\s*[:：=]""",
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
