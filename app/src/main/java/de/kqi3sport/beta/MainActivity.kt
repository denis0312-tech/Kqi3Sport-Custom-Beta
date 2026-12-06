
package de.kqi3sport.beta

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val text = TextView(this)
        text.text = "NIU KQi3 Sport Beta\n\nApp erfolgreich gestartet!"
        text.textSize = 24f
        text.gravity = Gravity.CENTER

        setContentView(text)
    }
}
