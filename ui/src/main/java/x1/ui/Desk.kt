package x1.ui

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.*
import android.widget.*
import org.json.*
import x1.core.*
import java.time.*
import java.util.*

fun money(v:Long)="KES "+String.format(Locale.US,"%,d",v)
fun String.pretty()=lowercase().replace('_',' ').replaceFirstChar { it.uppercase() }
fun iconFor(k:String)=when(k) {
    "Viewing","Move-out","Renewal" -> R.drawable.ic_calendar_month
    "Application","Lease offer","Staff access" -> R.drawable.ic_badge
    "Listing","Clearance" -> R.drawable.ic_apartment
    "Repair","Repair quote","Utility" -> R.drawable.ic_build
    "Handover" -> R.drawable.ic_key
    "Dispute","Enquiry","Owner request" -> R.drawable.ic_article
    else -> R.drawable.ic_payments
}
fun LinearLayout.link(text:String,iconId:Int,click:()->Unit) =
    action(text,true,click).apply {
        setIconResource(iconId)
        iconTint=android.content.res.ColorStateList.valueOf(teal)
        gravity=Gravity.START or Gravity.CENTER_VERTICAL
        iconPadding=context.dp(12)
        setBackgroundColor(Color.WHITE)
        setTextColor(ink)
    }
fun LinearLayout.pair(a:String,b:String,first:()->Unit,second:()->Unit) {
    val group=LinearLayout(context)
    addView(group,-1,-2)
    for((label,run) in listOf(a to first,b to second)) {
        group.action(label,true,run).apply {
            setIconResource(when(label) {
                "My queue" -> R.drawable.ic_notifications
                "All activity" -> R.drawable.ic_history
                "Properties" -> R.drawable.ic_apartment
                else -> R.drawable.ic_receipt_long
            })
            iconGravity=com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_TOP
            iconTint=android.content.res.ColorStateList.valueOf(teal)
            layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(4,0,4,12) }
            setPadding(2,context.dp(12),2,context.dp(12))
        }
    }
}
private fun JSONObject.summary()=listOf("unit","Purpose","Amount","Visit date","Departure date","Category","Priority","Receipt","Refund")
    .filter { has(it) }.joinToString("  ·  ") { if(it=="Amount" || it=="Refund") money(getLong(it)) else s(it) }

abstract class WorkspaceScreen:Screen() {
    val role get()=api.role
    private val store get()=requireContext().getSharedPreferences("x1-demo-v3",Context.MODE_PRIVATE)
    private fun local()=store.getString("snapshot",null)?.let { Portfolio(JSONObject(it)) } ?: samplePortfolio()
    fun show(name:String,draw:(Portfolio)->Unit) {
        title(name)
        content.action("Refresh",true) { render() }
        task { draw(if(api.demo) local() else Portfolio(api.one("workspace"))) }
    }
    fun change(command:JSONObject,mutate:(Portfolio)->JSONObject) {
        task {
            if(api.demo) {
                val copy=local()
                mutate(copy)
                store.edit().putString("snapshot",copy.state.toString()).apply()
            } else api.one("workspace/commands","POST",command.put("requestId",UUID.randomUUID().toString()))
            message("Saved")
            host.dashboard()
        }
    }
    fun go(screen:WorkspaceScreen,key:String="",unit:String="") {
        screen.arguments=Bundle().apply { putString("key",key);putString("unit",unit) }
        host.open(screen)
    }
    val key get()=arguments?.getString("key").orEmpty()
    fun cards(items:List<JSONObject>) {
        if(items.isEmpty()) content.column().label("Nothing here yet.",16,muted)
        items.forEach { r ->
            content.column().apply {
                val mine=r.routes(role).isNotEmpty()
                val overdue=!r.terminal() && r.s("due").isNotBlank() && r.s("due")<LocalDate.now().toString()
                label((if(overdue) "OVERDUE   /   " else if(mine) "YOUR TURN   /   " else "")+r.s("status").replace('_',' '),12,if(overdue) Color.rgb(160,61,21) else teal,true)
                label(r.flow.name+"  #"+r.s("id"),20,ink,true)
                label(r.summary(),15,muted)
                if(!r.terminal()) label("Due "+r.s("due")+"  ·  "+r.flow.edges[r.s("status")].orEmpty().map { it.role.name.pretty() }.distinct().joinToString(" / "),13,muted)
                action(if(mine) "Review" else "See details",true) { go(CaseDetail(),r.s("id")) }
            }
        }
    }
}

