package x1.ui

import android.os.Bundle
import android.widget.*
import android.graphics.Color
import androidx.appcompat.app.AlertDialog
import org.json.*
import x1.core.*
import x1.core.Operation.*
import java.time.*
import java.time.format.DateTimeFormatter

private fun icon(group:String)=when(group) {
    "Visits" -> R.drawable.ic_calendar_month
    "Repairs" -> R.drawable.ic_build
    "Team" -> R.drawable.ic_groups
    "Finance" -> R.drawable.ic_wallet
    "Inventory" -> R.drawable.ic_apartment
    "Audit" -> R.drawable.ic_verified
    "Departure" -> R.drawable.ic_key
    else -> R.drawable.ic_person
}
private fun Screen.jump(op:Operation,id:String="",defaults:JSONObject=JSONObject()) {
    if(op.permits(if(api.signedIn) api.role else null)) host.open(ServicePage.forOp(op,id,defaults))
}

abstract class Desk(private val expected:Role,private val heading:String,private val quick:List<Operation>):Screen() {
    override fun render() {
        if(!api.signedIn || api.role!=expected) { host.signOut(); return }
        content.removeAllViews()
        val p=api.profile
        val unit=p.optJSONObject("residence") ?: p.optJSONObject("reservation")
        val note=if(unit!=null) unit.s("propertyName")+"   /   "+unit.s("unitNumber") else heading
        content.banner("X1   /   "+expected.name,"Hello, "+api.displayName.substringBefore(" "),note)
        if(unit!=null) content.column().apply {
            label(unit.s("propertyName")+" · "+unit.s("unitNumber"),19,ink,true)
            pill(unit.s("currentStatus").ifBlank { "RESERVED" })
            if(unit.s("agentName").isNotBlank()) label("Agent   "+unit.s("agentName"),14,muted)
        }
        content.label("Quick actions",19,ink,true)
        quick.filter { it.permits(expected) }.forEach { op ->
            val button=content.link(op.title,icon(op.section)) { jump(op) }
            if(op==createProperty || op==initiate) button.gold()
        }
        content.link("Work inbox",R.drawable.ic_notifications) { jump(inbox) }
        content.label("All services",19,ink,true)
        Operation.entries.filter { it.permits(expected) }.groupBy { it.section }.forEach { (group,ops) ->
            content.link(group+"   ·   "+ops.size,icon(group)) {
                host.open(Section().apply { arguments=Bundle().apply { putString("group",group) } })
            }
        }
        content.link("Sign out",R.drawable.ic_logout) { host.signOut() }
    }
    override fun onResume() {
        super.onResume()
        if(api.signedIn) task { api.execute(getProfile); render() }
    }
}
class Section:Screen() {
    override fun render() {
        val group=requireArguments().getString("group")!!
        title(group)
        Operation.entries.filter { it.permits(api.role) && it.section==group }.sortedBy { it.verb!="GET" }.forEach { op ->
            content.link(op.title,icon(group)) { jump(op) }
        }
    }
}
class ServicePage:Screen() {
    companion object {
        fun forOp(operation:Operation,id:String="",defaults:JSONObject=JSONObject())=ServicePage().apply {
            arguments=Bundle().apply {
                putString("op",operation.name)
                putString("id",id)
                putString("defaults",defaults.toString())
            }
        }
    }
    val op get()=Operation.valueOf(requireArguments().getString("op")!!)
    val recordId get()=requireArguments().getString("id").orEmpty()
    val defaults get()=JSONObject(requireArguments().getString("defaults")!!)
    override fun render() {
        if(!op.permits(if(api.signedIn) api.role else null)) { title("Access unavailable");return }
        title(op.title)
        if(op.verb!="GET" || op.path.contains('{') && recordId.isBlank()) { form();return }
        content.action("Refresh",true) { render() }
        perform(recordId)
    }
    fun perform(id:String,data:JSONObject=JSONObject(),key:String?=null) {
        task {
            val response=api.execute(op,id,data,key)
            if(op==initiate && key!=null) paymentFinished(key)
            if(op.verb!="GET" || recordId.isBlank() && op.path.contains('{')) {
                title(if(op.verb=="GET") op.title else "Request received")
                if(op==accept) {
                    content.label("Invitation accepted. Sign in with your staff account.")
                    content.action("Back to sign in") { parentFragmentManager.popBackStack() }
                    return@task
                }
                content.action("Return to dashboard",true) { host.dashboard() }
            }
            when(response) {
                is JSONArray -> records(response.rows())
                is JSONObject -> {
                    if(op==overview) {
                        content.banner("ADMIN   /   AUDIT","Open cases · "+response.optInt("openReconciliationCount"),"Reconciliation and recent events")
                        records(response.optJSONArray("openReconciliation")?.rows().orEmpty()+response.optJSONArray("auditEvents")?.rows().orEmpty())
                    } else card(content,response)
                }
                else -> content.label("Request completed. Refresh the record to check its status.")
            }
        }
    }
    private fun records(rows:List<JSONObject>) {
        if(rows.isEmpty()) { content.column().label("No records yet.",16,muted);return }
        val query=content.field("Search these records")
        val group=content.column(R.color.x_canvas,0)
        var count=20
        fun show() {
            group.removeAllViews()
            val items=rows.filter { it.toString().contains(query.text.toString().trim(),true) }
            group.label("${items.size} records",14,muted)
            items.take(count).forEach { card(group,it) }
            if(count<items.size) group.action("Show more",true) { count+=20;show() }
        }
        query.addTextChangedListener(object:android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
            override fun afterTextChanged(s:android.text.Editable?) { count=20;show() }
        })
        show()
    }
    private fun card(container:LinearLayout,row:JSONObject) {
        val status=row.s("status").ifBlank { if(op==searchAvailable) "AVAILABLE" else "" }
        val id=row.s("id").ifBlank { row.s("unitId") }
        container.column().apply {
            val header=listOf("propertyName","unitNumber","category","purpose","fullName").map { row.s(it) }.filter { it.isNotBlank() }.joinToString(" · ")
            if(header.isNotBlank()) label(header,19,ink,true)
            if(status.isNotBlank()) pill(status)
            if(row.optBoolean("shortNotice")) pill("SHORT_NOTICE")
            if(row.s("priority") in setOf("URGENT","HIGH","EMERGENCY")) pill(row.s("priority"))
            describe(row)
            fun next(action:Operation,target:String=id,values:JSONObject=JSONObject(),caption:String=action.title) {
                if(action.permits(api.role)) this.action(caption,true) { jump(action,target,values) }
            }
            when(op) {
                inbox -> when(row.s("kind")) {
                    "PROPERTY" -> {
                        next(getUnits)
                        next(createUnit)
                        next(invite,"",obj("propertyId" to id))
                    }
                    "LISTING" -> next(decideListing)
                    "TICKET" -> {
                        if(status=="OPEN") next(triage)
                        if(status in setOf("OPEN","IN_PROGRESS")) next(submitQuote)
                        if(status=="RESOLVED") next(verify)
                        if(status in setOf("RESOLVED","CLOSED")) { next(feedback);next(recurrence) }
                    }
                    "WORK_ORDER" -> next(completeWorkOrder)
                    "QUOTE" -> next(decideQuote)
                    "ASSIGNMENT" -> next(revoke)
                    "SETTLEMENT" -> next(approveRefund)
                    "OBLIGATION" -> next(executePayout)
                    "PAYOUT" -> next(confirmPayout)
                    else -> Unit
                }
                searchAvailable,getUnits -> if(status=="AVAILABLE") {
                    next(bookViewing,"",obj("propertyId" to row.s("propertyId"),"unitId" to id))
                    next(reserveUnit)
                    next(submitListing)
                }
                listMyViewings,bookViewing -> if(status in setOf("PENDING","RESCHEDULED","CONFIRMED"))
                    next(updateStatus,id,obj("prior" to status))
                list,submit -> if(status !in setOf("COMPLETED","WITHDRAWN")) next(update,id,caption=if(api.role==Role.TENANT) "Withdraw notice" else "Update notice")
                listMyRequests,createRequest -> if(status!="CLOSED") next(updateStatus_1,id,obj("prior" to status))
                list_1,getOne,initiate -> {
                    if(status=="VERIFYING") next(verifyDirect)
                    if(status=="PENDING" && row.s("checkoutRequestId").isNotBlank()) next(queryMpesa,row.s("checkoutRequestId"))
                    if(op!=getOne) next(getOne)
                }
                listOpen -> if(status=="OPEN") next(resolve)
                createProperty -> { next(getUnits);next(createUnit) }
                submitListing -> next(decideListing)
                create -> { next(feedback);next(recurrence) }
                triage -> next(completeWorkOrder)
                submitQuote -> next(decideQuote)
                approveRefund -> next(executePayout)
                executePayout -> next(confirmPayout)
                update -> if(row.has("settlementId")) next(approveRefund,row.s("settlementId"))
                else -> Unit
            }
        }
    }
    private fun LinearLayout.describe(data:JSONObject,depth:Int=0) {
        if(depth>3) return
        data.keys().asSequence().filter { it !in setOf("requestHash","idempotencyKey","version","password","passwordHash","shortNotice") }.forEach { k ->
            if(data.isNull(k) || depth==0 && k=="status" || k=="token" && op!=invite) return@forEach
            val value=data.get(k)
            val caption=k.removeSuffix("Minor").pretty()
            when(value) {
                is JSONObject -> { label(caption,16,teal,true);describe(value,depth+1) }
                is JSONArray -> value.rowsOrStrings().forEach { if(it is JSONObject) describe(it,depth+1) else label(it.toString()) }
                else -> {
                    val raw=value.toString()
                    if(raw.isBlank()) return@forEach
                    val formatted=when {
                        k.endsWith("Minor") -> money(data.getLong(k))
                        k.endsWith("At") -> runCatching { Instant.parse(raw).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm z")) }.getOrDefault(raw)
                        else -> raw
                    }
                    label(if(k=="token") "Single-use invitation token · share privately" else caption,13,muted,true)
                    label(formatted,if(k.endsWith("Minor")) 21 else 16,ink,k.endsWith("Minor")).setTextIsSelectable(true)
                }
            }
        }
    }
}
private fun JSONArray.rowsOrStrings()=List(length()) { get(it) }
