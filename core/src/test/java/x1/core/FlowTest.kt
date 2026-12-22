package x1.core

import org.junit.*
import org.json.*
import java.time.LocalDate
import x1.core.Role.*

class FlowTest {
    private val p=Portfolio()
    private val u get()=p.units[1]
    private fun JSONObject.step(role:Role,action:String,note:String="ref")=p.act(role,s("id"),s("status"),action,note)
    private fun pay(amount:Int,purpose:String="Initial rent")=
        p.create(TENANT,"M-Pesa","A02",obj("Phone" to "254712345678","Purpose" to purpose,"Amount" to amount))
    private fun notice(days:Long)=p.create(TENANT,"Move-out","B04",obj("Departure date" to LocalDate.now().plusDays(days),"Reason" to "Moving"))
    private fun denied(f:()->Any) { check(runCatching(f).isFailure) }

    @Test fun splitAndDuplicate() {
        val first=pay(30000,"Deposit").step(TENANT,"Simulate success")
        denied { first.step(TENANT,"Simulate success") }
        check(u.getLong("held")==30000L && u.s("status")=="RESERVED")
        pay(20000).step(TENANT,"Simulate success")
        check(u.s("status")=="RESERVED")
        pay(10000).step(TENANT,"Simulate success")
        check(u.s("status")=="OCCUPIED")
        pay(100,"Monthly rent").step(TENANT,"Simulate success")
        check(u.getLong("paid")==30000L)
    }
    @Test fun directVerification() {
        val fields=obj("Purpose" to "Deposit","Bank reference" to "REF1","Amount" to 15000)
        val r=p.create(TENANT,"Direct payment","A02",fields)
        denied { r.step(TENANT,"Verify receipt") }
        check(u.optLong("held")==0L)
        r.step(ADMIN,"Verify receipt")
        denied { p.create(TENANT,"Direct payment","A02",fields) }
    }
    @Test fun withdraw() {
        denied { notice(-1) }
        val r=notice(29)
        check(r.getBoolean("shortNotice"))
        denied { notice(30) }
        r.step(TENANT,"Withdraw")
        denied { r.step(AGENT,"Acknowledge") }
        check(!notice(30).getBoolean("shortNotice"))
    }
    @Test fun moveOut() {
        notice(0).step(AGENT,"Acknowledge").step(AGENT,"Schedule inspection")
            .step(CARETAKER,"Inspect and collect keys").step(ADMIN,"End tenancy")
        check(p.units[2].s("status")=="INSPECTION")
        val s=p.create(AGENT,"Settlement","B04",obj("Deductions" to 5000,"Itemised evidence" to "REF"))
            .step(LANDLORD,"Endorse").step(ADMIN,"Approve").step(TENANT,"Dispute").step(ADMIN,"Decide deduction","3500")
        check(s.getLong("Refund")==38500L)
        s.step(ADMIN,"Initiate payout").step(LANDLORD,"Report failure")
        check(s.s("status")=="PAYOUT_DUE")
        s.step(ADMIN,"Initiate payout").step(LANDLORD,"Confirm transfer")
        denied { s.step(ADMIN,"Initiate payout") }
    }
    @Test fun quote() {
        val r=p.create(TENANT,"Repair","B04",obj("Category" to "Plumbing","Priority" to "High","Description" to "Leak"))
        r.step(CARETAKER,"Start")
        val q=p.create(CARETAKER,"Repair quote","B04",obj("Repair number" to 1,"Vendor and scope" to "Pipe","Amount" to 500))
        denied { r.step(CARETAKER,"Record work") }
        q.step(LANDLORD,"Endorse").step(ADMIN,"Authorize").step(CARETAKER,"Complete work")
        r.step(CARETAKER,"Record work").step(ADMIN,"Verify and close")
        denied { r.step(TENANT,"Flag incomplete") }
    }
    @Test fun signatures() {
        u.put("signed",false)
        pay(30000,"Deposit").step(TENANT,"Simulate success")
        pay(30000).step(TENANT,"Simulate success")
        check(u.s("status")=="RESERVED")
        p.create(AGENT,"Lease offer","A02",obj("Terms" to "Year","Lease reference" to "L1")).step(LANDLORD,"Sign and send").step(TENANT,"Sign")
        check(u.s("status")=="OCCUPIED")
    }
    @Test fun terminalPaths() {
        for(f in flows.values) {
            val finished=mutableSetOf<String>()
            repeat(f.edges.size) {
                for((state,routes) in f.edges) if(routes.any { it.next !in f.edges || it.next in finished }) finished.add(state)
            }
            check(finished==f.edges.keys)
        }
    }

    @Test fun seededWorkspaces() {
        val copy=Portfolio(JSONObject(samplePortfolio().state.toString()))
        for(role in Role.entries) check(copy.visible(role).any { it.routes(role).isNotEmpty() })
        denied { copy.act(CARETAKER,"1","PENDING","Confirm","X") }
        copy.act(AGENT,"1","PENDING","Confirm","X")
        denied { copy.act(AGENT,"1","PENDING","Confirm","X") }
        copy.act(TENANT,"1","CONFIRMED","Cancel","X")
        check(copy.records.first { it.s("id")=="1" }.terminal())
    }
    @Test fun scopeAndRetry() {
        denied { pay(0) }
        denied { pay(30001) }
        val r=pay(30000)
        denied { pay(1000) }
        r.step(TENANT,"Simulate failure")
        pay(30000).step(ADMIN,"Investigate").step(ADMIN,"Match receipt")
        check(u.getLong("paid")==30000L)
        denied { p.create(AGENT,"Repair","B04",obj()) }
    }
}
