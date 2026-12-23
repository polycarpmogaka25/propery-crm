package x1.core

import org.junit.Test
import org.json.JSONObject
import java.util.UUID

class RoleApiTest {
    @Test fun reuseOnlyTheSamePayment() {
        val refs=PaymentReferences.obtain(null)
        check(PaymentReferences.obtain(refs.encode())==refs)
        check(PaymentReferences.obtain(null)!=refs)
        val body=JSONObject().put("amountMinor",4500)
        val key=PaymentReferences.fingerprint("alice",body)
        check(key!=PaymentReferences.fingerprint("bob",body))
        check(key!=PaymentReferences.fingerprint("alice",body.put("amountMinor",5000)))
    }
    @Test fun amountsAndPhones() {
        check(minor("25000.05")==2500005L)
        check(runCatching { minor("1.009") }.isFailure)
        val body=JSONObject().put("invoiceId",PaymentReferences().invoice).put("unitId",UUID.randomUUID().toString())
            .put("paymentMethod","MPESA").put("purpose","MONTHLY_RENT").put("currency","KES").put("amountMinor",5000)
        for(number in listOf("254712345678","254112345678")) Operation.initiate.validate(Role.TENANT,body.put("phoneNumber",number))
        check(runCatching { Operation.initiate.validate(Role.TENANT,body.put("amountMinor",5050)) }.isFailure)
    }
    @Test fun gates() {
        for(role in Role.entries) {
            check(Operation.overview.permits(role)==(role==Role.ADMIN))
            check(Operation.initiate.permits(role)==(role==Role.TENANT))
            check(Operation.verifyDirect.permits(role)==(role in listOf(Role.LANDLORD,Role.ADMIN)))
        }
        check(Operation.entries.filter { it.permits(null) }==listOf(Operation.accept))
        check(runCatching { Operation.queryMpesa.url("../users") }.isFailure)
    }
}
