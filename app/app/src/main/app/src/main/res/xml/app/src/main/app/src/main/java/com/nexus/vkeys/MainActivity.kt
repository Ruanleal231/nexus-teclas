package com.nexus.vkeys

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.parseColor("#16161A"))
        }
        root.addView(TextView(this).apply {
            text = "1. abra acessibilidade\n2. ative Nexus Teclas\n3. as teclas aparecem sozinhas\n\n" +
                "+ cria tecla | − remove a última | editar/jogar alterna o modo\n" +
                "bolinha vermelha = onde o toque acontece"
            setTextColor(Color.WHITE)
            textSize = 15f
        })
        root.addView(Button(this).apply {
            text = "abrir acessibilidade"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        setContentView(root)
    }
}
