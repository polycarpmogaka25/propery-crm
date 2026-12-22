package x1.app

import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import x1.ui.field
import x1.ui.dp
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.*
import androidx.fragment.app.*
import x1.core.Api
import x1.ui.Host
import x1.tenant.*

class MainActivity : AppCompatActivity(), Host {
    override val roleLabel get() = api.role.name
    private fun landing():Fragment=when(api.role) {
        x1.core.Role.TENANT -> if(api.demo) TenantDesk() else Home()
        x1.core.Role.AGENT -> x1.agent.AgentDesk()
        x1.core.Role.ADMIN -> x1.admin.AdminDesk()
        x1.core.Role.CARETAKER -> x1.caretaker.CaretakerDesk()
        x1.core.Role.LANDLORD -> x1.landlord.LandlordDesk()
    }
    override fun dashboard() { open(landing(),true) }
    override fun tenantAccount() { if(api.role==x1.core.Role.TENANT && !api.demo) open(Home()) }
    override fun signOut() {
        api.logout()
        if(!api.demo) lifecycleScope.launch { clearGoogleSession(applicationContext) }
        open(Login(),true)
    }

    override val canConfigure get()=BuildConfig.DEBUG && BuildConfig.API_BASE.isBlank()
    override fun configure() {
        if(!canConfigure || api.signedIn) return
        val form=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(16),dp(20),0)
        }
        val origin=form.field("HTTPS server origin").apply { setText(api.base) }
        val web=form.field("Google web client ID").apply { setText(api.googleId) }
        val dialog=AlertDialog.Builder(this).setTitle("Connect to your server")
            .setMessage("Use only your trusted Property CRM server. It will receive your sign-in details. Omit /api.")
            .setView(form).setNegativeButton("Cancel",null)
            .setNeutralButton("Demo") { _,_-> session=Api("",BuildConfig.GOOGLE_WEB_ID); open(Login(),true) }
            .setPositiveButton("Connect",null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val base=origin.text.toString().trim().trimEnd('/')
            val uri=runCatching { java.net.URI(base) }.getOrNull()
            val id=web.text.toString().trim()
            if(uri==null || uri.scheme!="https" || uri.host.isNullOrBlank() ||
                uri.userInfo!=null || uri.query!=null || uri.fragment!=null || uri.path.isNotEmpty()) {
                origin.error="Enter an HTTPS origin, e.g. https://crm.example.com"
            } else if(id.isNotEmpty() && !id.endsWith(".apps.googleusercontent.com")) {
                web.error="Use the web client ID, never a client secret."
            } else {
                session=Api(base,id)
                dialog.dismiss()
                open(Login(),true)
            }
        }
    }
    override val api get() = session
    companion object {
        private var session=Api(BuildConfig.API_BASE,BuildConfig.GOOGLE_WEB_ID)
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(if(api.signedIn) savedInstanceState else null)
        val container=FragmentContainerView(this).apply { id=R.id.host }
        WindowCompat.setDecorFitsSystemWindows(window,false)
        ViewCompat.setOnApplyWindowInsetsListener(container) { v,insets ->
            val p=insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(p.left,p.top,p.right,p.bottom)
            insets
        }
        setContentView(container)
        if(savedInstanceState==null || !api.signedIn) open(if(api.signedIn) landing() else Login(),true)
    }
    override fun open(screen:Fragment,root:Boolean) {
        val fm=supportFragmentManager
        if(fm.isStateSaved) return
        if(root) fm.popBackStackImmediate(null,FragmentManager.POP_BACK_STACK_INCLUSIVE)
        fm.commit {
            setReorderingAllowed(true)
            replace(R.id.host,screen)
            if(!root) addToBackStack(null)
        }
    }
}
