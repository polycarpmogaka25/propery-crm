package x1.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.InputType.*
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import org.json.*
import x1.core.*
import x1.core.Operation.*
import java.time.*

private val flags=setOf("passed","ready","succeeded","readyForListing","tenantConsented","canCompleteDeparture","financialAuthority")
private val optionalMoney=setOf("approvalLimitMinor","disputedMinor","approvedDeductionsMinor","depositMinor","actualCostMinor")
private val titles=mapOf("woId" to "Work order ID","id" to "Record ID","validUntil" to "Quote expiry","token" to "Invitation token","checkoutRequestId" to "M-Pesa checkout ID","proposedById" to "Proposer ID","intendedMoveOutDate" to "Move-out date","phoneNumber" to "Phone number","maskedDestination" to "Masked refund destination")
private fun String.title()=titles[this] ?: if(endsWith("Minor")) removeSuffix("Minor").pretty()+" (KES)" else pretty()

private fun LinearLayout.dateField(key:String):()->String {
    var selected=""
    val button=action("Select "+key.title().lowercase(),true) {}
    val hint=label("",14,muted)
    button.setOnClickListener {
        val now=LocalDate.now()
        DatePickerDialog(context,{ _,y,m,d ->
            val day=LocalDate.of(y,m+1,d)
            if(key=="intendedMoveOutDate") {
                selected=day.toString()
                button.text=selected
                hint.text=if(day<now.plusDays(30)) "Short notice · under 30 days" else "Standard notice"
            } else TimePickerDialog(context,{ _,h,min ->
                val time=day.atTime(h,min).atZone(ZoneId.systemDefault())
                selected=time.toInstant().toString()
                button.text=day.toString()+" · "+time.toLocalTime()
                hint.text=ZoneId.systemDefault().id
            },10,0,true).show()
        },now.year,now.monthValue-1,now.dayOfMonth).apply {
            datePicker.minDate=System.currentTimeMillis()
            show()
        }
    }
    return { selected }
}

