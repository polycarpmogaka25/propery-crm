package x1.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.*

val ink=Color.rgb(29,24,52)
val teal=Color.rgb(106,61,232)
val mist=Color.rgb(246,245,251)
val muted=Color.rgb(92,88,113)
val mint=Color.rgb(235,229,255)
fun Context.dp(v:Int)=(v*resources.displayMetrics.density).toInt()
fun LinearLayout.column(fill:Int=Color.WHITE,pad:Int=18) = LinearLayout(context).also {
    it.orientation=LinearLayout.VERTICAL
    val d=context.dp(pad)
    it.setPadding(d,d,d,d)
    it.background=GradientDrawable().apply { setColor(fill); cornerRadius=context.dp(21).toFloat() }
    addView(it,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=context.dp(14) })
}
fun LinearLayout.label(value:String,size:Int=16,color:Int=ink,bold:Boolean=false) =
    TextView(context).also {
        it.text=value
        it.textSize=size.toFloat()
        it.setTextColor(color)
        if(bold) it.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL),Typeface.BOLD)
        it.setPadding(0,0,0,context.dp(8))
        addView(it,-1,-2)
    }
fun LinearLayout.action(title:String,secondary:Boolean=false,run:()->Unit) =
    MaterialButton(context).also {
        it.text=title
        it.isAllCaps=false
        it.cornerRadius=context.dp(14)
        it.minimumHeight=context.dp(56)
        it.setTextColor(if(secondary) teal else Color.WHITE)
        it.setBackgroundColor(if(secondary) mint else teal)
        it.setOnClickListener { run() }
        addView(it,-1,-2)
    }
fun LinearLayout.field(title:String,type:Int=1):TextInputEditText {
    val box=TextInputLayout(context)
    box.boxBackgroundMode=TextInputLayout.BOX_BACKGROUND_OUTLINE
    box.hint=title
    val edit=TextInputEditText(box.context)
    edit.inputType=type
    box.addView(edit,-1,-2)
    addView(box,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=context.dp(12) })
    return edit
}
fun LinearLayout.choice(title:String,options:List<String>) = Spinner(context).also {
    label(title,14,muted,true)
    it.adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,options)
    addView(it,-1,context.dp(54))
}
fun EditText.value()=text.toString().trim().also { require(it.isNotBlank()) { "Complete all required fields." } }
