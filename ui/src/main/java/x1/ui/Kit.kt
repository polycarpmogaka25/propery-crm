package x1.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.*
import java.math.BigDecimal
import java.util.Locale

val ink=R.color.x_ink
val muted=R.color.x_secondary
val teal=R.color.x_primary
fun Context.dp(n:Int)=(n*resources.displayMetrics.density).toInt()
fun String.pretty()=replace(Regex("([a-z])([A-Z])"),"$1 $2").replace('_',' ').lowercase().replaceFirstChar { it.uppercase() }.replace(" id"," ID")
fun money(minor:Long)="KES "+String.format(Locale.US,"%,.2f",BigDecimal.valueOf(minor,2))
fun LinearLayout.column(fill:Int=R.color.x_surface,pad:Int=16)=LinearLayout(context).also {
    it.orientation=LinearLayout.VERTICAL
    val d=context.dp(pad)
    it.setPadding(d,d,d,d)
    it.background=GradientDrawable().apply {
        setColor(context.getColor(fill))
        cornerRadius=context.dp(20).toFloat()
        if(fill==R.color.x_surface) setStroke(context.dp(1),context.getColor(R.color.x_border))
    }
    addView(it,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=context.dp(12) })
}
fun LinearLayout.label(value:String,size:Int=16,color:Int=ink,bold:Boolean=false)=TextView(context).also {
    it.text=value
    it.textSize=size.toFloat()
    it.setTextColor(context.getColor(color))
    it.typeface=Typeface.create(if(bold) "sans-serif-medium" else "sans-serif",Typeface.NORMAL)
    it.fontFeatureSettings="tnum"
    it.setPadding(0,0,0,context.dp(7))
    addView(it,-1,-2)
}
fun LinearLayout.banner(kicker:String,headline:String,sub:String) {
    column(R.color.x_canopy,20).apply {
        val brand=label(kicker,13,R.color.x_gold,true)
        brand.letterSpacing=0.08f
        brand.gravity=Gravity.CENTER_VERTICAL
        brand.setCompoundDrawablesRelative(context.getDrawable(R.drawable.brand)?.apply {
            setBounds(0,0,context.dp(64),context.dp(64))
        },null,null,null)
        label(headline,27,R.color.x_white,true)
        label(sub,15,R.color.x_white)
    }
}
fun LinearLayout.action(title:String,secondary:Boolean=false,run:()->Unit)=MaterialButton(context).also {
    it.text=title
    it.isAllCaps=false
    it.minimumHeight=context.dp(58)
    it.cornerRadius=context.dp(14)
    it.setTextColor(context.getColor(if(secondary) teal else R.color.x_white))
    val normal=context.getColor(if(secondary) R.color.x_tint else R.color.x_canopy)
    it.backgroundTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed),intArrayOf()),
        intArrayOf(if(secondary) context.getColor(R.color.x_border) else Color.rgb(20,99,52),normal))
    it.setOnClickListener { run() }
    addView(it,-1,-2)
}
fun MaterialButton.gold() {
    backgroundTintList=ColorStateList.valueOf(context.getColor(R.color.x_gold))
    setTextColor(Color.rgb(20,29,24))
    iconTint=ColorStateList.valueOf(currentTextColor)
}
fun LinearLayout.link(text:String,iconId:Int,click:()->Unit)=action(text,true,click).apply {
    setIconResource(iconId)
    iconTint=ColorStateList.valueOf(context.getColor(teal))
    gravity=Gravity.START or Gravity.CENTER_VERTICAL
    iconPadding=context.dp(12)
    setTextColor(context.getColor(ink))
}
fun LinearLayout.field(title:String,type:Int=1):TextInputEditText {
    val box=TextInputLayout(context)
    box.boxBackgroundMode=TextInputLayout.BOX_BACKGROUND_OUTLINE
    box.hint=title
    box.boxStrokeColor=context.getColor(R.color.x_brass)
    box.boxBackgroundColor=context.getColor(R.color.x_alt)
    val edit=TextInputEditText(box.context)
    edit.inputType=type
    edit.setTextColor(context.getColor(ink))
    edit.fontFeatureSettings="tnum"
    box.addView(edit,-1,-2)
    addView(box,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=context.dp(12) })
    return edit
}
fun LinearLayout.choice(title:String,options:List<String>)=Spinner(context).also {
    label(title,14,muted,true)
    it.adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,options)
    addView(it,-1,context.dp(54))
}
fun EditText.value()=text.toString().trim().also { require(it.isNotBlank()) { "Complete all required fields." } }
fun LinearLayout.pill(state:String) {
    val (fg,bg)=when(state) {
        "AVAILABLE","PAID","COMPLETED","SETTLED","APPROVED","GRANTED","VERIFIED" -> "1B7A43" to "E6F4EC"
        "RESERVED","CONFIRMED","IN_PROGRESS","VIEWING" -> "1D4E89" to "E8F0FA"
        "PENDING","VERIFYING","SHORT_NOTICE","DISPUTED","RESCHEDULED" -> "9A6300" to "FDF3D7"
        "TRANSFERRED_TO_RECONCILIATION","REWORK_REQUIRED","ESCALATED" -> "5B3B96" to "F2ECFB"
        "FAILED","REJECTED","OVERDUE","HIGH","URGENT","EMERGENCY","NO_SHOW","TENANT_NO_SHOW","HOST_NO_SHOW" -> "B42318" to "FEECEB"
        else -> "344038" to "E7ECE9"
    }
    label(state.replace('_',' '),12,ink,true).apply {
        setTextColor(Color.parseColor("#$fg"))
        background=GradientDrawable().apply { setColor(Color.parseColor("#$bg"));cornerRadius=context.dp(14).toFloat() }
        setPadding(context.dp(10),context.dp(5),context.dp(10),context.dp(5))
        layoutParams=LinearLayout.LayoutParams(-2,-2).apply { bottomMargin=context.dp(8) }
    }
}
