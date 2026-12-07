package com.aslambek.decale

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Décalé : l'interface est la page web embarquée (assets/index.html). */
class MainActivity : ComponentActivity() {

    lateinit var web: WebView
    lateinit var billing: BillingHelper
    lateinit var banner: BannerHelper

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF0B0F1A.toInt()) }
        web = WebView(this).apply { setBackgroundColor(0xFF0B0F1A.toInt()) }
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val adBox = FrameLayout(this).apply { visibility = android.view.View.GONE; setBackgroundColor(0xFF0B0F1A.toInt()) }
        root.addView(adBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme == "http" || u.scheme == "https") {
                    startActivity(Intent(Intent.ACTION_VIEW, u))
                    return true
                }
                return false
            }
        }

        Reminders.createChannel(this)
        banner = BannerHelper(this, adBox)
        billing = BillingHelper(this) { premium -> notifyPremium(premium) }
        web.addJavascriptInterface(Bridge(this), "Android")
        web.loadUrl("file:///android_asset/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(function(){var o=document.getElementById('ov');if(o&&o.classList.contains('on')){o.classList.remove('on');return 1}return 0})()") { r ->
                    if (r != "1") {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })

        billing.start()
        banner.start()
    }

    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    fun notifyPremium(premium: Boolean) {
        banner.setPremium(premium)
        runOnUiThread { web.evaluateJavascript("window.onPremium&&window.onPremium($premium)", null) }
    }

    override fun onResume() {
        super.onResume()
        if (::billing.isInitialized) billing.refresh(showResult = false)
        if (::banner.isInitialized) banner.resume()
    }

    override fun onPause() {
        if (::banner.isInitialized) banner.pause()
        super.onPause()
    }

    override fun onDestroy() {
        billing.end()
        banner.destroy()
        web.destroy()
        super.onDestroy()
    }
}
