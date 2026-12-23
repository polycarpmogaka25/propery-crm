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
        x1.core.Role.TENANT -> TenantDesk()
        x1.core.Role.AGENT -> x1.agent.AgentDesk()
        x1.core.Role.ADMIN -> x1.admin.AdminDesk()
        x1.core.Role.CARETAKER -> x1.caretaker.CaretakerDesk()
        x1.core.Role.LANDLORD -> x1.landlord.LandlordDesk()
    }
    override fun dashboard() { open(landing(),true) }
    override fun signOut() {
        api.logout()
        lifecycleScope.launch { clearGoogleSession(applicationContext) }
        open(Login(),true)
    }

    override val api get() = session
    companion object {
        private val session=Api(BuildConfig.API_BASE,BuildConfig.GOOGLE_WEB_ID)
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
