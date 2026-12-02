package com.appraiser.studygate

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var permUsageTv: TextView
    private lateinit var permOverlayTv: TextView
    private lateinit var serviceSwitch: Switch
    private lateinit var urlEt: EditText
    private lateinit var countEt: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 60)
        }

        val title = TextView(this).apply {
            text = "📱 감평 공부잠금 설정"
            textSize = 22f
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, 12)
        }
        val sub = TextView(this).apply {
            text = "유튜브·웹툰 등을 켜기 전에 1차 OX 또는 2차 암기카드를 먼저 띄워줍니다. 삼성페이·전화는 방해하지 않습니다."
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, 0, 0, 28)
        }
        root.addView(title)
        root.addView(sub)

        // 1. Permissions Section
        root.addView(sectionHeader("1. 필수 권한 2가지 켜기"))
        permUsageTv = TextView(this).apply { textSize = 13f; setPadding(0, 4, 0, 8) }
        val btnUsage = makeBtn("① 사용 정보 접근 권한 열기", "#2563EB") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        permOverlayTv = TextView(this).apply { textSize = 13f; setPadding(0, 14, 0, 8) }
        val btnOverlay = makeBtn("② 다른 앱 위에 표시 권한 열기", "#2563EB") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        root.addView(permUsageTv)
        root.addView(btnUsage)
        root.addView(permOverlayTv)
        root.addView(btnOverlay)

        // 2. Service Toggle
        root.addView(sectionHeader("2. 공부잠금 감시 켜기 / 끄기"))
        serviceSwitch = Switch(this).apply {
            text = "잠금 감시 서비스 활성화"
            textSize = 15f
            isChecked = Prefs.isServiceOn(this@MainActivity)
            setPadding(0, 8, 0, 16)
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    if (!hasUsagePermission() || !Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(this@MainActivity, "먼저 위 1번의 필수 권한 2가지를 모두 허용해 주세요!", Toast.LENGTH_LONG).show()
                        this.isChecked = false
                        return@setOnCheckedChangeListener
                    }
                    Prefs.setServiceOn(this@MainActivity, true)
                    startMonitorService()
                    Toast.makeText(this@MainActivity, "✅ 감시 시작! 선택한 앱을 열면 퀴즈가 뜹니다.", Toast.LENGTH_SHORT).show()
                } else {
                    Prefs.setServiceOn(this@MainActivity, false)
                    stopService(Intent(this@MainActivity, GateMonitorService::class.java))
                    Toast.makeText(this@MainActivity, "감시가 중지되었습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(serviceSwitch)

        // 3. Target OX Count & Study URL
        root.addView(sectionHeader("3. 1차 OX 목표 문제 수 & 웹 주소"))
        val countLbl = TextView(this).apply { text = "1차 OX 몇 문제 풀면 [나가기] 열기? (2차는 언제든 자유 나가기)"; textSize = 12.5f }
        countEt = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.getTargetCount(this@MainActivity).toString())
        }
        val urlLbl = TextView(this).apply { text = "내 모바일 복습 웹 주소"; textSize = 12.5f; setPadding(0, 12, 0, 0) }
        urlEt = EditText(this).apply {
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText(Prefs.getUrl(this@MainActivity))
        }
        val btnSave = makeBtn("💾 문제 수 · 주소 저장", "#0F172A") {
            val cnt = countEt.text.toString().toIntOrNull() ?: 3
            Prefs.setTargetCount(this, cnt)
            Prefs.setUrl(this, urlEt.text.toString().ifBlank { Prefs.DEFAULT_URL })
            Toast.makeText(this, "저장 완료! (1차 OX 목표: ${Prefs.getTargetCount(this)}문제)", Toast.LENGTH_SHORT).show()
        }
        val btnTest = makeBtn("🚀 퀴즈 화면 미리 테스트하기", "#059669") {
            startActivity(Intent(this, GateActivity::class.java))
        }
        root.addView(countLbl)
        root.addView(countEt)
        root.addView(urlLbl)
        root.addView(urlEt)
        root.addView(btnSave)
        root.addView(btnTest)

        // 4. Select Apps to Guard
        root.addView(sectionHeader("4. 퀴즈 띄울 앱 선택 (체크 시 자동 저장)"))
        val blockedSet = Prefs.getBlockedApps(this)
        val pm = packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launchIntent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != packageName }
            .sortedWith(compareByDescending<Pair<String, String>> { blockedSet.contains(it.first) }.thenBy { it.second })

        for ((pkg, label) in resolved) {
            val cb = CheckBox(this).apply {
                text = "$label  ($pkg)"
                textSize = 13f
                isChecked = blockedSet.contains(pkg)
                setOnCheckedChangeListener { _, checked ->
                    val cur = Prefs.getBlockedApps(this@MainActivity)
                    if (checked) cur.add(pkg) else cur.remove(pkg)
                    Prefs.setBlockedApps(this@MainActivity, cur)
                }
            }
            root.addView(cb)
        }

        scroll.addView(root)
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val okUsage = hasUsagePermission()
        val okOverlay = Settings.canDrawOverlays(this)
        permUsageTv.text = if (okUsage) "✅ ① 사용 정보 접근 권한: 허용됨" else "⚠️ ① 사용 정보 접근 권한: 미허용 (아래 버튼 눌러 허용)"
        permUsageTv.setTextColor(if (okUsage) Color.parseColor("#047857") else Color.parseColor("#B45309"))
        permOverlayTv.text = if (okOverlay) "✅ ② 다른 앱 위에 표시 권한: 허용됨" else "⚠️ ② 다른 앱 위에 표시 권한: 미허용 (아래 버튼 눌러 허용)"
        permOverlayTv.setTextColor(if (okOverlay) Color.parseColor("#047857") else Color.parseColor("#B45309"))
    }

    private fun hasUsagePermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startMonitorService() {
        val i = Intent(this, GateMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i)
        else startService(i)
    }

    private fun sectionHeader(t: String): TextView = TextView(this).apply {
        text = t
        textSize = 15.5f
        setTextColor(Color.parseColor("#1E293B"))
        setPadding(0, 32, 0, 10)
    }

    private fun makeBtn(label: String, colorHex: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.parseColor(colorHex))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 8; bottomMargin = 8 }
        setOnClickListener { onClick() }
    }
}
