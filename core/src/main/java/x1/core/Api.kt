package x1.core

import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*

fun obj(vararg fields: Pair<String,Any>) = JSONObject().apply {
    fields.forEach { put(it.first,it.second) }
}
fun JSONObject.s(key:String) = optString(key,"").takeUnless { it=="null" }.orEmpty()
fun JSONArray.rows() = List(length()) { getJSONObject(it) }
class Expired : Exception()

class Api internal constructor(val base:String, val googleId:String, private val client:OkHttpClient) {
    constructor(base:String,googleId:String):this(base,googleId,defaultClient())
    companion object {
        private fun defaultClient()=OkHttpClient.Builder().retryOnConnectionFailure(false)
            .followRedirects(false).build()
    }
    suspend fun googleSignIn(idToken:String) {
        check(!demo) { "Connect the server before using Google." }
        require(idToken.isNotBlank()) { "Google did not return a token." }
        signIn("google",obj("idToken" to idToken,"role" to "TENANT"))
    }

    var role=Role.TENANT
        private set
    var displayName="Amani"
        private set
    fun explore(asRole:Role) {
        check(demo)
        role=asRole
        displayName=mapOf(Role.TENANT to "Amani", Role.AGENT to "Alex", Role.CARETAKER to "Sam", Role.ADMIN to "Grace", Role.LANDLORD to "Imani").getValue(role)
        token="demo"
    }
    val demo get() = base.isBlank()
    @Volatile private var token = ""
    val signedIn get() = token.isNotBlank()
    fun logout() { token="" }

    suspend fun signIn(method:String, body:JSONObject) {
        if(demo) { explore(Role.TENANT); return }
        val auth = one("users/$method","POST",body)
        val jwt = auth.s("token").ifBlank { auth.s("accessToken") }
        if (method=="register" && jwt.isEmpty()) {
            signIn("login",obj("email" to body.s("email"),"password" to body.s("password")))
            return
        }
        check(jwt.isNotBlank()) { "Missing login token. Check AuthResponse." }
        try {
            val me=request("users/me","GET",null,jwt) as JSONObject
            role=Role.valueOf(me.s("role").removePrefix("ROLE_"))
            displayName=me.s("fullName").ifBlank { me.s("email") }
            token=jwt
        } catch (e:Exception) { logout(); throw e }
    }

    suspend fun list(path:String):List<JSONObject> {
        val data=request(path,"GET",null)
        return ((data as? JSONArray) ?: (data as JSONObject).getJSONArray("content")).rows()
    }
    suspend fun one(path:String,verb:String="GET",body:JSONObject?=null) =
        request(path,verb,body) as JSONObject

    private suspend fun request(path:String,verb:String,body:JSONObject?,session:String=token):Any = withContext(Dispatchers.IO) {
        check(!demo)
        require(base.startsWith("https://")) { "Configure an HTTPS API origin." }
        val request=Request.Builder().url(base.trimEnd('/')+"/api/"+path)
            .method(verb,body?.toString()?.toRequestBody("application/json".toMediaType()))
            .apply { if(session.isNotEmpty()) header("Authorization","Bearer $session") }.build()
        client.newCall(request).execute().use { response ->
            val raw=response.body?.string().orEmpty()
            if(response.code==401 && session.isNotEmpty()) throw Expired()
            if(!response.isSuccessful) {
                val msg=runCatching { JSONObject(raw).let { it.s("error").ifBlank { it.s("message") }.take(180) } }.getOrDefault("")
                error(if(path=="users/google" && response.code==401) "Google verification failed. Check the configured web client ID and try again."
                      else if(response.code==401) "Sign-in failed. If you registered with Google, continue with Google."
                      else msg.ifBlank { "Request failed (HTTP ${response.code}). Refresh and try again." })
            }
            val value=JSONTokener(raw.ifBlank { "{}" }).nextValue()
            (value as? JSONObject)?.opt("data") ?: value
        }
    }
}
