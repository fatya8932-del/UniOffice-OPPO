package com.unioffice.oppopad

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var btnTextMode: Button
    private lateinit var btnPenMode: Button
    private lateinit var statusText: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // โครงสร้างหลักแนวตั้ง
        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#2B579A"))
            fitsSystemWindows = true // ป้องกันแถบสถานะด้านบนบังปุ่ม!
        }

        // แถบควบคุม Native Android ด้านบนสุด (กดติด 100% ไม่พึ่ง HTML)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 16, 24, 16)
            setBackgroundColor(Color.parseColor("#2B579A"))
        }

        statusText = TextView(this).apply {
            text = "⌨️ โหมด: พิมพ์ข้อความ"
            setTextColor(Color.WHITE)
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnTextMode = Button(this).apply {
            text = "⌨️ พิมพ์"
            textSize = 15f
            setBackgroundColor(Color.parseColor("#FFC000")) // สีเหลืองเริ่มต้น
            setTextColor(Color.BLACK)
        }

        btnPenMode = Button(this).apply {
            text = "🖊️ ปากกา"
            textSize = 15f
            setBackgroundColor(Color.parseColor("#1E3F72"))
            setTextColor(Color.WHITE)
        }

        // ใส่ระยะห่างระหว่าง 2 ปุ่ม
        val btnParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(12, 0, 0, 0) }

        topBar.addView(statusText)
        topBar.addView(btnTextMode, btnParams)
        topBar.addView(btnPenMode, btnParams)

        // สร้าง WebView ด้านล่างแถบปุ่ม
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        // ตั้งค่าการกดปุ่ม Native สลับโหมดทันที!
        btnTextMode.setOnClickListener {
            btnTextMode.setBackgroundColor(Color.parseColor("#FFC000"))
            btnTextMode.setTextColor(Color.BLACK)
            btnPenMode.setBackgroundColor(Color.parseColor("#1E3F72"))
            btnPenMode.setTextColor(Color.WHITE)
            statusText.text = "⌨️ โหมด: พิมพ์ข้อความ"
            webView.evaluateJavascript("switchMode('TEXT');", null)
        }

        btnPenMode.setOnClickListener {
            btnPenMode.setBackgroundColor(Color.parseColor("#FFC000"))
            btnPenMode.setTextColor(Color.BLACK)
            btnTextMode.setBackgroundColor(Color.parseColor("#1E3F72"))
            btnTextMode.setTextColor(Color.WHITE)
            statusText.text = "🖊️ โหมด: ปากกา (พร้อมเขียน)"
            webView.evaluateJavascript("switchMode('PEN');", null)
        }

        rootLayout.addView(topBar)
        rootLayout.addView(webView)
        setContentView(rootLayout)

        webView.loadUrl("file:///android_asset/office_editor.html")
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun printDocument() {
            runOnUiThread {
                val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("UniOffice_Document")
                printManager.print("UniOffice Print", printAdapter, PrintAttributes.Builder().build())
            }
        }
    }
}
