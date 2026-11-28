package com.udyneos.pixelsaga.cloud

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

class GoogleAccount(val idToken: String, val displayName: String)

object GoogleAuth {
    /** Login lewat Credential Manager. Hasilnya ID token yang diverifikasi di Apps Script. */
    suspend fun signIn(activity: Activity): Result<GoogleAccount> {
        return try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(CloudConfig.webClientId)
                .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(GoogleAccount(google.idToken, google.displayName ?: google.id))
            } else {
                Result.failure(IllegalStateException("Jenis kredensial tidak dikenal"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
