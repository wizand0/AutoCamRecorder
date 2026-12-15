package ru.wizand.autocamrecorder.util

import android.os.Build
import java.util.Locale
import ru.wizand.autocamrecorder.R

object OemGuidance {
    fun manufacturer(): String = Build.MANUFACTURER.lowercase(Locale.US)

    fun guidanceResId(): Int = when (manufacturer()) {
        "xiaomi", "redmi", "poco" -> R.string.oem_xiaomi
        "samsung" -> R.string.oem_samsung
        "huawei", "honor" -> R.string.oem_huawei
        "oppo", "realme", "oneplus" -> R.string.oem_oppo
        "vivo", "iqoo" -> R.string.oem_vivo
        else -> R.string.oem_generic
    }

    fun displayName(): String = Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.US) }
}
