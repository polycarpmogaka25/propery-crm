package x1.tenant

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.widget.LinearLayout
import androidx.credentials.*
import androidx.credentials.exceptions.*
import com.google.android.libraries.identity.googleid.*
import com.google.android.material.button.MaterialButton
import x1.ui.*

fun LinearLayout.googleButton(register:Boolean,click:()->Unit) {
    action(if(register) "Sign up with Google" else "Sign in with Google",true,click).apply {
        setBackgroundColor(Color.WHITE)
        setTextColor(Color.rgb(31,31,31))
        strokeColor=ColorStateList.valueOf(Color.rgb(116,119,117))
        strokeWidth=context.dp(1)
        cornerRadius=context.dp(24)
        iconGravity=MaterialButton.ICON_GRAVITY_TEXT_START
        iconTint=null
        iconSize=context.dp(20)
        iconPadding=context.dp(12)
        setIconResource(R.drawable.ic_google)
    }
}

suspend fun Login.googleAccess() {
    if(api.demo) {
        message("Google sign-in needs a connected server. Demo accounts use sample data only.")
        return
    }
    check(api.googleId.endsWith(".apps.googleusercontent.com")) { "Configure the Google web client ID first." }
    val activity=requireActivity()
    val manager=CredentialManager.create(activity)
    val option=GetSignInWithGoogleOption.Builder(api.googleId).build()
    val request=GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential=try {
        manager.getCredential(activity,request).credential
    } catch (_:GetCredentialCancellationException) {
        return
    } catch (_:NoCredentialException) {
        error("Add a Google account to this device and try again.")
    } catch (_:GetCredentialProviderConfigurationException) {
        error("Install or update Google Play services, then try again.")
    } catch (_:GetCredentialException) {
        error("Google sign-in is unavailable. Check your connection or use email.")
    }
    check(credential is CustomCredential &&
        credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "Google did not return an ID token."
    }
    val token=try {
        GoogleIdTokenCredential.createFrom(credential.data).idToken
    } catch (_:GoogleIdTokenParsingException) {
        error("Could not read the Google account. Please try again.")
    }
    api.googleSignIn(token)
    host.dashboard()
}

suspend fun clearGoogleSession(context:Context) {
    try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    } catch (_:ClearCredentialException) {
        // Local sign-out remains effective if the provider cannot clear its selection.
    }
}