abstract class Desk(private val heading:String,private val mark:Int,private val quick:List<String>):WorkspaceScreen() {
    override fun render() {
        title(heading)
        content.link(if(api.demo) "Switch role  ·  "+role.name.pretty() else "Sign out  ·  "+api.displayName,mark) { host.signOut() }
        val hero=content.banner("HELLO, "+api.displayName.uppercase(),"Your workspace","Loading portfolio…")
        val main=hero.getChildAt(1) as TextView
        val secondary=hero.getChildAt(2) as TextView
        content.pair("My queue","All activity",{go(Feed(),"Queue")},{go(Feed(),"History")})
        content.pair("Properties","Statement",{go(Properties())},{go(Feed(),"Statement")})
        if(role==Role.ADMIN) content.link("Overdue work",R.drawable.ic_schedule) { go(Feed(),"Overdue") }
        content.label("Quick actions",19,ink,true)
        quick.forEach { kind -> content.link(kind,iconFor(kind)) {go(CreateCase(),kind)} }
        content.action("All services") {go(Services())}
        if(role==Role.TENANT && !api.demo) content.action("Tenant account & original API",true) {
            host.tenantAccount()
        }
        content.label("Needs attention",19,ink,true)
        content.action("Refresh",true) { render() }
        task {
            val book=if(api.demo) {
                requireContext().getSharedPreferences("x1-demo-v3",Context.MODE_PRIVATE).getString("snapshot",null)?.let { Portfolio(JSONObject(it)) } ?: samplePortfolio()
            } else Portfolio(api.one("workspace"))
            val rows=book.visible(role)
            val pending=rows.filter { it.routes(role).isNotEmpty() }
            val occupied=book.units.count { it.s("status")=="OCCUPIED" }
            val collected=rows.filter { it.flow.name in payments && it.s("status")=="COMPLETED" && it.s("Purpose")!="Deposit" }.sumOf { it.getLong("Amount") }
            val due=book.units.filter { it.s("status")=="RESERVED" }.sumOf { 2*it.getLong("rent")-it.optLong("held")-it.optLong("paid") }
            main.text=when(role) {
                Role.LANDLORD -> money(collected)
                Role.TENANT -> money(due)
                else -> "${pending.size} tasks"
            }
            secondary.text=when(role) {
                Role.TENANT -> "Move-in balance   /   ${pending.size} to review"
                Role.LANDLORD -> "Rent received   /   $occupied of ${book.units.size} occupied"
                else -> "$occupied occupied   /   ${book.units.count { it.s("status")=="AVAILABLE" }} available"
            }
            cards(pending.take(3))
        }
    }
}

class Services:WorkspaceScreen() {
    override fun render() {
        title("All services")
        flows.values.filter { it.origin==role }.forEach { f -> content.link(f.name,iconFor(f.name)) { go(CreateCase(),f.name) } }
        content.label("Review and follow up",19,ink,true)
        flows.values.filter { role in it.roles && it.origin!=role }.forEach { f -> content.link(f.name,iconFor(f.name)) { go(Feed(),f.name) } }
    }
}

