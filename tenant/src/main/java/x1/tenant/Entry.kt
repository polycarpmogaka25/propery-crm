package x1.tenant

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.InputType.*
import android.view.View
import android.widget.*
import org.json.*
import java.time.*
import x1.ui.*
import x1.core.*

class Entry : Screen() {
    private val area get()=Area.valueOf(requireArguments().getString("area")!!)

    override fun render() {
        title(area.create)
        val retry=content.action("Reload units",true) { render() }
        task {
            val excluded=if(area==Area.MOVE) api.list(area.path)
                .filter { it.s("status") !in listOf("WITHDRAWN","COMPLETED") }.map { it.unitId() }
                else emptyList()
            val units=api.list("units").filter { u ->
                val status=u.s("status")
                val mine=u.optBoolean("assignedToMe")
                when(area) {
                    Area.VIEW -> status=="AVAILABLE" && listOf("agent","agentId","caretaker","caretakerId")
                        .any { u.s(it).isNotBlank() || u.optJSONObject("property")?.s(it)?.isNotBlank()==true }
                    Area.PAY -> mine && status in listOf("RESERVED","OCCUPIED")
                    else -> mine && status=="OCCUPIED" && u.s("id") !in excluded
                }
            }
            if(units.isEmpty()) {
                content.column().label(when(area) {
                    Area.VIEW -> "No available units with an agent or caretaker."
                    Area.PAY -> "Reserve a unit before making a payment."
                    Area.FIX -> "Repairs are available for your occupied units."
                    Area.MOVE -> "You need an occupied unit with no active notice."
                })
                return@task
            }
            retry.visibility=View.GONE
            content.column().apply {
                val unit=choice("Property and unit",units.map {
                    it.s("name").ifBlank { "Unit "+it.s("id") }+" · "+it.s("status").lowercase()
                })
                val read:()->JSONObject=when(area) {
                    Area.VIEW -> viewing()
                    Area.PAY -> payment()
                    Area.FIX -> maintenance()
                    Area.MOVE -> notice()
                }
                action(if(area==Area.PAY) "Review payment" else area.create) {
                    try {
                        val data=read().put("unitId",units[unit.selectedItemPosition].get("id"))
                        if(area==Area.PAY) {
                            val target=data.s("phoneNumber").ifBlank { data.s("transactionReference") }
                            confirm("KES "+data.s("amount")+" · "+data.s("paymentType")+"\n"+unit.selectedItem+
                                "\n"+data.s("paymentMethod")+" · "+target,
                                if(data.s("paymentMethod")=="MPESA") "Send STK prompt" else "Submit reference") { send(data) }
                        } else send(data)
                    } catch(e:IllegalArgumentException) { message(e.message ?: "Check the details.") }
                }
            }
        }
    }

    private fun send(data:JSONObject) = task {
        val result=api.one(area.path,"POST",data)
        message(if(result.s("status")=="PENDING" && area==Area.PAY)
            "Payment pending. Open payment details to check status." else "Submitted")
        parentFragmentManager.popBackStack()
    }

    private fun LinearLayout.date(initial:LocalDate,changed:(LocalDate)->Unit) {
        var selected=initial
        val button=action("Date   ·   $selected",true) {}
        button.setOnClickListener {
            DatePickerDialog(context,{ _,y,m,d ->
                selected=LocalDate.of(y,m+1,d)
                button.text="Date   ·   $selected"
                changed(selected)
            },selected.year,selected.monthValue-1,selected.dayOfMonth).apply {
                datePicker.minDate=System.currentTimeMillis()
                show()
            }
        }
    }

    private fun LinearLayout.viewing():()->JSONObject {
        var day=LocalDate.now().plusDays(1)
        var time=LocalTime.of(10,0)
        label("An agent will host your visit, or the caretaker if no agent is assigned.",15,muted)
        date(day) { day=it }
        val button=action("Time   ·   $time",true) {}
        button.setOnClickListener {
            TimePickerDialog(context,{ _,h,m ->
                time=LocalTime.of(h,m)
                button.text="Time   ·   $time"
            },time.hour,time.minute,true).show()
        }
        return {
            require(day.atTime(time).isAfter(LocalDateTime.now())) { "Choose a future appointment." }
            obj("scheduledAt" to day.atTime(time).toString())
        }
    }

    private fun LinearLayout.payment():()->JSONObject {
        val purpose=choice("Payment for",listOf("DEPOSIT","INITIAL_RENT","RENT"))
        val amount=field("Amount in KES",TYPE_CLASS_NUMBER or TYPE_NUMBER_FLAG_DECIMAL)
        val method=choice("Payment method",listOf("MPESA","BANK_TRANSFER"))
        val phone=column(mist,10)
        val number=phone.field("Phone · 2547… or 2541…",TYPE_CLASS_PHONE)
        val bank=column(mist,10)
        val ref=bank.field("Transaction reference")
        bank.visibility=View.GONE
        method.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(p:AdapterView<*>?) {}
            override fun onItemSelected(p:AdapterView<*>?,v:View?,pos:Int,id:Long) {
                phone.visibility=if(pos==0) View.VISIBLE else View.GONE
                bank.visibility=if(pos==1) View.VISIBLE else View.GONE
            }
        }
        return {
            val money=amount.value().toBigDecimalOrNull()
            require(money!=null && money.signum()>0 && money.scale() in 0..2) { "Enter a positive KES amount with up to two decimals." }
            val b=obj("amount" to money,"paymentType" to purpose.selectedItem,"paymentMethod" to method.selectedItem)
            if(method.selectedItemPosition==0) {
                val n=number.value()
                require(Regex("254[71][0-9]{8}").matches(n)) { "Use 254712345678 or 254112345678 format." }
                b.put("phoneNumber",n).put("transactionReference","")
            } else b.put("transactionReference",ref.value())
        }
    }

    private fun LinearLayout.maintenance():()->JSONObject {
        val category=choice("Category",listOf("PLUMBING","ELECTRICAL","STRUCTURAL","OTHER"))
        val priority=choice("Priority",listOf("LOW","MEDIUM","HIGH","URGENT"))
        val description=field("Describe the problem",TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_MULTI_LINE)
        val photos=field("Photo links · optional, one per line",TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_MULTI_LINE)
        return {
            val urls=photos.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
            require(urls.all { it.startsWith("https://") && android.util.Patterns.WEB_URL.matcher(it).matches() }) { "Use HTTPS photo links." }
            obj("category" to category.selectedItem,"priority" to priority.selectedItem,
                "description" to description.value(),"photoUrls" to JSONArray(urls))
        }
    }

    private fun LinearLayout.notice():()->JSONObject {
        var day=LocalDate.now().plusDays(30)
        val hint=label("Allow at least 30 days for standard notice.",15,muted)
        date(day) {
            day=it
            hint.text=if(day.isBefore(LocalDate.now().plusDays(30))) "Short notice · less than 30 days" else "Standard notice"
        }
        val reason=field("Reason for leaving",TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_MULTI_LINE)
        return {
            require(!day.isBefore(LocalDate.now())) { "Choose today or later." }
            obj("intendedMoveOutDate" to day.toString(),"reason" to reason.value())
        }
    }
}
