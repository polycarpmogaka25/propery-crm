package x1.core

import org.json.JSONObject
import java.math.BigDecimal
import java.util.UUID

enum class Role(val code:Char) { TENANT('T'), AGENT('G'), CARETAKER('C'), ADMIN('A'), LANDLORD('L') }

fun minor(input:String):Long {
    val raw=input.trim()
    require(Regex("[0-9]{1,14}([.][0-9]{1,2})?").matches(raw)) { "Enter a KES amount with up to two decimals." }
    return BigDecimal(raw).movePointRight(2).longValueExact()
}
fun validId(value:String):String {
    require(runCatching { UUID.fromString(value).toString().equals(value,true) }.getOrDefault(false)) { "Enter the full record ID." }
    return value
}
fun Operation.url(id:String):String {
    if(!path.contains('{')) return path
    if(this==Operation.queryMpesa) require(id.matches(Regex("[A-Za-z0-9_-]{1,180}"))) { "Invalid checkout reference." }
    else validId(id)
    return path.substringBefore('{')+id+path.substringAfter('}')
}
fun Operation.options(field:String,role:Role):List<String> = when(field) {
    "role" -> listOf("AGENT","CARETAKER","LANDLORD")+if(role==Role.ADMIN) listOf("ADMIN") else emptyList()
    "unitType" -> listOf("BEDSITTER","ONE_BEDROOM","TWO_BEDROOM","THREE_BEDROOM")
    "paymentMethod" -> listOf("MPESA","BANK_TRANSFER","CHEQUE")
    "purpose" -> listOf("MOVE_IN_DEPOSIT","MOVE_IN_RENT","MONTHLY_RENT")
    "priority" -> listOf("MEDIUM","LOW","HIGH","URGENT")+if(this==Operation.create) listOf("EMERGENCY") else emptyList()
    "category" -> listOf("PLUMBING","ELECTRICAL","STRUCTURAL","APPLIANCE","SECURITY","OTHER")
    "decision" -> if(this==Operation.verifyDirect) listOf("VERIFIED","REJECTED") else listOf("APPROVED","REJECTED")
    "payer" -> listOf("LANDLORD","TENANT")
    "outcome" -> listOf("MATCHED","CONFIRMED_FAILED","DUPLICATE","RETURNED")
    "status" -> when(this) {
        Operation.updateStatus -> if(role==Role.TENANT) listOf("CANCELLED") else listOf("CONFIRMED","RESCHEDULED","COMPLETED","CANCELLED","DECLINED","HOST_NO_SHOW","TENANT_NO_SHOW")
        Operation.update -> if(role==Role.TENANT) listOf("WITHDRAWN") else listOf("ACKNOWLEDGED","INSPECTION_SCHEDULED","COMPLETED")
        Operation.updateStatus_1 -> listOf("IN_PROGRESS","RESOLVED","CLOSED")
        else -> emptyList()
    }
    else -> emptyList()
}
fun Operation.validate(role:Role,data:JSONObject) {
    for(field in fields.split(" ").filter { it.isNotBlank() }) {
        val k=field.removeSuffix("?")
        val value=data.s(k)
        if(!field.endsWith("?")) require(value.isNotBlank()) { "Complete the required fields." }
        if(value.isBlank()) continue
        if(k.endsWith("Id")) validId(value)
        val choices=options(k,role)
        if(choices.isNotEmpty()) require(value in choices) { "Action unavailable for your role." }
    }
    when(this) {
        Operation.initiate -> {
            val amount=data.optLong("amountMinor")
            require(amount>0 && data.s("currency")=="KES") { "Enter a positive KES amount." }
            if(data.s("paymentMethod")=="MPESA") {
                require(amount%100==0L && amount/100<=Int.MAX_VALUE) { "M-Pesa requires whole shillings." }
                require(data.s("phoneNumber").matches(Regex("254[71][0-9]{8}"))) { "Use 2547 or 2541 followed by eight digits." }
                require(data.s("transactionReference").isBlank())
            } else require(data.s("transactionReference").isNotBlank()) { "Enter the bank or cheque reference." }
        }
        Operation.updateStatus -> if(data.s("status")=="RESCHEDULED") require(data.has("rescheduledAt")) { "Select a new appointment." }
        Operation.confirmPayout -> require(data.s(if(data.optBoolean("succeeded")) "providerReceipt" else "failureReason").isNotBlank()) { "Enter the provider receipt or failure reason." }
        Operation.submitQuote -> require(data.optLong("totalMinor")>0)
        Operation.approveRefund -> require(data.optLong("refundMinor")>0)
        Operation.createProperty -> {
            if(role==Role.ADMIN) require(data.s("landlordId").isNotBlank()) { "Select the landlord ID." }
            Operation.createUnit.validate(role,data.getJSONArray("units").getJSONObject(0))
        }
        Operation.createUnit,Operation.submitListing -> require(data.optLong("rentMinor")>0) { "Monthly rent must be positive." }
        else -> Unit
    }
}
