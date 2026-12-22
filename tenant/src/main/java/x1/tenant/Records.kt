package x1.tenant

import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import org.json.JSONObject
import x1.core.*
import x1.ui.*

val viewingActive=setOf("PENDING","SCHEDULED","CONFIRMED","RESCHEDULED","REQUESTED")
val noticeActive=setOf("PENDING","SUBMITTED","ACKNOWLEDGED","APPROVED","ACTIVE","INSPECTION_SCHEDULED","IN_PROGRESS")
fun Screen.confirm(question:String,yes:String,submit:()->Unit) {
    AlertDialog.Builder(requireContext()).setMessage(question)
        .setNegativeButton("Go back",null).setPositiveButton(yes) { _,_-> submit() }.show()
}
fun JSONObject.checkout()=s("checkoutRequestId").ifBlank { s("checkoutRequestID").ifBlank { s("CheckoutRequestID") } }
fun JSONObject.unitId()=s("unitId").ifBlank { optJSONObject("unit")?.s("id").orEmpty() }
fun LinearLayout.details(row:JSONObject) {
    label(row.s("status").replace('_',' '),14,teal,true)
    label(row.s("unitName").ifBlank { "Unit "+row.unitId() },20,ink,true)
    for((key,caption) in mapOf("scheduledAt" to "Visit","viewingDate" to "Visit","assignedToName" to "Assigned to",
        "paymentType" to "Purpose","amount" to "KES","paymentMethod" to "Method",
        "transactionReference" to "Reference","mpesaReceiptNumber" to "Receipt","createdAt" to "Created",
        "category" to "Category","priority" to "Priority","description" to "Issue",
        "intendedMoveOutDate" to "Moving out","reason" to "Reason")) {
        if(row.s(key).isNotBlank()) label("$caption  ·  "+row.s(key),15,muted)
    }
    if(row.optBoolean("shortNotice")) label("Short notice · under 30 days",15,ink,true)
}

class Records : Screen() {
    private val area get()=Area.valueOf(requireArguments().getString("area")!!)
    override fun render() {
        title(area.heading)
        content.action(area.create) { host.open(Entry().apply { arguments=areaArgs(area) }) }
        content.action("Refresh",true) { render() }
        task {
            val rows=api.list(area.path)
            if(rows.isEmpty()) content.column().label("No ${area.heading.lowercase()} yet.",16,muted)
            rows.forEach { row ->
                content.column().apply {
                    details(row)
                    val id=row.getString("id")
                    val state=row.s("status")
                    when {
                        area==Area.PAY -> action(if(state=="COMPLETED") "View receipt" else "Payment details",true) {
                            host.open(Receipt().apply { arguments=Bundle().apply { putString("id",id) } })
                        }
                        area==Area.VIEW && state in viewingActive -> change("Cancel viewing","$id/status","CANCELLED")
                        area==Area.MOVE && state in noticeActive -> change("Withdraw notice",id,"WITHDRAWN")
                    }
                }
            }
        }
    }
    private fun LinearLayout.change(label:String,path:String,status:String) {
        action(label,true) {
            confirm("$label? This cannot be undone.",label) {
                task {
                    api.one("${area.path}/$path","PATCH",obj("status" to status))
                    content.post { if(view!=null) render() }
                }
            }
        }
    }
}

class Receipt : Screen() {
    override fun render() {
        title("Payment details")
        content.action("Refresh receipt",true) { render() }
        task {
            val row=api.one("payments/"+requireArguments().getString("id"))
            content.column().apply {
                label("Payment #"+row.s("id"),15,muted)
                details(row)
                if(row.s("status")=="PENDING" && row.checkout().isNotBlank()) {
                    label("Approve the M-Pesa prompt on your phone. Check status before paying again.",15,muted)
                    action(if(api.demo) "Simulate successful callback" else "Check M-Pesa status") {
                        task {
                            api.one("payments/mpesa/query/"+android.net.Uri.encode(row.checkout()))
                            content.post { if(view!=null) render() }
                        }
                    }
                }
            }
        }
    }
}
