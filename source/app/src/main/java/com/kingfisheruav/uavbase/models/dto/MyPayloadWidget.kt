package com.kingfisheruav.uavbase.models.dto

import dji.sdk.keyvalue.value.payload.CustomizeRcButtonConfig
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.v5.manager.aircraft.payload.data.bean.IconFilePath
import dji.v5.manager.aircraft.payload.data.bean.SubItems
import dji.v5.manager.aircraft.payload.widget.PayloadWidget

class MyPayloadWidget: PayloadWidget() {
    var sWidgetType: WidgetType? = null
    var sWidgetIndex = 0
    var sWidgetValue = 0
    var sWidgetName: String? = null
    var sHintMessage: String? = null
    var sIconFilePath: IconFilePath? = null
    var sSubItemsList: MutableList<SubItems?>? = null
    var sCustomizeRCButtonsConfig: CustomizeRcButtonConfig? = null

    override fun getCustomizeRCButtonsConfig(): CustomizeRcButtonConfig? {
        return sCustomizeRCButtonsConfig
    }

    override fun getIconFilePath(): IconFilePath? {
        return sIconFilePath
    }

    override fun getHintMessage(): String? {
        return sHintMessage
    }

    override fun getWidgetIndex(): Int {
        return sWidgetIndex
    }

    override fun getSubItemsList(): MutableList<SubItems?>? {
        return sSubItemsList
    }

    override fun getWidgetName(): String? {
        return sWidgetName
    }

    override fun getWidgetType(): WidgetType? {
        return sWidgetType
    }

    override fun getWidgetValue(): Int {
        return sWidgetValue
    }
}