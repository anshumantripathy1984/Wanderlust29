package com.example.online

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.TextOnLight
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object GoogleAuthManager {

    private const val TAG = "GoogleAuthManager"

    suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
        Firebase.auth.currentUser?.let { return it }
        val activity = context.findActivity() ?: return null
        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(activity.getString(R.string.default_web_client_id))
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            signInWithGoogleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent auto sign-in cancelled (${e.type}): ${e.errorMessage}", e)
            null
        } catch (e: GetCredentialException) {
            Log.d(TAG, "Silent auto sign-in skipped (${e.type}): ${e.errorMessage}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Silent auto sign-in error", e)
            null
        }
    }

    suspend fun signInWithGoogleButton(context: Context): Result<FirebaseUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to open Google Sign-In without an active screen."))
        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInOption = GetSignInWithGoogleOption.Builder(
                activity.getString(R.string.default_web_client_id)
            ).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val user = signInWithGoogleCredential(result.credential)
                ?: return Result.failure(IllegalStateException("Google Sign-In did not return a user."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled/closed (${e.type}): ${e.errorMessage}", e)
            Result.failure(e)
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials returned (${e.type}): ${e.errorMessage}", e)
            Result.failure(
                IllegalStateException(
                    "No eligible Google account available for sign-in (${e.errorMessage ?: "verify a Google account is signed in on this phone and allowed in OAuth consent settings"})."
                )
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Interactive Google Sign-In failed (${e.type}): ${e.errorMessage}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.message
                ?: "Google Sign-In failed"
            Result.failure(IllegalStateException("$detail [${e.type}]", e))
        } catch (e: Exception) {
            Log.e(TAG, "Interactive Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    fun formatSignInFailure(error: Throwable): String {
        return when (error) {
            is GetCredentialCancellationException -> {
                val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                if (detail != null && !detail.contains("cancelled by the user", ignoreCase = true)) {
                    "Google Sign-In could not complete: $detail"
                } else {
                    "Google Sign-In was cancelled or blocked. Note: for other Gmail accounts to sign in, the project's Google Cloud OAuth Consent Screen must be published to Production (or each Gmail added as a Test User) with this APK's SHA-1 registered in Firebase."
                }
            }
            is NoCredentialException -> {
                val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: "verify a Google account is signed in on this phone and allowed in OAuth consent settings"
                "No eligible Google account available for sign-in ($detail)."
            }
            is GetCredentialException -> {
                val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: error.message
                    ?: "Google Sign-In failed"
                "$detail [${error.type}]"
            }
            else -> error.message?.takeIf { it.isNotBlank() } ?: "Google Sign-In failed."
        }
    }

    private suspend fun signInWithGoogleCredential(credential: androidx.credentials.Credential): FirebaseUser? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
            val authCredential = GoogleAuthProvider.getCredential(googleToken.idToken, null)
            return Firebase.auth.signInWithCredential(authCredential).await().user
        }
        return null
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            Firebase.auth.signOut()
            runCatching {
                CredentialManager.create(context.findActivity() ?: context)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = IvoryCard,
            contentColor = TextOnLight,
            disabledContainerColor = IvoryCard.copy(alpha = 0.65f),
            disabledContentColor = TextOnLight.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.5.dp, AntiqueGold),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("google_sign_in_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = EmeraldDeep
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = EmeraldDeep,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isLoading) "Signing in..." else "Sign in with Google",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextOnLight
            )
        }
    }
}
