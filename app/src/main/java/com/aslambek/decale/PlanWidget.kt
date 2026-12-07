package com.aslambek.decale

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Widget : prochain poste + prochaine étape du plan. Données envoyées par la page (horodatées). */
class PlanWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = render(c, m, ids)

    companion object {
        fun save(c: Context, json: String) {
            if (json == Prefs.widget(c)) return
            Prefs.setWidget(c, json)
            refresh(c)
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, PlanWidget::class.java))
            if (ids.isNotEmpty()) render(c, m, ids)
        }

        private fun fmt(at: Long, now: Long, lang: String): String {
            val t = Calendar.getInstance().apply { timeInMillis = at }
            val n = Calendar.getInstance().apply { timeInMillis = now }
            val hm = SimpleDateFormat("HH:mm", Locale.FRANCE).format(t.time)
            val dd = (t.get(Calendar.DAY_OF_YEAR) - n.get(Calendar.DAY_OF_YEAR) + 365) % 365
            val en = lang == "en"
            return when (dd) {
                0 -> (if (en) "Today " else "Aujourd'hui ") + hm
                1 -> (if (en) "Tomorrow " else "Demain ") + hm
                else -> SimpleDateFormat("EEE d", if (en) Locale.ENGLISH else Locale.FRANCE).format(t.time) + " · " + hm
            }
        }

        private fun render(c: Context, m: AppWidgetManager, ids: IntArray) {
            val now = System.currentTimeMillis()
            val o = try { JSONObject(Prefs.widget(c)) } catch (e: Exception) { JSONObject() }
            val lang = o.optString("lang", "fr")
            val en = lang == "en"
            val v = RemoteViews(c.packageName, R.layout.widget)
            var title = if (en) "Open Décalé" else "Ouvre Décalé"
            var whenTxt = ""
            var label = if (en) "Next shift" else "Prochain poste"
            o.optJSONArray("shifts")?.let { a ->
                for (i in 0 until a.length()) {
                    val s = a.getJSONObject(i)
                    if (s.optLong("e") > now) {
                        if (s.optLong("s") <= now) {
                            label = if (en) "On shift" else "En poste"
                            title = s.optString("label")
                            val left = (s.optLong("e") - now) / 60000
                            whenTxt = (if (en) "Ends at " else "Fin à ") + SimpleDateFormat("HH:mm", Locale.FRANCE).format(s.optLong("e")) +
                                " · " + (left / 60) + "h" + String.format(Locale.FRANCE, "%02d", left % 60) + (if (en) " left" else " restantes")
                        } else {
                            title = s.optString("label")
                            whenTxt = fmt(s.optLong("s"), now, lang)
                        }
                        break
                    }
                }
            }
            var next = ""
            o.optJSONArray("events")?.let { a ->
                for (i in 0 until a.length()) {
                    val e = a.getJSONObject(i)
                    if (e.optLong("at") > now) { next = fmt(e.optLong("at"), now, lang) + "  " + e.optString("title"); break }
                }
            }
            v.setTextViewText(R.id.w_label, label)
            v.setTextViewText(R.id.w_title, title)
            v.setTextViewText(R.id.w_when, whenTxt)
            v.setTextViewText(R.id.w_next, next)
            val pi = PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            v.setOnClickPendingIntent(R.id.w_root, pi)
            m.updateAppWidget(ids, v)
        }
    }
}
