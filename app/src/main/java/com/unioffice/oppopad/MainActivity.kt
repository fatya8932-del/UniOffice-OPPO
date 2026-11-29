package com.unioffice.oppopad

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse

import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var btnTextMode: Button
    private lateinit var btnPenMode: Button
    private lateinit var statusText: TextView
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#2B579A"))
            fitsSystemWindows = true
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 10, 18, 10)
            setBackgroundColor(Color.parseColor("#2B579A"))
        }

        statusText = TextView(this).apply {
            text = "⌨️ โหมดพิมพ์ (OPPO Pad 5)"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnTextMode = Button(this).apply {
            text = "⌨️ พิมพ์"
            textSize = 13f
            setBackgroundColor(Color.parseColor("#FFC000"))
            setTextColor(Color.BLACK)
        }

        btnPenMode = Button(this).apply {
            text = "🖊️ ปากกา"
            textSize = 13f
            setBackgroundColor(Color.parseColor("#1E3F72"))
            setTextColor(Color.WHITE)
        }

        val btnParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(8, 0, 0, 0) }

        topBar.addView(statusText)
        topBar.addView(btnTextMode, btnParams)
        topBar.addView(btnPenMode, btnParams)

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
        settings.allowContentAccess = true
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = true
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = true
        settings.cacheMode = WebSettings.LOAD_NO_CACHE
        webView.clearCache(true)

               webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url ?: return super.shouldInterceptRequest(view, request)
                if (url.host == "unioffice.local") {
                    val path = url.path?.removePrefix("/") ?: return null
                    return try {
                        val inputStream = assets.open(path)
                        val mimeType = when {
                            path.endsWith(".html", true) -> "text/html"
                            path.endsWith(".css", true) -> "text/css"
                            path.endsWith(".js", true) -> "application/javascript"
                            path.endsWith(".ttf", true) -> "font/ttf"
                            path.endsWith(".otf", true) -> "font/otf"
                            else -> "application/octet-stream"
                        }
                        val headers = mapOf("Access-Control-Allow-Origin" to "*")
                        WebResourceResponse(mimeType, "UTF-8", 200, "OK", headers, inputStream)
                    } catch (e: Exception) {
                        super.shouldInterceptRequest(view, request)
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(Intent.createChooser(intent, "เลือกไฟล์เอกสาร PDF / รูปภาพ"), 1001)
                return true
            }
        }
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        btnTextMode.setOnClickListener {
            btnTextMode.setBackgroundColor(Color.parseColor("#FFC000"))
            btnTextMode.setTextColor(Color.BLACK)
            btnPenMode.setBackgroundColor(Color.parseColor("#1E3F72"))
            btnPenMode.setTextColor(Color.WHITE)
            statusText.text = "⌨️ โหมดพิมพ์ (OPPO Pad 5)"
            webView.evaluateJavascript("switchMode('TEXT');", null)
        }

        btnPenMode.setOnClickListener {
            btnPenMode.setBackgroundColor(Color.parseColor("#FFC000"))
            btnPenMode.setTextColor(Color.BLACK)
            btnTextMode.setBackgroundColor(Color.parseColor("#1E3F72"))
            btnTextMode.setTextColor(Color.WHITE)
            statusText.text = "🖊️ โหมดปากกา (กันมือลั่น)"
            webView.evaluateJavascript("switchMode('PEN');", null)
        }

        rootLayout.addView(topBar)
        rootLayout.addView(webView)
        setContentView(rootLayout)

                webView.loadUrl("https://unioffice.local/office_editor.html")

    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001) {
            val result = if (resultCode == Activity.RESULT_OK && data?.data != null) {
                arrayOf(data.data!!)
            } else {
                null
            }
            fileUploadCallback?.onReceiveValue(result)
            fileUploadCallback = null
        }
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

        @JavascriptInterface
        fun saveCustomFile(content: String, extension: String, isBase64: Boolean) {
            runOnUiThread {
                try {
                    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val fileName = "UniOffice_$timeStamp.$extension"
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, fileName)
                    if (isBase64) {
                        val bytes = Base64.decode(content, Base64.DEFAULT)
                        file.writeBytes(bytes)
                    } else {
                        file.writeText(content, Charsets.UTF_8)
                    }
                    Toast.makeText(this@MainActivity, "✅ บันทึกไฟล์ที่ Documents/$fileName", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    try {
                        val fallbackDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
                        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        val fileName = "UniOffice_$timeStamp.$extension"
                        val file = File(fallbackDir, fileName)
                        file.writeText(content, Charsets.UTF_8)
                        Toast.makeText(this@MainActivity, "✅ บันทึกไฟล์สำเร็จ: $fileName", Toast.LENGTH_LONG).show()
                    } catch (ex: Exception) {
                        Toast.makeText(this@MainActivity, "❌ บันทึกไม่สำเร็จ: ${ex.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
