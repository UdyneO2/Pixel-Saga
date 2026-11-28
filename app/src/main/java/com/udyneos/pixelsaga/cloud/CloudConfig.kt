package com.udyneos.pixelsaga.cloud

import com.udyneos.pixelsaga.BuildConfig

/**
 * Nilai diisi saat build lewat environment variable PS_WEB_CLIENT_ID dan PS_SCRIPT_URL
 * (lihat SETUP_CLOUD.md). Kalau kosong, game berjalan penuh sebagai tamu.
 */
object CloudConfig {
    val webClientId: String = BuildConfig.WEB_CLIENT_ID
    val scriptUrl: String = BuildConfig.SCRIPT_URL
    val enabled: Boolean get() = webClientId.isNotBlank() && scriptUrl.isNotBlank()
}
