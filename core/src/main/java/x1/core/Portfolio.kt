package x1.core

import org.json.*
import java.time.*
import java.util.UUID

// Local fixture store. The production server must authorize and commit each command atomically.
class Portfolio(val state:JSONObject=seed()) {
    companion object {
        fun seed()=obj("units" to JSONArray(listOf(
            unit("A01","Acacia Court","AVAILABLE",30000),
            unit("A02","Acacia Court","RESERVED",30000).put("signed",true),
            unit("B04","River House","OCCUPIED",42000).put("held",42000).put("signed",true),
            unit("B06","River House","AVAILABLE",36000))),
            "records" to JSONArray())
        fun unit(id:String,name:String,status:String,rent:Long)=obj("id" to id,"name" to name,
            "status" to status,"rent" to rent,"held" to 0,"paid" to 0,"signed" to false)
    }
    val units get()=state.getJSONArray("units").rows()
    val records get()=state.getJSONArray("records").rows().reversed()
    fun visible(role:Role)=records.filter { role==Role.ADMIN || role in it.flow.roles ||
        (role==Role.LANDLORD && it.flow.name in payments+setOf("Rent invoice","Move-out","Utility","Handover")) ||
        (role==Role.TENANT && it.flow.name in setOf("Rent invoice","Utility") && it.s("status") in setOf("OPEN","BILLED","PAID")) }
    fun eligible(kind:String,u:JSONObject):Boolean {
        val status=u.s("status")
        val rows=records.filter { it.s("unit")==u.s("id") && it.flow.name==kind }
        if(kind in setOf("Application","Move-out","Lease offer","Settlement","Clearance","Renewal","Handover") && rows.any { !it.terminal() }) return false
        return when(kind) {
            "Application","Viewing","Enquiry" -> status=="AVAILABLE"
            "Lease offer" -> status=="RESERVED" && !u.optBoolean("signed")
            "M-Pesa","Direct payment" -> status in listOf("OCCUPIED","RESERVED")
            "Move-out","Repair","Renewal","Handover","Utility","Rent invoice","Payment plan","Arrears","Commission" -> status=="OCCUPIED"
            "Settlement" -> u.optBoolean("departed") && rows.none { it.s("status")=="SETTLED" && it.s("cycle")==u.s("cycle") }
            "Clearance" -> status=="INSPECTION"
            else -> true
        }
    }
    fun create(role:Role,kind:String,id:String,input:JSONObject):JSONObject {
        val f=flows.getValue(kind)
        val u=units.first { it.s("id")==id }
        require(role==f.origin && eligible(kind,u)) { "This action is no longer available." }
        val row=obj("kind" to kind,"id" to (records.size+1),"unit" to id,"status" to f.start,
            "history" to JSONArray(),"cycle" to u.s("cycle"),"due" to LocalDate.now().plusDays(2).toString())
        for(k in f.fields) {
            val v=input.s(k).trim()
            require(v.isNotBlank() || k.endsWith("?")) { "Enter $k." }
            if(k.endsWith("date")) {
                val date=runCatching { LocalDate.parse(v) }.getOrNull()
                require(date!=null && !date.isBefore(LocalDate.now())) { "Use a current or future date." }
                if(k=="Departure date") row.put("shortNotice",date.isBefore(LocalDate.now().plusDays(30)))
            }
            if(k in numeric) require((v.toLongOrNull() ?: -1) in (if(k in zeroAllowed) 0L else 1L)..999999999L) { "Check $k. Use whole numbers." }
            if(k in selections) require(v in selections.getValue(k))
            row.put(k,v)
        }
        when(kind) {
            "Viewing" -> {
                val time=runCatching { LocalTime.parse(row.s("Time (HH:mm)")) }.getOrNull()
                require(time!=null && LocalDate.parse(row.s("Visit date")).atTime(time).isAfter(LocalDateTime.now())) { "Select a future time, e.g. 14:30." }
                require(records.none { it.flow.name==kind && !it.terminal() && it.s("Host")==row.s("Host") && it.s("Visit date")==row.s("Visit date") && it.s("Time (HH:mm)")==row.s("Time (HH:mm)") }) { "Host already booked." }
            }
            "M-Pesa" -> {
                require(Regex("254[71][0-9]{8}").matches(row.s("Phone"))) { "Use 2547 or 2541 followed by eight digits." }
                row.put("Checkout","SIM-"+UUID.randomUUID().toString().take(8))
            }
            "Direct payment" -> require(records.none { it.s("Bank reference").equals(row.s("Bank reference"),true) }) { "Reference already submitted." }
            "Settlement" -> {
                require(row.getLong("Deductions")<=u.getLong("held")) { "Deductions exceed deposit." }
                row.put("Deposit",u.getLong("held"))
            }
            "Utility" -> {
                val diff=row.getLong("Meter reading")-row.getLong("Previous reading")
                require(diff>=0) { "Check meter readings." }
                row.put("Amount",diff*row.getLong("Rate"))
            }
            "Repair" -> require(row.s("Photo URL?").let { it.isBlank() || it.startsWith("https://") }) { "Use an HTTPS link." }
            "Repair quote" -> require(records.any { it.s("id")==row.s("Repair number") && it.s("unit")==id && it.flow.name=="Repair" && it.s("status")=="IN_PROGRESS" }) { "Enter an in-progress repair number for this unit." }
            "Rent invoice" -> require(records.none { it.s("unit")==id && it.s("Billing period")==row.s("Billing period") && it.s("status") !in setOf("VOIDED","REJECTED") }) { "Period already invoiced." }
        }
        if(kind in payments) {
            val purpose=row.s("Purpose")
            val limit=when(purpose) {
                "Deposit" -> u.getLong("rent")-u.getLong("held")
                "Initial rent" -> u.getLong("rent")-u.getLong("paid")
                else -> 999999999L
            }
            require((purpose=="Monthly rent")==(u.s("status")=="OCCUPIED") && row.getLong("Amount")<=limit) { "Check payment purpose and outstanding balance." }
            require(records.none { it.flow.name in payments && !it.terminal() && it.s("unit")==id && it.s("Purpose")==purpose }) { "Check the pending payment first." }
        }
        state.getJSONArray("records").put(row)
        log(row,role,"Created")
        return row
    }
    private fun log(row:JSONObject,role:Role,note:String) {
        row.getJSONArray("history").put("${LocalDateTime.now().withNano(0)}  ·  $role\n$note  →  ${row.s("status")}")
    }
    fun act(role:Role,id:String,expected:String,label:String,note:String):JSONObject {
        val r=records.first { it.s("id")==id }
        require(expected==r.s("status")) { "Refresh this record." }
        val edge=r.routes(role).firstOrNull { it.label==label } ?: error("Action unavailable.")
        require(note.isNotBlank()) { "Record a reason or evidence reference." }
        val u=units.first { it.s("id")==r.s("unit") }
        val next=edge.next
        val kind=r.flow.name
        when {
            kind=="Application" && next=="APPROVED" -> {
                require(u.s("status")=="AVAILABLE") { "Unit is no longer available." }
                u.put("status","RESERVED").put("paid",0).put("held",0).put("signed",false).put("departed",false)
                records.filter { it.s("unit")==u.s("id") && it.flow.name=="Viewing" && !it.terminal() }.forEach {
                    it.put("status","EXPIRED");log(it,role,"Unit reserved")
                }
            }
            kind=="Lease offer" && next=="SIGNED" -> u.put("signed",true)
            kind=="Lease offer" && next in listOf("DECLINED","EXPIRED") -> {
                require(u.optLong("held")+u.optLong("paid")==0L && records.none { it.s("unit")==u.s("id") && it.flow.name in payments && !it.terminal() }) { "Resolve the payment first." }
                u.put("status","AVAILABLE")
            }
            kind in payments && next=="COMPLETED" -> {
                val amount=r.getLong("Amount")
                if(r.s("Purpose")!="Monthly rent") {
                    val field=if(r.s("Purpose")=="Deposit") "held" else "paid"
                    require(u.s("status")=="RESERVED" && u.getLong(field)+amount<=u.getLong("rent"))
                    u.put(field,u.getLong(field)+amount)
                }
                r.put("Receipt","X1-"+id.padStart(6,'0'))
            }
            kind=="Move-out" && next=="COMPLETED" -> {
                require(records.none { it.s("unit")==u.s("id") && it.flow.name in payments && !it.terminal() }) { "Resolve pending payments first." }
                u.put("status","INSPECTION").put("departed",true).put("cycle",id)
            }
            kind=="Clearance" && next=="AVAILABLE" -> {
                require(u.getLong("held")==0L || records.any { it.flow.name=="Settlement" && it.s("cycle")==u.s("cycle") && it.s("unit")==u.s("id") }) { "Record the deposit settlement before relisting." }
                u.put("status","AVAILABLE")
            }
            kind=="Settlement" && label=="Decide deduction" -> {
                val value=note.toLongOrNull()
                require(value!=null && value in 0..r.getLong("Deductions")) { "Enter the approved deduction amount." }
                r.put("Deductions",value)
            }
            kind=="Settlement" && next=="SETTLED" -> if(r.s("cycle")==u.s("cycle") && u.optBoolean("departed")) u.put("held",0)
            kind=="Listing" && next=="PUBLISHED" -> state.getJSONArray("units").put(unit("X$id",r.s("Property and address"),"AVAILABLE",r.getLong("Monthly rent")))
            kind=="Repair" && next=="RESOLVED" -> require(records.none { it.flow.name=="Repair quote" && it.s("Repair number")==id && !it.terminal() }) { "Complete outstanding quotes first." }
        }
        if(kind=="Settlement" && next=="OFFERED" && !r.has("Deposit")) r.put("Deposit",u.getLong("held"))
        if(kind=="Settlement" && r.has("Deposit")) r.put("Refund",r.getLong("Deposit")-r.getLong("Deductions"))
        if(u.s("status")=="RESERVED" && u.optBoolean("signed") && u.getLong("held")==u.getLong("rent") && u.getLong("paid")==u.getLong("rent")) u.put("status","OCCUPIED")
        r.put("status",next)
        log(r,role,"$label · $note")
        return r
    }
}
val zeroAllowed=setOf("Deductions","Previous reading","Meter reading")
val numeric=zeroAllowed+setOf("Monthly rent","Amount","Rate","Instalments","Repair number")
val selections=mapOf("Host" to listOf("AGENT","CARETAKER"),"Staff role" to listOf("AGENT","CARETAKER"),
    "Purpose" to listOf("Deposit","Initial rent","Monthly rent"),"Priority" to listOf("Normal","High","Urgent"),
    "Category" to listOf("Plumbing","Electrical","Structural","Other"))

fun samplePortfolio()=Portfolio().apply {
    create(Role.TENANT,"Viewing","A01",obj("Visit date" to LocalDate.now().plusDays(2),"Time (HH:mm)" to "10:30","Host" to "AGENT"))
    create(Role.TENANT,"Repair","B04",obj("Category" to "Plumbing","Priority" to "High","Description" to "Kitchen tap leaks after use."))
        .put("due",LocalDate.now().minusDays(1).toString())
    create(Role.AGENT,"Listing","A01",obj("Property and address" to "Garden Mews · C05","Monthly rent" to 37000,"Description" to "Sunny one-bedroom with a balcony."))
    create(Role.TENANT,"Direct payment","B04",obj("Purpose" to "Monthly rent","Amount" to 42000,"Bank reference" to "DEMO-240"))
    create(Role.CARETAKER,"Handover","B04",obj("Meter reading" to 185,"Keys and condition" to "Two keys, fresh paint and one loose cupboard handle.","Evidence reference" to "IN-04"))
}
