package x1.core

import java.util.UUID
import java.security.MessageDigest
import org.json.JSONObject

data class PaymentReferences(val invoice:String=UUID.randomUUID().toString(),val key:String=UUID.randomUUID().toString()) {
    fun encode()="$invoice/$key"
    companion object {
        fun obtain(previous:String?)=if(previous==null) PaymentReferences()
            else PaymentReferences(validId(previous.substringBefore('/')),validId(previous.substringAfter('/')))
        fun fingerprint(user:String,data:JSONObject):String {
            val parts=listOf(user)+listOf("unitId","purpose","paymentMethod","amountMinor","currency","phoneNumber","transactionReference").map { data.s(it) }
            val bytes=parts.joinToString("") { "${it.length}:$it" }.toByteArray()
            return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        }
    }
}