private fun ServicePage.widgets(box:LinearLayout,operation:Operation):()->JSONObject {
    val values=linkedMapOf<String,()->Any?>()
    val role=api.role
    val profile=api.profile
    val defaults=defaults
    val prior=defaults.s("prior")
    val fields=operation.fields.split(" ").filter(String::isNotBlank)
    for(spec in fields) {
        val k=spec.removeSuffix("?")
        val title=k.title()+if(spec.endsWith("?") && k !in flags && !k.endsWith("Minor")) " (optional)" else ""
        var options=operation.options(k,role)
        if(k=="status" && operation==updateStatus_1 && prior.isNotBlank())
            options=listOf(mapOf("OPEN" to "IN_PROGRESS","IN_PROGRESS" to "RESOLVED","RESOLVED" to "CLOSED").getValue(prior))
        when {
            k in setOf("invoiceId","rescheduleDateValid") -> continue
            k=="units" -> {
                box.label("First unit",19,ink,true)
                val nested=widgets(box,createUnit)
                values[k]={ JSONArray().put(nested()) }
            }
            k=="currency" -> values[k]={ "KES" }
            k=="landlordId" && role==Role.LANDLORD -> values[k]={ profile.s("id") }
            k=="unitId" && role==Role.TENANT && operation!=bookViewing -> {
                val units=(if(operation==initiate) listOf("reservation","residence") else listOf("residence")).mapNotNull { profile.optJSONObject(it) }
                if(units.isEmpty()) {
                    box.label(if(operation==initiate) "Reserve a unit or move in before paying." else "This service requires an occupied unit.",16,muted)
                    values[k]={ error("No eligible unit. Refresh your profile.") }
                } else {
                    val pick=box.choice("Your unit",units.map { it.s("propertyName")+" · "+it.s("unitNumber") })
                    values[k]={ units[pick.selectedItemPosition].s("unitId") }
                }
            }
            defaults.s(k).isNotBlank() -> {
                box.label(k.title()+" · "+defaults.s(k),14,muted)
                values[k]={defaults.s(k)}
            }
            options.isNotEmpty() -> {
                val choices=options
                val spinner=box.choice(k.title(),choices.map { it.pretty() })
                if(k=="purpose" && profile.isNull("reservation")) spinner.setSelection(2)
                values[k]={choices[spinner.selectedItemPosition]}
            }
            k in flags -> {
                val flag=CheckBox(box.context).apply { text=k.pretty() }
                box.addView(flag)
                values[k]={flag.isChecked}
            }
            k.endsWith("At") || k=="intendedMoveOutDate" || k=="validUntil" -> {
                val day=box.dateField(k)
                values[k]={
                    val v=day()
                    if(k!="intendedMoveOutDate" && v.isNotEmpty()) require(Instant.parse(v)>Instant.now()) { "Select a future date and time." }
                    v.ifBlank { null }
                }
            }
            else -> {
                val field=box.field(title,when {
                    k.endsWith("Minor") -> TYPE_CLASS_NUMBER or TYPE_NUMBER_FLAG_DECIMAL
                    k in setOf("password","token") -> TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD
                    k in setOf("phoneNumber","emergencyPhone") -> TYPE_CLASS_PHONE
                    k=="email" -> TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    else -> TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_MULTI_LINE
                })
                if(k=="phoneNumber" && operation==initiate) field.setText(profile.s(k).removePrefix("+"))
                values[k]={
                    val v=field.text.toString().trim()
                    when {
                        v.isEmpty() && k in optionalMoney -> 0L
                        v.isEmpty() -> null
                        k.endsWith("Minor") -> minor(v)
                        k=="photoUrls" && operation==createRequest -> JSONArray(v.lines().filter { it.isNotBlank() })
                        k=="phoneNumber" && operation==initiate -> v.removePrefix("+").replace(" ","")
                        else -> v
                    }
                }
            }
        }
    }
    return {
        val body=JSONObject()
        for((k,get) in values) get()?.let { body.put(k,it) }
        if(operation==initiate) {
            if(body.s("paymentMethod")=="MPESA") body.remove("transactionReference") else body.remove("phoneNumber")
            val moveIn=body.s("purpose")!="MONTHLY_RENT"
            val source=profile.optJSONObject(if(moveIn) "reservation" else "residence")
            require(source!=null && source.s("unitId")==body.s("unitId")) { "Use move-in charges for a reservation or monthly rent for your residence." }
        }
        if(operation==updateStatus && body.s("status")!="RESCHEDULED") body.remove("rescheduledAt")
        body
    }
}
private val ServicePage.retries get()=requireContext().getSharedPreferences("payment-attempts",Context.MODE_PRIVATE)
fun ServicePage.paymentFinished(key:String) {
    val entry=retries.all.entries.firstOrNull { it.value.toString().endsWith("/$key") }
    if(entry!=null) retries.edit().remove(entry.key).apply()
}
fun ServicePage.form() {
    val pathField=op.path.substringAfter('{',"").substringBefore('}')
    content.column().apply {
        if(op==initiate) label("A new invoice reference is generated automatically. M-Pesa uses whole KES. For a direct payment, supply your bank reference.",15,muted)
        if(op==accept) label("Use the single-use token supplied by your property administrator.",15,muted)
        if(recordId.isNotBlank()) label(pathField.title()+" · "+recordId,14,muted)
        val pathInput=if(recordId.isBlank() && pathField.isNotEmpty()) field(pathField.title()) else null
        val collect=widgets(this,op)
        val button=action(if(op.verb=="GET") "Find record" else if(op==initiate) "Review payment" else "Review details") {
            try {
                val id=pathInput?.value() ?: recordId
                op.url(id)
                if(op.verb=="GET") perform(id)
                else {
                    val body=collect()
                    val fingerprint=if(op==initiate) PaymentReferences.fingerprint(api.profile.getString("id"),body) else null
                    val previous=fingerprint?.let { retries.getString(it,null) }
                    val refs=if(fingerprint!=null) PaymentReferences.obtain(previous) else null
                    if(refs!=null) body.put("invoiceId",refs.invoice)
                    op.validate(api.role,body)
                    val summary=body.keys().asSequence().filter { it !in setOf("password","token") }.joinToString("\n") { k ->
                        k.title()+" · "+when {
                            k.endsWith("Minor") -> money(body.getLong(k))
                            k=="units" -> body.getJSONArray(k).getJSONObject(0).let { it.s("unitNumber")+" · "+money(it.getLong("rentMinor")) }
                            else -> body.s(k)
                        }
                    }
                    val retry=if(previous!=null) "Retry with the same reference. Check receipts first.\n" else ""
                    val confirm=if(body.s("paymentMethod")=="MPESA") "Initiate STK Push" else "Confirm"
                    AlertDialog.Builder(requireContext()).setTitle(op.title).setMessage(retry+listOf(id,summary).filter { it.isNotBlank() }.joinToString("\n"))
                        .setNegativeButton("Back",null).setPositiveButton(confirm) { _,_->
                            if(refs!=null && !retries.edit().putString(fingerprint,refs.encode()).commit()) message("Unable to save payment reference.")
                            else perform(id,body,refs?.key)
                        }.show()
                }
            } catch(e:IllegalArgumentException) { message(e.message ?: "Check the fields.") }
              catch(e:IllegalStateException) { message(e.message ?: "Refresh your profile.") }
        }
        if(op==initiate || op==createProperty) button.gold()
    }
}
