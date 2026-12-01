package fr.poker.banque

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * Trois écrans : menu, hôte (page /host dans une WebView), rejoindre (WebView + adresse).
 * La partie et le serveur vivent dans [Table] ; l'Activity gère elle-même la rotation
 * (configChanges dans le manifeste), donc tourner l'écran ne coupe rien.
 */
class MainActivity : AppCompatActivity() {

    private enum class Screen { MENU, HOST, JOIN }

    private var screen = Screen.MENU
    private var web: WebView? = null

    private val felt = 0xFF0E3B2A.toInt()
    private val gold = 0xFFF5C542.toInt()
    private val light = 0xFFF4F4F0.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // le serveur ne doit pas s'endormir
        window.statusBarColor = felt
        window.navigationBarColor = felt
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (screen == Screen.MENU) finish() else showMenu()
            }
        })
        showMenu()
    }

    // ---------- Menu ----------
    private fun showMenu() {
        screen = Screen.MENU
        web?.destroy()
        web = null
        val running = Table.isRunning()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(36), dp(28), dp(36))
        }
        col.addView(label("♠", 72f, gold, bold = true))
        col.addView(label("Poker Banque", 30f, light, bold = true))
        col.addView(label("La banque de ta soirée poker.\nPlus de jetons à compter.", 15f, 0xBBFFFFFF.toInt()).apply {
            setPadding(0, dp(6), 0, dp(20))
        })

        if (running) {
            col.addView(pill("Revenir à ma table (hôte)", true) { showHost() })
            col.addView(pill("Arrêter le serveur", false) { Table.stop(); showMenu() })
        } else {
            col.addView(pill("Je suis l'hôte (ce téléphone = serveur)", true) { showHost() })
        }
        col.addView(pill("Rejoindre une table", false) { showJoin() })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(felt)
            isFillViewport = true
            addView(col)
        })
    }

    // ---------- Hôte ----------
    @SuppressLint("SetJavaScriptEnabled")
    private fun showHost() {
        val err = Table.start(this)
        if (err != null) {
            Toast.makeText(this, "Serveur impossible : $err", Toast.LENGTH_LONG).show()
            return
        }
        screen = Screen.HOST
        web?.destroy()
        val w = newWebView()
        w.addJavascriptInterface(Bridge(), "Android")
        w.loadUrl("http://127.0.0.1:${Table.PORT}/host")
        web = w
        setContentView(w)
    }

    // ---------- Rejoindre ----------
    private fun showJoin() {
        screen = Screen.JOIN
        web?.destroy()
        val prefs = getSharedPreferences("poker", Context.MODE_PRIVATE)

        val w = newWebView()
        web = w

        val back = smallButton("←") { showMenu() }
        val address = EditText(this).apply {
            hint = "ex. 192.168.1.20"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(light)
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setText(prefs.getString("last", "") ?: "")
        }
        fun openAddress() {
            val raw = address.text.toString().trim()
            if (raw.isEmpty()) return
            val noScheme = raw.removePrefix("http://").removePrefix("https://")
            val host = noScheme.substringBefore("/")
            val path = noScheme.substring(host.length)
            val url = "http://" + (if (host.contains(":")) host else "$host:${Table.PORT}") + path
            prefs.edit().putString("last", raw).apply()
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(address.windowToken, 0)
            w.loadUrl(url)
        }
        address.setOnEditorActionListener { _, _, _ -> openAddress(); true }
        val go = smallButton("OK") { openAddress() }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            addView(back)
            addView(address, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(go)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(felt)
            addView(bar)
            addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
        if (address.text.isNotEmpty()) openAddress()
    }

    // ---------- WebView ----------
    @SuppressLint("SetJavaScriptEnabled")
    private fun newWebView(): WebView = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        setBackgroundColor(felt)
        webViewClient = object : WebViewClient() {
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    view?.loadDataWithBaseURL(
                        null,
                        "<body style='background:#0e3b2a;color:#fff;font-family:sans-serif;text-align:center;padding:48px 24px'>" +
                            "<h2>Table introuvable</h2>" +
                            "<p>Vérifie le lien et que tu es sur le même Wi-Fi (ou sur le point d'accès de l'hôte).</p></body>",
                        "text/html", "utf-8", null
                    )
                }
            }
        }
    }

    /** Fonctions appelables depuis la page hôte. */
    inner class Bridge {
        @JavascriptInterface
        fun share(text: String) {
            runOnUiThread {
                startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }, "Partager le lien"
                    )
                )
            }
        }

        @JavascriptInterface
        fun copy(text: String) {
            runOnUiThread {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("lien", text))
                Toast.makeText(this@MainActivity, "Lien copié", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        web?.destroy()
        if (isFinishing) Table.stop()
        super.onDestroy()
    }

    // ---------- Helpers d'interface ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun pill(s: String, filled: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = s
        isAllCaps = false
        textSize = 16f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (filled) 0xFF222222.toInt() else gold)
        background = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            if (filled) setColor(gold) else { setColor(Color.TRANSPARENT); setStroke(dp(2), gold) }
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply {
            topMargin = dp(14)
        }
        setOnClickListener { onClick() }
    }

    private fun smallButton(s: String, onClick: () -> Unit) = Button(this).apply {
        text = s
        isAllCaps = false
        setTextColor(gold)
        setBackgroundColor(Color.TRANSPARENT)
        setOnClickListener { onClick() }
    }
}
