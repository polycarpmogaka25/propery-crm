package x1.tenant

import android.graphics.Color
import android.os.Bundle
import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
import x1.ui.link
import x1.core.Role
import x1.core.obj
import x1.core.s
import x1.ui.Screen
import x1.ui.action
import x1.ui.banner
import x1.ui.column
import x1.ui.field
import x1.ui.ink
import x1.ui.label
import x1.ui.muted
import x1.ui.pretty
import x1.ui.value

class Login : Screen() {
    override fun render() {
        val register=arguments?.getBoolean("register")==true
        content.banner("PROJECT X1",if(register) "Create your account" else "Welcome home",if(register) "Tenant registration" else "Your property, visits and payments in one place.")
        content.googleButton(register) { task { googleAccess() } }
        content.label("OR USE EMAIL",12,muted,true).gravity=android.view.Gravity.CENTER
        content.column().apply {
            val name=if(register) field("Full name") else null
            val phone=if(register) field("Phone · +254712345678",android.text.InputType.TYPE_CLASS_PHONE) else null
            val email=field("Email address",TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            val password=field("Password",TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD)
            if(register) label("Use 8–72 characters including uppercase, lowercase, a number and a symbol.",14,muted)
            action(if(register) "Register as tenant" else "Sign in") {
                task {
                    require(android.util.Patterns.EMAIL_ADDRESS.matcher(email.value()).matches()) { "Enter a valid email." }
                    val secret=password.text.toString()
                    require(secret.isNotBlank()) { "Enter a password." }
                    val b=obj("email" to email.value(),"password" to secret)
                    if(name!=null && phone!=null) {
                        val number=phone.value().replace(" ","")
                        require(Regex("[+][1-9][0-9]{6,14}").matches(number)) { "Include the country code, e.g. +254712345678." }
                        require(name.value().length in 2..120) { "Enter your full name." }
                        b.put("fullName",name.value()).put("phoneNumber",number).put("role","TENANT")
                    }
                    api.signIn(if(register) "register" else "login",b)
                    host.dashboard()
                }
            }
            if(!register) action("Create tenant account",true) {
                host.open(Login().apply { arguments=Bundle().apply { putBoolean("register",true) } })
            }
        }
        if(!register) content.link("Accept a staff invitation",x1.ui.R.drawable.ic_badge) {
            host.open(x1.ui.ServicePage.forOp(x1.core.Operation.accept))
        } else content.action("Back to sign in",true) { parentFragmentManager.popBackStack() }
    }
}
