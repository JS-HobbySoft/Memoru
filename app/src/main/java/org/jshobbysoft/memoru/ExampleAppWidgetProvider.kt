package org.jshobbysoft.memoru

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

class ExampleAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        startTicker(context)
        updateWidget(context)
        scheduleNextUpdate(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        startTicker(context)
        updateWidget(context)
        scheduleNextUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        stopTicker()
        cancelNextUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        startTicker(context)
        updateWidget(context)
        if (intent.action == ACTION_LIVE_UPDATE || intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            scheduleNextUpdate(context)
        }
    }

    companion object {
        const val ACTION_LIVE_UPDATE = "org.jshobbysoft.memoru.ACTION_LIVE_UPDATE"

        private val handler = Handler(Looper.getMainLooper())
        private var tickerRunnable: Runnable? = null
        private var isTickerRunning = false

        fun startTicker(context: Context) {
            if (!isTickerRunning) {
                isTickerRunning = true
                tickerRunnable = object : Runnable {
                    override fun run() {
                        updateWidget(context.applicationContext)
                        handler.postDelayed(this, 1000L)
                    }
                }
                handler.post(tickerRunnable!!)
            }
        }

        fun stopTicker() {
            tickerRunnable?.let { handler.removeCallbacks(it) }
            tickerRunnable = null
            isTickerRunning = false
        }

        private fun scheduleNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return

            val intent = Intent(context, ExampleAppWidgetProvider::class.java).apply {
                action = ACTION_LIVE_UPDATE
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val triggerAtMillis = System.currentTimeMillis() + 5000L

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExact(AlarmManager.RTC, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC, triggerAtMillis, pendingIntent)
                }
            } catch (_: Exception) {
                alarmManager.set(AlarmManager.RTC, triggerAtMillis, pendingIntent)
            }
        }

        private fun cancelNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return

            val intent = Intent(context, ExampleAppWidgetProvider::class.java).apply {
                action = ACTION_LIVE_UPDATE
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        fun updateWidget(context: Context) {
            val sharedPreferences =
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)

            val memNumbersArray = sharedPreferences?.getString("widget", "0")?.split("^")
            if (memNumbersArray != null && memNumbersArray.size == 12) {

                sharedPreferences.edit().putString("userDateKey", memNumbersArray[0]).apply()
                sharedPreferences.edit().putString("userTimeKey", memNumbersArray[1]).apply()
                sharedPreferences.edit().putString("background_uri_key", memNumbersArray[2]).apply()
                sharedPreferences.edit().putString("textColorKey", memNumbersArray[4]).apply()
                sharedPreferences.edit().putString("positionKey", memNumbersArray[5]).apply()
                sharedPreferences.edit().putString("textViewSizeKey", memNumbersArray[6]).apply()
                sharedPreferences.edit().putString("scaleTypeKey", memNumbersArray[7]).apply()
                sharedPreferences.edit().putString("widgetTextColorKey", memNumbersArray[8]).apply()
                sharedPreferences.edit().putString("textDescKey", memNumbersArray[9]).apply()
                sharedPreferences.edit().putBoolean("widgetUseKey", memNumbersArray[11].toBoolean()).apply()

                val userDateAndTimeFromPickers = memNumbersArray[0] + " " + memNumbersArray[1]
                val dateStringForWidgetUpdate = calculateDateOneLine(userDateAndTimeFromPickers)
                val isFuture = try {
                    val ldtFormat = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss")
                    val then = LocalDateTime.parse(userDateAndTimeFromPickers, ldtFormat)
                    LocalDateTime.now().isBefore(then)
                } catch (_: Exception) {
                    false
                }

                val textForWidget = if (isFuture) {
                    "$dateStringForWidgetUpdate\nuntil $userDateAndTimeFromPickers"
                } else {
                    "$dateStringForWidgetUpdate\nsince $userDateAndTimeFromPickers"
                }

                val views = RemoteViews(context.packageName, R.layout.widget_second)
                views.setTextViewText(R.id.widget_TV, textForWidget)

                when (memNumbersArray[8]) {
                    "red" -> views.setTextColor(R.id.widget_TV, context.getColor(R.color.red))
                    "green" -> views.setTextColor(R.id.widget_TV, context.getColor(R.color.green))
                    "blue" -> views.setTextColor(R.id.widget_TV, context.getColor(R.color.blue))
                    "black" -> views.setTextColor(R.id.widget_TV, context.getColor(R.color.black))
                    "white" -> views.setTextColor(R.id.widget_TV, context.getColor(R.color.white))
                }

                val pendingIntentLaunchActivity: PendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_TV, pendingIntentLaunchActivity)

                val appWidgetManager = AppWidgetManager.getInstance(context)
                val componentName = ComponentName(context, ExampleAppWidgetProvider::class.java)
                appWidgetManager.updateAppWidget(componentName, views)
            }
        }

        private fun calculateDateOneLine(endDate: String?): String {
            return try {
                val ldtFormat = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss")
                val then = LocalDateTime.parse(endDate, ldtFormat)
                val now = LocalDateTime.now()
                val remaining = Duration.between(then, now)

                String.format(
                    Locale.US,
                    "%02d days %02d hours %02d min %02d sec",
                    abs(remaining.seconds / 86400),
                    abs((remaining.seconds % 86400) / 3600),
                    abs((remaining.seconds % 3600) / 60),
                    abs(remaining.seconds % 60)
                )
            } catch (_: Exception) {
                "00 days 00 hours 00 min 00 sec"
            }
        }
    }
}