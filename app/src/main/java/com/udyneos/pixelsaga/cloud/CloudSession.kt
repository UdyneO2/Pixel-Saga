package com.udyneos.pixelsaga.cloud

import android.app.Activity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.udyneos.pixelsaga.R
import com.udyneos.pixelsaga.game.SaveStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Keadaan login dan sinkronisasi. Token ID Google berlaku sekitar satu jam,
 * jadi unggahan otomatis hanya jalan saat token masih segar.
 */
object CloudSession {
    var account by mutableStateOf<GoogleAccount?>(null)
    var status by mutableStateOf("")
    /** Naik tiap kali save lokal diganti dari cloud, supaya layar judul membaca ulang. */
    var revision by mutableIntStateOf(0)

    private var tokenAt = 0L
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun tokenFresh(): Boolean =
        account != null && System.currentTimeMillis() - tokenAt < 50 * 60_000L

    /** Login, lalu samakan save lokal dengan cloud: yang progresnya lebih tinggi menang. */
    suspend fun signInAndSync(activity: Activity, save: SaveStore) {
        status = activity.getString(R.string.cloud_syncing)
        val result = GoogleAuth.signIn(activity)
        val acc = result.getOrNull()
        if (acc == null) {
            status = activity.getString(R.string.cloud_signin_failed)
            return
        }
        account = acc
        tokenAt = System.currentTimeMillis()
        try {
            val cloud = CloudClient.load(acc.idToken)
            val localScore = save.loadState().score()
            if (cloud != null && (!save.hasCharacter() || cloud.second > localScore)) {
                save.importAll(cloud.first)
                revision++
                status = activity.getString(R.string.cloud_restored)
                return
            }
            if (save.hasCharacter()) {
                CloudClient.save(acc.idToken, save.exportAll(), displayName(save, acc))
            }
            status = activity.getString(R.string.cloud_synced)
        } catch (e: Exception) {
            status = activity.getString(R.string.cloud_failed)
        }
    }

    /** Unggah save lokal. Diam-diam gagal kalau token habis atau jaringan putus. */
    suspend fun upload(save: SaveStore): Boolean {
        val acc = account ?: return false
        if (!tokenFresh() || !save.hasCharacter()) return false
        return try {
            CloudClient.save(acc.idToken, save.exportAll(), displayName(save, acc))
            true
        } catch (e: Exception) {
            false
        }
    }

    fun uploadAsync(save: SaveStore) {
        scope.launch { upload(save) }
    }

    fun signOut() {
        account = null
        status = ""
    }

    private fun displayName(save: SaveStore, acc: GoogleAccount): String =
        save.loadAppearance().name.ifBlank { acc.displayName }
}
