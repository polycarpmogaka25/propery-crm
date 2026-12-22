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
import x1.ui.mint
import x1.ui.muted
import x1.ui.pretty
import x1.ui.roleCard
import x1.ui.value

class Login : Screen() {
    override fun render() {
        val register=arguments?.getBoolean("register")==true
        if(api.demo && arguments==null) {
            content.removeAllViews()
            content.banner("PROJECT X1    /    DEMO","One address.\nFive perspectives.","Choose a role to explore the same properties and requests.")
            if(host.canConfigure) content.link("Connect a server for Google or email",x1.ui.R.drawable.ic_verified) { host.configure() }
            content.label("Choose your workspace",19,ink,true)
            val icons=listOf(x1.ui.R.drawable.ic_home,x1.ui.R.drawable.ic_badge,x1.ui.R.drawable.ic_build,x1.ui.R.drawable.ic_verified,x1.ui.R.drawable.ic_apartment)
            val descriptions=listOf("Viewings, rent and repairs","Listings, offers and leases","Visits, keys and work orders","Approvals and reconciliation","Income and property oversight")
            Role.entries.forEachIndexed { i, role ->
                content.roleCard(role.name.pretty(),descriptions[i],icons[i]) {
                    api.explore(role)
                    host.dashboard()
                }
            }
            content.label("Sample data only. No real transactions.",14,muted)
            content.link("Preview tenant sign-in",x1.ui.R.drawable.ic_person) { host.open(Login().apply { arguments=Bundle() }) }
            return
        }
        title(if(register) "Create account" else "Welcome home")
        content.label(if(register) "New accounts are created as tenants." else "Access your account with Google or email.",16,muted)
        if(host.canConfigure && !api.demo) content.link("Server · "+android.net.Uri.parse(api.base).host,x1.ui.R.drawable.ic_verified) { host.configure() }
        content.googleButton(register) {
            if(api.demo && host.canConfigure) host.configure() else task { googleAccess() }
        }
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
        if(api.demo) {
            content.label("Use sample data only. Demo sign-in skips credential verification.",14,muted)
        }
    }
}

enum class Area(val path:String,val heading:String,val create:String) {
    VIEW("viewings","Viewings","Book a viewing"),
    PAY("payments","Payments","Make a payment"),
    FIX("maintenance","Maintenance","Report an issue"),
    MOVE("vacation-notices","Move-out notices","Give notice")
}
fun areaArgs(a:Area)=Bundle().apply { putString("area",a.name) }

class Home : Screen() {
    override fun render() {
        title("My home")
        val hero=content.column(ink)
        val name=hero.label("Tenant profile",23,Color.WHITE,true)
        val email=hero.label("",15,mint)
        hero.link("View profile",x1.ui.R.drawable.ic_person) { host.open(Profile()) }
        content.label("Manage your tenancy",18,ink,true)
        Area.entries.forEach { a ->
            content.column().apply {
                label(a.heading,20,ink,true)
                label(when(a) {
                    Area.VIEW -> "Book a visit or cancel an appointment."
                    Area.PAY -> "Pay by M-Pesa and check receipts."
                    Area.FIX -> "Report a problem and track repairs."
                    Area.MOVE -> "Plan your departure or withdraw notice."
                },15,muted)
                link("Open ${a.heading.lowercase()}",when(a) {
                    Area.VIEW -> x1.ui.R.drawable.ic_calendar_month
                    Area.PAY -> x1.ui.R.drawable.ic_wallet
                    Area.FIX -> x1.ui.R.drawable.ic_build
                    Area.MOVE -> x1.ui.R.drawable.ic_key
                }) {
                    host.open(Records().apply { arguments=areaArgs(a) })
                }
            }
        }
        task {
            val me=api.one("users/me")
            name.text=me.s("name").ifBlank { me.s("fullName").ifBlank { "Tenant" } }
            email.text=me.s("email")
        }
    }
}

class Profile : Screen() {
    override fun render() {
        title("My profile")
        val info=content.column()
        content.link("Sign out",x1.ui.R.drawable.ic_logout) { host.signOut() }
        task {
            val me=api.one("users/me")
            for(k in listOf("name","fullName","email","phoneNumber","role"))
                if(me.s(k).isNotBlank()) info.label(me.s(k))
        }
    }
}
