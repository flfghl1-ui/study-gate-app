package com.appraiser.studygate

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class GateActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TARGET_PKG = "extra_target_pkg"
    }

    private lateinit var webView: WebView
    private lateinit var statusTv: TextView
    private lateinit var exitBtn: Button

    private var targetPkg: String? = null
    private var targetOxCount: Int = 3
    private var solvedOxCount: Int = 0
    private var isCard2Mode: Boolean = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GateMonitorService.isGateShowing = true

        targetPkg = intent.getStringExtra(EXTRA_TARGET_PKG)
        targetOxCount = Prefs.getTargetCount(this)
        solvedOxCount = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#F8FAFC"))
        }

        // Top Control Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 20)
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val btnOx = makeBarBtn("1차 OX", "#2563EB") {
            loadBasePage("ox.html")
        }
        val btnCard2 = makeBarBtn("2차 카드", "#059669") {
            loadBasePage("card2.html")
        }

        statusTv = TextView(this).apply {
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 12f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 12
                marginEnd = 12
            }
        }

        exitBtn = Button(this).apply {
            textSize = 12f
            isAllCaps = false
            setPadding(24, 10, 24, 10)
            setOnClickListener { tryExit() }
        }

        topBar.addView(btnOx)
        topBar.addView(btnCard2)
        topBar.addView(statusTv)
        topBar.addView(exitBtn)

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    isCard2Mode = (url ?: "").contains("card2.html", ignoreCase = true)
                    updateBarState()
                }
            }
            addJavascriptInterface(StudyBridge(), "AndroidStudyGate")
        }

        root.addView(topBar)
        root.addView(webView)
        setContentView(root)

        // Block hardware Back button until unlocked (or in 2차 mode)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (canExit()) {
                    exitAndReturn()
                } else {
                    val rem = (targetOxCount - solvedOxCount).coerceAtLeast(1)
                    Toast.makeText(
                        this@GateActivity,
                        "1차 OX ${rem}문제 더 풀거나 [2차 카드]로 전환해 주세요!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })

        updateBarState()
        val baseUrl = Prefs.getUrl(this)
        webView.loadUrl(baseUrl)
    }

    private fun loadBasePage(page: String) {
        var base = Prefs.getUrl(this).trim()
        if (!base.endsWith("/")) {
            val lastSlash = base.lastIndexOf('/')
            base = if (lastSlash > 8) base.substring(0, lastSlash + 1) else "$base/"
        }
        webView.loadUrl(base + page)
    }

    private fun makeBarBtn(label: String, hexColor: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11.5f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setPadding(22, 8, 22, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(hexColor))
                cornerRadius = 18f
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 10
            }
            setOnClickListener { onClick() }
        }
    }

    private fun canExit(): Boolean {
        return isCard2Mode || solvedOxCount >= targetOxCount
    }

    private fun updateBarState() {
        runOnUiThread {
            if (isCard2Mode) {
                statusTv.text = "2차 자유학습"
                exitBtn.text = "🚪 나가기"
                exitBtn.isEnabled = true
                exitBtn.setTextColor(Color.WHITE)
                exitBtn.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#10B981"))
                    cornerRadius = 20f
                }
            } else if (solvedOxCount >= targetOxCount) {
                statusTv.text = "✅ $solvedOxCount / $targetOxCount 완료!"
                exitBtn.text = "🚪 나가기"
                exitBtn.isEnabled = true
                exitBtn.setTextColor(Color.WHITE)
                exitBtn.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#10B981"))
                    cornerRadius = 20f
                }
            } else {
                statusTv.text = "OX $solvedOxCount / $targetOxCount"
                exitBtn.text = "🔒 ${targetOxCount - solvedOxCount}문제 남음"
                exitBtn.isEnabled = true
                exitBtn.setTextColor(Color.parseColor("#CBD5E1"))
                exitBtn.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#334155"))
                    cornerRadius = 20f
                }
            }
        }
    }

    private fun tryExit() {
        if (canExit()) {
            exitAndReturn()
        } else {
            val rem = (targetOxCount - solvedOxCount).coerceAtLeast(1)
            Toast.makeText(
                this,
                "1차 OX ${rem}문제를 더 풀면 나가기가 열립니다! (2차 카드는 바로 나가기 가능)",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun exitAndReturn() {
        GateMonitorService.unlockPackage(targetPkg)
        finish()
    }

    override fun onDestroy() {
        if (isFinishing) {
            GateMonitorService.isGateShowing = false
        }
        super.onDestroy()
    }

    inner class StudyBridge {
        @JavascriptInterface
        fun onOxAnswered(isCorrect: Boolean) {
            solvedOxCount++
            updateBarState()
            if (solvedOxCount == targetOxCount) {
                runOnUiThread {
                    Toast.makeText(
                        this@GateActivity,
                        "🎉 목표 ${targetOxCount}문제 달성! 오른쪽 위 [🚪 나가기]를 누르면 원래 앱으로 돌아갑니다.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
}
