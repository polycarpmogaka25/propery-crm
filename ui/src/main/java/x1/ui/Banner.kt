package x1.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*

fun LinearLayout.banner(kicker:String,headline:String,sub:String):LinearLayout {
    val hero=column(ink,22)
    hero.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
        intArrayOf(0xff241952.toInt(),0xff4a28a9.toInt(),0xff6a3de8.toInt())).apply {
        cornerRadius=context.dp(26).toFloat()
    }
    hero.label(kicker,13,mint,true).apply {
        gravity=Gravity.CENTER_VERTICAL
        letterSpacing=0.09f
        compoundDrawablePadding=context.dp(8)
        setCompoundDrawablesRelative(context.getDrawable(R.drawable.ic_residence)?.mutate()?.apply {
            setBounds(0,0,context.dp(42),context.dp(42))
        },null,null,null)
        setPadding(0,0,0,context.dp(18))
    }
    hero.label(headline,30,Color.WHITE,true)
    hero.label(sub,15,mint)
    return hero
}
fun LinearLayout.roleCard(name:String,description:String,icon:Int,run:()->Unit) {
    val card=column(Color.WHITE,14)
    card.orientation=LinearLayout.HORIZONTAL
    card.gravity=Gravity.CENTER_VERTICAL
    card.isFocusable=true
    card.setOnClickListener { run() }
    val size=context.dp(46)
    card.addView(ImageView(context).apply {
        background=GradientDrawable().apply { setColor(mint); cornerRadius=context.dp(15).toFloat() }
        setImageResource(icon)
        val p=context.dp(10)
        setPadding(p,p,p,p)
    },size,size)
    val body=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL }
    card.addView(body,LinearLayout.LayoutParams(0,-2,1f).apply { marginStart=context.dp(14) })
    body.label(name,18,ink,true).setPadding(0,0,0,context.dp(2))
    body.label(description,14,muted).setPadding(0,0,0,0)
    card.addView(ImageView(context).apply { setImageResource(R.drawable.ic_arrow_forward) })
}
