package com.kingfisheruav.uavbase.repository

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Database/association tests use Android Room without starting the DJI native flight runtime. */
class PhotoReceiptTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, Application::class.java.name, context)
}
