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
    @Test fun pendingStkAndReceipt()=runBlocking {
        val ref=PaymentReferences()
        val unit=java.util.UUID.randomUUID().toString()
        val payment=java.util.UUID.randomUUID().toString()
        val api=client { request ->
            val path=request.url.encodedPath
            if(path!="/api/users/login") check(request.header("Authorization")=="Bearer jwt")
            when(path) {
                "/api/users/login" -> 200 to """{"token":"jwt"}"""
                "/api/users/me" -> 200 to """{"role":"TENANT"}"""
                "/api/payments" -> {
                    check(request.header("Idempotency-Key")==ref.key)
                    val data=JSONObject(Buffer().also { request.body!!.writeTo(it) }.readUtf8())
                    check(data.s("invoiceId")==ref.invoice && !data.has("transactionReference"))
                    202 to """{"id":"$payment","status":"PENDING","checkoutRequestId":"ws_1"}"""
                }
                "/api/payments/mpesa/query/ws_1" -> 200 to """{"status":"COMPLETED"}"""
                "/api/payments/$payment" -> 200 to """{"receipt":"ABC"}"""
                else -> error(path)
            }
        }
        api.signIn("login",JSONObject())
        val data=obj("unitId" to unit,"invoiceId" to ref.invoice,"paymentMethod" to "MPESA","currency" to "KES",
            "phoneNumber" to "254712345678","amountMinor" to 5000,"purpose" to "MONTHLY_RENT")
        val result=api.execute(Operation.initiate,body=data,key=ref.key) as JSONObject
        check(result.s("status")=="PENDING")
        check((api.execute(Operation.queryMpesa,result.s("checkoutRequestId")) as JSONObject).s("status")=="COMPLETED")
        check((api.execute(Operation.getOne,payment) as JSONObject).s("receipt")=="ABC")
    }
}
