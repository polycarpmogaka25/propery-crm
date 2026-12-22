package x1.core

import org.json.*
import java.time.*

enum class Role { TENANT, AGENT, CARETAKER, ADMIN, LANDLORD }
data class Route(val role:Role,val label:String,val next:String)
data class Flow(val name:String,val origin:Role,val inputs:String,val edges:Map<String,List<Route>>) {
    val fields get()=inputs.split("|").filter { it.isNotBlank() }
    val start get()=edges.keys.first()
    val roles get()=edges.values.flatten().map { it.role }.toSet()+origin
}
private val codes=Role.entries.associateBy { it.name.first().toString()+it.name[1] } +
    mapOf("T" to Role.TENANT,"G" to Role.AGENT,"C" to Role.CARETAKER,"A" to Role.ADMIN,"L" to Role.LANDLORD)
private fun flow(name:String,by:String,fields:String,vararg steps:String):Flow {
    val edges=steps.associate { line ->
        line.substringBefore(":") to line.substringAfter(":").split("|").map {
            val (actor,label,state)=it.split("/")
            Route(codes.getValue(actor),label,state)
        }
    }
    return Flow(name,codes.getValue(by),fields,edges)
}
val flows=listOf(
 flow("Enquiry","T","Question","NEW:G/Respond/CONTACTED|T/Withdraw/WITHDRAWN","CONTACTED:T/Close/CLOSED|G/Close lead/CLOSED"),
 flow("Viewing","T","Visit date|Time (HH:mm)|Host",
    "PENDING:G/Confirm/CONFIRMED|G/Propose time/RESCHEDULED|C/Confirm/CONFIRMED|T/Cancel/CANCELLED|G/Decline/DECLINED|C/Decline/DECLINED",
    "RESCHEDULED:T/Accept time/CONFIRMED|T/Cancel/CANCELLED",
    "CONFIRMED:G/Complete/COMPLETED|C/Complete/COMPLETED|T/Cancel/CANCELLED|G/Tenant absent/TENANT_NO_SHOW|C/Tenant absent/TENANT_NO_SHOW|T/Host absent/HOST_NO_SHOW"),
 flow("Application","T","Move-in date|Household details|Evidence reference",
    "SUBMITTED:G/Screen/UNDER_REVIEW|T/Withdraw/WITHDRAWN",
    "UNDER_REVIEW:G/Recommend/RECOMMENDED|G/Request changes/CHANGES_REQUESTED|T/Withdraw/WITHDRAWN",
    "CHANGES_REQUESTED:T/Resubmit/SUBMITTED|T/Withdraw/WITHDRAWN",
    "RECOMMENDED:A/Reserve/APPROVED|A/Reject/REJECTED|T/Withdraw/WITHDRAWN"),
 flow("Lease offer","G","Terms|Lease reference",
    "DRAFT:L/Sign and send/OFFERED|L/Reject/REJECTED",
    "OFFERED:T/Sign/SIGNED|T/Decline/DECLINED|A/Expire/EXPIRED"),
 flow("M-Pesa","T","Purpose|Amount|Phone",
    "PENDING:T/Simulate success/COMPLETED|T/Simulate failure/FAILED|A/Investigate/VERIFYING",
    "VERIFYING:A/Match receipt/COMPLETED|A/Confirm failure/FAILED"),
 flow("Direct payment","T","Purpose|Amount|Bank reference",
    "VERIFYING:A/Verify receipt/COMPLETED|A/Reject/REJECTED"),
 flow("Dispute","T","Statement reference|Issue","OPEN:A/Investigate/UNDER_REVIEW","UNDER_REVIEW:A/Uphold/UPHELD|A/Reject/REJECTED"),
 flow("Handover","C","Meter reading|Keys and condition|Evidence reference",
    "PREPARED:T/Accept keys/ACCEPTED|T/Report mismatch/CORRECTION","CORRECTION:C/Revise/PREPARED"),
 flow("Repair","T","Category|Priority|Description|Photo URL?",
    "OPEN:C/Start/IN_PROGRESS|G/Start/IN_PROGRESS|L/Start/IN_PROGRESS",
    "IN_PROGRESS:C/Record work/RESOLVED|G/Record work/RESOLVED|L/Record work/RESOLVED",
    "RESOLVED:A/Verify and close/CLOSED|A/Return for work/IN_PROGRESS|T/Flag incomplete/IN_PROGRESS"),
 flow("Payment plan","T","Amount|Instalments|First payment date","SUBMITTED:A/Approve/ACTIVE|A/Reject/REJECTED|T/Withdraw/WITHDRAWN",
    "ACTIVE:A/Confirm paid/FULFILLED|A/Default/DEFAULTED"),
 flow("Renewal","T","New expiry date|Terms","SUBMITTED:L/Offer/OFFERED|L/Decline/DECLINED","OFFERED:T/Sign/RENEWED|T/Decline/DECLINED"),
 flow("Move-out","T","Departure date|Reason",
    "SUBMITTED:G/Acknowledge/ACKNOWLEDGED|T/Withdraw/WITHDRAWN",
    "ACKNOWLEDGED:G/Schedule inspection/INSPECTION_SCHEDULED|T/Withdraw/WITHDRAWN",
    "INSPECTION_SCHEDULED:C/Inspect and collect keys/KEYS_RETURNED|T/Withdraw/WITHDRAWN",
    "KEYS_RETURNED:A/End tenancy/COMPLETED"),
 flow("Settlement","G","Deductions|Itemised evidence",
    "SUBMITTED:L/Endorse/REVIEW|L/Reject/REJECTED",
    "REVIEW:A/Approve/OFFERED|A/Reject/REJECTED",
    "OFFERED:T/Accept/PAYOUT_DUE|T/Dispute/DISPUTED",
    "DISPUTED:A/Decide deduction/PAYOUT_DUE",
    "PAYOUT_DUE:A/Initiate payout/PAYOUT_PENDING",
    "PAYOUT_PENDING:L/Confirm transfer/SETTLED|L/Report failure/PAYOUT_DUE"),
 flow("Listing","G","Property and address|Monthly rent|Description","SUBMITTED:L/Endorse/REVIEW|L/Reject/REJECTED","REVIEW:A/Publish/PUBLISHED|A/Reject/REJECTED"),
 flow("Arrears","G","Invoice reference|Amount|Follow-up date","OPEN:T/Promise payment/PROMISED|A/Escalate/ESCALATED","PROMISED:G/Verify payment/RECOVERED|G/Escalate/ESCALATED"),
 flow("Commission","G","Amount|Contract reference","SUBMITTED:L/Approve/APPROVED|L/Reject/REJECTED","APPROVED:A/Pay/PAID|A/Reject/REJECTED"),
 flow("Repair quote","C","Amount|Vendor and scope|Repair number","SUBMITTED:L/Endorse/REVIEW|L/Reject/REJECTED","REVIEW:A/Authorize/AUTHORIZED|A/Reject/REJECTED","AUTHORIZED:C/Complete work/COMPLETED"),
 flow("Utility","C","Previous reading|Meter reading|Rate|Evidence reference","SUBMITTED:A/Issue invoice/BILLED|A/Reject/REJECTED"),
 flow("Clearance","C","Condition and evidence","INSPECTED:G/Relist/AVAILABLE|G/Block/MAINTENANCE","MAINTENANCE:C/Reinspect/INSPECTED"),
 flow("Staff access","A","Staff email|Staff role|Property scope","INVITED:L/Approve/ACTIVE|L/Reject/REJECTED","ACTIVE:A/Revoke/REVOKED"),
 flow("Rent invoice","A","Billing period|Amount","DRAFT:L/Authorize/OPEN|L/Reject/REJECTED","OPEN:A/Match payment/PAID|A/Void/VOIDED"),
 flow("Reversal","A","Receipt number|Amount|Reason","SUBMITTED:L/Approve/APPROVED|L/Reject/REJECTED","APPROVED:A/Confirm reversal/REVERSED"),
 flow("Owner request","L","Instructions","OPEN:G/Accept/IN_PROGRESS|G/Decline/DECLINED","IN_PROGRESS:G/Complete/COMPLETED")
).associateBy { it.name }
val payments=setOf("M-Pesa","Direct payment")
val JSONObject.flow get()=flows.getValue(s("kind"))
fun JSONObject.terminal()=s("status") !in flow.edges
fun JSONObject.routes(role:Role)=flow.edges[s("status")].orEmpty().filter {
    it.role==role && (flow.name!="Viewing" || role==Role.TENANT || s("Host")==role.name)
}
