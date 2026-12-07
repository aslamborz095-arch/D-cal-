package com.aslambek.decale

import android.content.Context
import android.content.Intent
import android.webkit.JavascriptInterface
import androidx.core.content.FileProvider
import java.io.File
import android.util.Base64
import com.google.android.play.core.review.ReviewManagerFactory

/** Pont exposé à la page sous le nom window.Android. */
class Bridge(private val a: MainActivity) {

    @JavascriptInterface
    fun isPremium(): Boolean = Prefs.isPremium(a)

    @JavascriptInterface
    fun prices(): String = a.billing.prices()

    @JavascriptInterface
    fun purchase(sku: String) = a.runOnUiThread { a.billing.buy(sku) }

    @JavascriptInterface
    fun restore() = a.runOnUiThread { a.billing.refresh(showResult = true) }

    @JavascriptInterface
    fun adPrivacyRequired(): Boolean = a.banner.privacyRequired()

    @JavascriptInterface
    fun adPrivacy() = a.runOnUiThread { a.banner.showPrivacyOptions() }

    @JavascriptInterface
    fun askNotif() = a.runOnUiThread { a.askNotifications() }

    @JavascriptInterface
    fun scheduleReminders(json: String) = Reminders.schedule(a, json)

    @JavascriptInterface
    fun updateWidget(json: String) = PlanWidget.save(a, json)

    /** Demande d'avis Google Play (le système décide s'il l'affiche). */
    @JavascriptInterface
    fun askReview() = a.runOnUiThread {
        val m = ReviewManagerFactory.create(a)
        m.requestReviewFlow().addOnCompleteListener { t -> if (t.isSuccessful) m.launchReviewFlow(a, t.result) }
    }

    /** Partage d'une image PNG (planning du mois). */
    @JavascriptInterface
    fun saveImage(name: String, b64: String) {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(a.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, safe).apply { writeBytes(Base64.decode(b64, Base64.DEFAULT)) }
        val uri = FileProvider.getUriForFile(a, a.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            setType("image/png")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Mon planning, fait avec Décalé")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        a.runOnUiThread { a.startActivity(Intent.createChooser(send, "Partager mon planning")) }
    }

    /** Partage d'un fichier (sauvegarde .json, planning .ics) via la feuille de partage Android. */
    @JavascriptInterface
    fun saveFile(name: String, data: String, type: String) {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(a.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, safe).apply { writeText(data) }
        val uri = FileProvider.getUriForFile(a, a.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            setType(type)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        a.runOnUiThread { a.startActivity(Intent.createChooser(send, safe)) }
    }
}

object Prefs {
    private const val FILE = "decale"
    private fun p(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun isPremium(c: Context) = p(c).getBoolean("premium", false)
    fun setPremium(c: Context, v: Boolean) = p(c).edit().putBoolean("premium", v).apply()
    fun reminders(c: Context) = p(c).getString("reminders", "[]") ?: "[]"
    fun setReminders(c: Context, v: String) = p(c).edit().putString("reminders", v).apply()
    fun widget(c: Context) = p(c).getString("widget", "{}") ?: "{}"
    fun setWidget(c: Context, v: String) = p(c).edit().putString("widget", v).apply()
}
