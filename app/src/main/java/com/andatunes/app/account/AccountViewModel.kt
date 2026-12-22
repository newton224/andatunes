package com.andatunes.app.account

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andatunes.app.BuildConfig
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

/** Intro and sign-in state, plus the profile kept on this phone. */
class AccountViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("account", Context.MODE_PRIVATE)

    private val auth: FirebaseAuth? = if (
        BuildConfig.firebaseApiKey.isEmpty() || BuildConfig.firebaseAppId.isEmpty() || BuildConfig.firebaseProjectId.isEmpty()
    ) null else runCatching {
        val firebase = FirebaseApp.getApps(app).firstOrNull() ?: FirebaseApp.initializeApp(
            app,
            FirebaseOptions.Builder()
                .setApiKey(BuildConfig.firebaseApiKey)
                .setApplicationId(BuildConfig.firebaseAppId)
                .setProjectId(BuildConfig.firebaseProjectId)
                .build(),
        )
        FirebaseAuth.getInstance(firebase)
    }.getOrNull()

    var introDone by mutableStateOf(prefs.getBoolean("introDone", false)); private set
    var loginDone by mutableStateOf(prefs.getBoolean("loginDone", false)); private set
    var name by mutableStateOf(prefs.getString("name", "").orEmpty()); private set
    var bio by mutableStateOf(prefs.getString("bio", "").orEmpty()); private set
    var photo by mutableStateOf(prefs.getString("photo", null)); private set
    var email by mutableStateOf(auth?.currentUser?.email); private set
    var signedIn by mutableStateOf(auth?.currentUser != null); private set
    var busy by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    private val facebook = CallbackManager.Factory.create()

    fun finishIntro() {
        introDone = true
        prefs.edit().putBoolean("introDone", true).apply()
    }

    fun finishLogin() {
        loginDone = true
        prefs.edit().putBoolean("loginDone", true).apply()
    }

    fun showLogin() {
        loginDone = false
        prefs.edit().putBoolean("loginDone", false).apply()
    }

    fun saveProfile(newName: String, newBio: String) {
        name = newName.trim()
        bio = newBio.trim()
        prefs.edit().putString("name", name).putString("bio", bio).apply()
        message = "Profile saved"
    }

    fun setPhoto(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    // A new name each time so the old picture is not shown from cache.
                    val file = File(app.filesDir, "avatar-${System.currentTimeMillis()}")
                    app.contentResolver.openInputStream(uri)!!.use { input ->
                        file.outputStream().use { input.copyTo(it) }
                    }
                    app.filesDir.listFiles()?.filter { it.name.startsWith("avatar-") && it != file }
                        ?.forEach { it.delete() }
                    Uri.fromFile(file).toString()
                }.getOrNull()
            }
            if (saved == null) message = "Could not use that picture" else {
                photo = saved
                prefs.edit().putString("photo", saved).apply()
            }
        }
    }

    private fun ready(): FirebaseAuth? {
        if (auth == null) message = "Sign-in is not set up yet. Tap Skip to use the app."
        return auth
    }

    private fun signedIn(user: FirebaseUser) {
        signedIn = true
        email = user.email
        if (name.isEmpty()) {
            name = user.displayName.orEmpty()
            prefs.edit().putString("name", name).apply()
        }
        if (photo == null) {
            photo = user.photoUrl?.toString()
            prefs.edit().putString("photo", photo).apply()
        }
        finishLogin()
    }

    private fun attempt(block: suspend (FirebaseAuth) -> Unit) {
        val a = ready() ?: return
        if (busy) return
        viewModelScope.launch {
            busy = true
            try {
                block(a)
            } catch (e: GetCredentialCancellationException) {
                // The user closed the sheet.
            } catch (e: Exception) {
                message = e.localizedMessage ?: "Sign-in failed"
            }
            busy = false
        }
    }

    fun emailSignIn(address: String, password: String, create: Boolean) {
        if (address.isBlank() || password.length < 6) {
            message = "Enter your email and a password of at least 6 characters"
            return
        }
        attempt { a ->
            val result = if (create) a.createUserWithEmailAndPassword(address.trim(), password).await()
            else a.signInWithEmailAndPassword(address.trim(), password).await()
            signedIn(result.user!!)
        }
    }

    fun resetPassword(address: String) {
        if (address.isBlank()) {
            message = "Enter your email first"
            return
        }
        attempt { a ->
            a.sendPasswordResetEmail(address.trim()).await()
            message = "Check your email for a reset link"
        }
    }

    fun google(activity: Activity) {
        if (BuildConfig.googleWebClientId.isEmpty()) {
            message = "Google sign-in is not set up yet"
            return
        }
        attempt { a ->
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.googleWebClientId).build())
                .build()
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            check(
                credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
            ) { "Google sign-in failed" }
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            signedIn(a.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user!!)
        }
    }

    /** GitHub and X sign in through a secure browser page run by Firebase. */
    fun web(activity: Activity, providerId: String) = attempt { a ->
        val provider = OAuthProvider.newBuilder(providerId).build()
        val pending = a.pendingAuthResult ?: a.startActivityForSignInWithProvider(activity, provider)
        signedIn(pending.await().user!!)
    }

    fun facebook(activity: Activity) {
        val a = ready() ?: return
        if (!BuildConfig.facebookReady) {
            message = "Facebook sign-in is not set up yet"
            return
        }
        @Suppress("DEPRECATION")
        if (!FacebookSdk.isInitialized()) FacebookSdk.sdkInitialize(activity.applicationContext)
        val manager = LoginManager.getInstance()
        manager.registerCallback(facebook, object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                val credential = FacebookAuthProvider.getCredential(result.accessToken.token)
                attempt { signedIn(a.signInWithCredential(credential).await().user!!) }
            }
            override fun onCancel() {}
            override fun onError(error: FacebookException) {
                message = error.localizedMessage ?: "Facebook sign-in failed"
            }
        })
        manager.logIn(activity as ActivityResultRegistryOwner, facebook, listOf("email", "public_profile"))
    }

    fun signOut() {
        auth?.signOut()
        if (BuildConfig.facebookReady && FacebookSdk.isInitialized()) LoginManager.getInstance().logOut()
        signedIn = false
        email = null
    }
}
