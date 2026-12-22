package x1.ui

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import x1.core.*

interface Host {
    val canConfigure:Boolean
    fun configure()
    fun dashboard()
    fun tenantAccount()
    val api:Api
    val roleLabel:String
    fun signOut()
    fun open(screen:Fragment,root:Boolean=false)
}

abstract class Screen : Fragment() {
    val host get()=requireActivity() as Host
    val api get()=host.api
    private var busy=false
    private var panel:LinearLayout?=null
    val content get()=checkNotNull(panel)
    override fun onCreateView(inflater:LayoutInflater,container:ViewGroup?,state:Bundle?):View {
        val scroll=ScrollView(requireContext())
        scroll.setBackgroundColor(mist)
        val parent=LinearLayout(requireContext()).apply { orientation=LinearLayout.VERTICAL }
        scroll.addView(parent)
        panel=parent.column(mist,22)
        return scroll
    }
    override fun onDestroyView() { panel=null; busy=false; super.onDestroyView() }
    override fun onViewCreated(view:View,state:Bundle?) { render() }
    abstract fun render()
    fun title(name:String) {
        content.removeAllViews()
        if(parentFragmentManager.backStackEntryCount>0)
            content.label("Back",16,teal,true).apply {
                setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_back,0,0,0)
                compoundDrawablePadding=context.dp(8)
                gravity=Gravity.CENTER_VERTICAL
                minimumHeight=context.dp(48)
                setOnClickListener { parentFragmentManager.popBackStack() }
            }
        content.label(if(api.demo) "X1    /    DEMO   •   No real payments" else if(api.signedIn) "X1    /    ${host.roleLabel}" else "PROJECT X1",13,teal,true)
        content.label(name,30,ink,true)
    }
    fun message(text:String) = Toast.makeText(requireContext(),text,Toast.LENGTH_LONG).show()
    fun task(work:suspend ()->Unit) {
        if(busy) return
        busy=true
        val bar=ProgressBar(requireContext(),null,android.R.attr.progressBarStyleHorizontal)
        bar.isIndeterminate=true
        content.addView(bar,0)
        viewLifecycleOwner.lifecycleScope.launch {
            try { work() }
            catch(e:CancellationException) { throw e }
            catch(e:Expired) { host.signOut(); message("Please sign in again.") }
            catch(e:Exception) {
                message(when(e) {
                    is java.io.IOException -> "Connection interrupted. Refresh records before submitting again."
                    is org.json.JSONException -> "Unexpected API response. Check the server mapping."
                    is IllegalArgumentException, is IllegalStateException -> e.message ?: "Check your details."
                    else -> "Could not complete this action. Please try again."
                })
            } finally { (bar.parent as? ViewGroup)?.removeView(bar); busy=false }
        }
    }
}

