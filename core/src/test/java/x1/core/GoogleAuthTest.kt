package x1.core

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Test

class GoogleAuthTest {
    private fun client(handler:(Request)->Pair<Int,String>):Api {
        val stub=OkHttpClient.Builder().addInterceptor { chain ->
            val req=chain.request()
            val (code,text)=handler(req)
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                .code(code).message("test").body(text.toResponseBody()).build()
        }.build()
        return Api("https://crm.example","test.apps.googleusercontent.com",stub)
    }
    @Test fun exchangesTokenAndTrustsProfileRole()=runBlocking {
        for(role in listOf(Role.TENANT,Role.AGENT)) {
            val calls=mutableListOf<String>()
            val api=client { req ->
                calls.add(req.url.encodedPath)
                if(req.method=="POST") {
                    val buffer=Buffer()
                    req.body!!.writeTo(buffer)
                    val fields=JSONObject(buffer.readUtf8())
                    check(fields.length()==2 && fields.s("idToken")=="google-token" && fields.s("role")=="TENANT")
                    check(req.header("Authorization")==null)
                    200 to """{"token":"session","role":"$role"}"""
                } else {
                    check(req.header("Authorization")=="Bearer session")
                    200 to """{"role":"$role","fullName":"Alex"}"""
                }
            }
            api.googleSignIn("google-token")
            check(calls==listOf("/api/users/google","/api/users/me"))
            check(api.signedIn && api.role==role && api.displayName=="Alex")
            api.logout()
            check(!api.signedIn)
        }
    }
    @Test fun rejectsInvalidOrDisabledAccounts()=runBlocking {
        for(code in listOf(401,403)) {
            val api=client { code to """{"error":"Account unavailable"}""" }
            check(runCatching { api.googleSignIn("invalid") }.isFailure)
            check(!api.signedIn)
        }
    }
    @Test fun profileFailureDoesNotLeaveSession()=runBlocking {
        val api=client { if(it.method=="POST") 200 to """{"token":"sample"}""" else 401 to "{}" }
        check(runCatching { api.googleSignIn("test") }.exceptionOrNull() is Expired)
        check(!api.signedIn)
    }
    @Test fun demoCannotClaimGoogleSuccess()=runBlocking {
        val api=Api("","")
        check(runCatching { api.googleSignIn("test") }.isFailure)
        check(!api.signedIn)
    }
}