class Properties:WorkspaceScreen() {
    override fun render()=show("Properties") { book ->
        book.units.forEach { u ->
            content.column().apply {
                label(u.s("status"),13,teal,true)
                label(u.s("name")+"  ·  "+u.s("id"),20,ink,true)
                label(money(u.getLong("rent"))+" / month",16,muted)
                if(u.s("status")=="RESERVED") {
                    label("Deposit due   "+money(u.getLong("rent")-u.optLong("held")))
                    label("Initial rent due   "+money(u.getLong("rent")-u.optLong("paid")))
                    label(if(u.optBoolean("signed")) "Lease signed" else "Awaiting signatures")
                }
                if(role in listOf(Role.ADMIN,Role.LANDLORD,Role.TENANT) && u.optLong("held")>0)
                    label("Deposit held   "+money(u.getLong("held")))
                flows.values.filter { it.origin==role && book.eligible(it.name,u) && it.name !in setOf("Listing","Staff access") }.forEach {
                    action(it.name,true) { go(CreateCase(),it.name,u.s("id")) }
                }
            }
        }
    }
}

class Feed:WorkspaceScreen() {
    override fun render()=show(key) { book ->
        val rows=book.visible(role).filter { r -> when(key) {
            "Overdue" -> !r.terminal() && r.s("due")<LocalDate.now().toString()
            "Queue" -> r.routes(role).isNotEmpty()
            "Statement" -> r.flow.name in payments+setOf("Rent invoice","Utility","Settlement","Reversal","Commission")
            "History" -> true
            else -> r.flow.name==key
        } }
        if(key=="Statement") {
            content.column(ink).apply {
                label("Confirmed receipts",15,mint)
                label(money(rows.filter { it.flow.name in payments && it.s("status")=="COMPLETED" }.sumOf { it.getLong("Amount") }),24,Color.WHITE,true)
                label("Gross payments including deposits",14,mint)
            }
            if(role==Role.TENANT) content.action("Query a statement") { go(CreateCase(),"Dispute") }
        }
        val search=content.field("Find unit, service or status")
        val target=content.getChildAt(content.childCount-1)
        fun filterRows() {
            val first=content.indexOfChild(target)+1
            content.removeViews(first,content.childCount-first)
            cards(rows.filter { ("${it.flow.name} ${it.summary()} ${it.s("status")}").contains(search.text.toString(),true) })
        }
        search.addTextChangedListener(object:android.text.TextWatcher {
            override fun afterTextChanged(s:android.text.Editable?) { filterRows() }
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
        })
        filterRows()
    }
}
private fun Screen.review(text:String,commit:()->Unit) {
    androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Review details")
        .setMessage(text).setNegativeButton("Back",null).setPositiveButton("Confirm") { _,_-> commit() }.show()
}
class CreateCase:WorkspaceScreen() {
    override fun render()=show(key) { book ->
        val f=flows.getValue(key)
        val selected=arguments?.getString("unit").orEmpty()
        val units=book.units.filter { (selected.isBlank() || selected==it.s("id")) && book.eligible(key,it) }
        if(units.isEmpty()) {
            content.column().label("No eligible units. Check the unit status and any open requests.")
            return@show
        }
        content.column().apply {
            val unit=choice("Unit",units.map { it.s("id")+" · "+it.s("name")+" · "+it.s("status").pretty() })
            val read=mutableMapOf<String,()->String>()
            for(k in f.fields) {
                when {
                    k in selections -> {
                        val spinner=choice(k,selections.getValue(k))
                        if(k=="Purpose" && units.first().s("status")=="OCCUPIED") spinner.setSelection(2)
                        read[k]={ spinner.selectedItem.toString() }
                    }
                    k.endsWith("date") -> {
                        var day=LocalDate.now().plusDays(if(key=="Move-out") 30 else 1)
                        val button=action("$k · $day",true) {}
                        val hint=label("",14,muted)
                        button.setOnClickListener {
                            DatePickerDialog(context,{ _,y,m,d ->
                                day=LocalDate.of(y,m+1,d)
                                button.text="$k · $day"
                                hint.text=if(key=="Move-out" && day.isBefore(LocalDate.now().plusDays(30))) "Short notice · under 30 days" else ""
                            },day.year,day.monthValue-1,day.dayOfMonth).apply {
                                datePicker.minDate=System.currentTimeMillis()
                                show()
                            }
                        }
                        read[k]={day.toString()}
                    }
                    else -> {
                        val edit=field(when(k) {
                            "Phone" -> "M-Pesa phone · 2547… or 2541…"
                            "Photo URL?" -> "Photo URL (optional)"
                            "Amount","Deductions","Monthly rent" -> "$k (KES)"
                            else -> k
                        },when {
                            k in numeric -> InputType.TYPE_CLASS_NUMBER
                            k=="Phone" -> InputType.TYPE_CLASS_PHONE
                            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        })
                        read[k]={edit.text.toString().trim()}
                    }
                }
            }
            action("Review "+key.lowercase()) {
                val values=JSONObject()
                read.forEach { (k,get)->values.put(k,get()) }
                val id=units[unit.selectedItemPosition].s("id")
                val summary=read.keys.joinToString("\n") { it+" · "+values.s(it) }
                review("$key  /  $id\n\n$summary") {
                    change(obj("kind" to key,"unit" to id,"fields" to values)) { it.create(role,key,id,values) }
                }
            }
        }
    }
}

