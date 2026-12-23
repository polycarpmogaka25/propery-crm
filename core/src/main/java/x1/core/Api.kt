package x1.core

import kotlinx.coroutines.*
import okhttp3.*
import java.util.UUID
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
    var profile=JSONObject()
        private set
    val displayName get()=profile.s("fullName").ifBlank { profile.s("email") }
    private val demo get()=base.isBlank()
    @Volatile private var token = ""
    val signedIn get() = token.isNotBlank()
    fun logout() { token=""; profile=JSONObject(); role=Role.TENANT }

    suspend fun signIn(method:String, body:JSONObject) {
        check(!demo && !signedIn && method in setOf("register","login","google"))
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
            profile=me
            token=jwt
        } catch (e:Exception) { logout(); throw e }
    }

    suspend fun execute(op:Operation,id:String="",body:JSONObject=JSONObject(),key:String?=null):Any {
        val session=token
        check(op.permits(if(session.isBlank()) null else role)) { "This action is unavailable for your account." }
        if(op.verb!="GET") op.validate(role,body)
        if(op==Operation.initiate) validId(requireNotNull(key))
        val result=request(op.url(id),op.verb,if(op.verb=="GET") null else body,session,key)
        check(session==token) { "Session changed." }
        if(op==Operation.getProfile && result is JSONObject) {
            if(result.s("role").removePrefix("ROLE_")!=role.name) throw Expired()
            profile=result
        }
        return result
    }
    private suspend fun one(path:String,verb:String,body:JSONObject)=request(path,verb,body) as JSONObject

    private suspend fun request(path:String,verb:String,body:JSONObject?,session:String=token,key:String?=null):Any = withContext(Dispatchers.IO) {
        check(!demo)
        require(base.startsWith("https://")) { "Configure an HTTPS API origin." }
        val request=Request.Builder().url(base.trimEnd('/')+"/api/"+path)
            .header("Accept","application/json")
            .header("ngrok-skip-browser-warning","1")
            .apply { key?.let { header("Idempotency-Key",it) } }
            .method(verb,body?.toString()?.toRequestBody("application/json".toMediaType()))
            .apply { if(session.isNotEmpty()) header("Authorization","Bearer $session") }.build()
        client.newCall(request).execute().use { response ->
            val raw=response.body?.string().orEmpty()
            if(response.code==401 && session.isNotEmpty()) throw Expired()
            if(!response.isSuccessful) {
                val msg=runCatching { JSONObject(raw).let { it.s("error").ifBlank { it.s("message") }.take(180) } }.getOrDefault("")
                error(if(path=="users/google" && response.code==401) "Google verification failed. Check the configured web client ID and try again."
                      else if(path=="work-items" && response.code==404) "The server needs the work inbox update. Use All services in the meantime."
                      else if(response.code==401) "Sign-in failed. If you registered with Google, continue with Google."
                      else msg.ifBlank { "Request failed (HTTP ${response.code}). Refresh and try again." })
            }
            if(raw.isBlank()) return@withContext JSONObject()
            val value=JSONTokener(raw.ifBlank { "{}" }).nextValue()
            (value as? JSONObject)?.opt("data") ?: value
        }
    }
}
