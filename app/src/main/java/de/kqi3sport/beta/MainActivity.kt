
package de.kqi3sport.beta

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val bg = Color.rgb(12, 17, 27)
    private val panel = Color.rgb(27, 36, 51)
    private val white = Color.WHITE
    private val muted = Color.rgb(160, 174, 192)
    private val blue = Color.rgb(52, 140, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(), 20.dp(), 20.dp(), 28.dp())
            setBackgroundColor(bg)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        root.addView(label("NIU", 15, blue, true))
        root.addView(label("KQi3 SPORT", 28, white, true))
        root.addView(label("CUSTOM CONTROL CENTER  •  BETA", 11, muted))

        root.addView(space(24))
        root.addView(card {
            addView(label("ROLLER-STATUS", 12, muted, true))
            addView(space(10))
            addView(label("●  Nicht verbunden", 17, Color.rgb(255, 190, 75), true))
            addView(label("Verbinde deinen Roller später über Bluetooth.", 13, muted))
        })

        root.addView(space(18))
        root.addView(label("FAHRDATEN", 13, muted, true))
        root.addView(space(8))

        val data = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        data.addView(metric("—", "km/h", "Geschwindigkeit"), weight())
        data.addView(metric("—", "%", "Akku"), weight())
        root.addView(data)

        root.addView(space(12))
        root.addView(metricWide("— °C", "Motortemperatur"))

        root.addView(space(24))
        root.addView(label("FAHREINSTELLUNGEN", 13, muted, true))
        root.addView(space(8))

        root.addView(setting(
            "Beschleunigung",
            "Unterstützte NIU-Einstellung wird geprüft",
            "⚡"
        ))
        root.addView(space(8))
        root.addView(setting(
            "Fahrmodus",
            "Verfügbare Modi werden geprüft",
            "🚀"
        ))
        root.addView(space(8))
        root.addView(setting(
            "Rekuperation",
            "Unterstützung wird geprüft",
            "↘"
        ))

        root.addView(space(24))
        root.addView(label("VERBINDUNG", 13, muted, true))
        root.addView(space(8))
        root.addView(card {
            addView(label("Bluetooth", 17, white, true))
            addView(label("Noch keine Verbindung zum NIU KQi3 Sport.", 13, muted))
        })

        root.addView(space(20))
        root.addView(label(
            "KQi3 Sport Custom Beta · Version 0.2",
            11, muted
        ))
        root.addView(label(
            "Anzeigen sind noch nicht mit echten Roller-Daten verbunden.",
            11, muted
        ))

        setContentView(scroll)
    }

    private fun label(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun space(height: Int) = TextView(this).apply {
        this.height = height.dp()
    }

    private fun card(content: LinearLayout.() -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(), 16.dp(), 16.dp(), 16.dp())
            background = rounded(panel, 18)
            content()
        }
    }

    private fun metric(value: String, unit: String, name: String) =
        card {
            addView(label(value, 30, white, true))
            addView(label(unit, 13, blue, true))
            addView(space(6))
            addView(label(name, 12, muted))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ).apply {
                marginEnd = 6.dp()
                marginStart = 6.dp()
            }
        }

    private fun metricWide(value: String, name: String) =
        card {
            addView(label(value, 23, white, true))
            addView(label(name, 12, muted))
        }

    private fun setting(title: String, description: String, symbol: String) =
        card {
            addView(label("$symbol  $title", 17, white, true))
            addView(space(5))
            addView(label(description, 12, muted))
        }

    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.dp().toFloat()
        }

    private fun weight() =
        LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        )

    private fun Int.dp(): Int =
        (this * resources.displayMetrics.density).toInt()
}