class CaseDetail:WorkspaceScreen() {
    override fun render()=show("Record #$key") { book ->
        val row=book.visible(role).firstOrNull { it.s("id")==key } ?: return@show
        val status=row.s("status")
        content.column().apply {
            label(status,14,teal,true)
            label(row.flow.name+"  ·  "+row.s("unit"),21,ink,true)
            if(row.optBoolean("shortNotice")) label("Short notice",15,teal,true)
            (row.flow.fields+listOf("Checkout","Receipt","Deposit","Refund")).forEach { k ->
                if(row.s(k).isNotBlank()) {
                    label(k.removeSuffix("?"),13,muted,true)
                    label(row.s(k)).setTextIsSelectable(true)
                }
            }
        }
        if(role==Role.ADMIN && !row.terminal() && row.s("due")<LocalDate.now().toString()) {
            content.action("Escalate overdue task",true) {
                review("Record escalation and set follow-up for tomorrow?") {
                    change(obj("action" to "Escalate","id" to key,"expected" to status)) {
                        val ticket=it.records.first { record -> record.s("id")==key }
                        check(!ticket.terminal() && ticket.s("status")==status)
                        ticket.getJSONArray("history").put("${LocalDate.now()} · ADMIN · Escalated for follow-up")
                        ticket.put("due",LocalDate.now().plusDays(1).toString())
                    }
                }
            }
        }
        val allowed=row.routes(role).filter { api.demo || !it.label.startsWith("Simulate") }
        if(allowed.isNotEmpty()) content.column().apply {
            label("Next action",19,ink,true)
            val note=field(if(status=="DISPUTED") "Final deduction in KES" else "Reason, details or reference")
            allowed.forEach { step ->
                action(step.label,step==allowed.last() && allowed.size>1) {
                    val details=note.text.toString().trim().ifEmpty { if(step.label.startsWith("Simulate")) "Demo callback" else "" }
                    if(details.isBlank()) message("Include a reason or reference.")
                    else review(step.label+" · "+row.summary()+"\n"+details) {
                        change(obj("id" to key,"expected" to status,"action" to step.label,"note" to details)) {
                            it.act(role,key,status,step.label,details)
                        }
                    }
                }
            }
        } else if(row.terminal()) content.label("Final record · read only",14,muted)
        else content.label("Waiting for review or confirmation.",14,muted)
        content.column().apply {
            label("Activity log",19,ink,true)
            val history=row.getJSONArray("history")
            for(i in history.length()-1 downTo 0) label(history.getString(i),14,muted)
        }
    }
}
