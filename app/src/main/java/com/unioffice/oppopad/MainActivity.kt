package com.unioffice.oppopad

import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.*
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.print.PrintHelper
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private var penColorIndex = 0
    private val penColors = listOf(Color.BLUE, Color.RED, Color.BLACK, Color.parseColor("#107C41"), Color.parseColor("#EAB308"))
    private val penColorNames = listOf("น้ำเงิน", "แดง", "ดำ", "เขียว", "เหลือง")

    private var penSizeIndex = 1
    private val penSizes = listOf(3f, 6f, 12f)
    private val penSizeNames = listOf("เล็ก", "กลาง", "ใหญ่")

    private var paperColorIndex = 0
    private val paperColors = listOf(Color.WHITE, Color.parseColor("#FEF9C3"), Color.parseColor("#ECFDF5"), Color.parseColor("#EFF6FF"))

    private var fontIndex = 0
    private val fontNames = arrayOf(
        "TH Sarabun (สารบรรณ)",
        "Prompt (พร้อม)",
        "Kanit (คณิต)",
        "Anuphan (อนุพันธ์)",
        "Bai Jamjuree (ใบจามจุรี)",
        "Chakra Petch (จักรเพชร)",
        "Charmonman (ชามนต์)",
        "IBM Plex Sans Thai",
        "Just Another Hand",
        "Mali (มะลิ - ลายมือ)",
        "Mitr (มิตร)",
        "Noto Sans Thai",
        "Noto Serif Thai",
        "Playwrite USA Guides",
        "Sriracha (ศรีราชา)",
        "มาตรฐานระบบ (Default)"
    )
    private lateinit var loadedFonts: List<Typeface>

    private var alignIndex = 0
    private var numberCounter = 1
    private var currentFontSize = 18f

    private val excelCells = mutableListOf<EditText>()
    private var activeExcelCell: EditText? = null
    private var isSyncingFormula = false

    private val pptSlides = mutableListOf("")
    private var currentSlideIndex = 0
    private var currentAppMode = "WORD"
    private var themeColorHex = "#185ABD"

    private lateinit var docContentContainer: LinearLayout

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val imageView = ImageView(this).apply {
                setImageURI(it)
                adjustViewBounds = true
                maxHeight = 650
                setPadding(0, 16, 0, 16)
            }
            docContentContainer.addView(imageView)
            Toast.makeText(this, "แทรกรูปภาพเรียบร้อย!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeLoadFont(fontResId: Int): Typeface {
        return try {
            ResourcesCompat.getFont(this, fontResId) ?: Typeface.SANS_SERIF
        } catch (e: Exception) {
            Typeface.SANS_SERIF
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        loadedFonts = listOf(
            safeLoadFont(R.font.sarabun),
            safeLoadFont(R.font.prompt),
            safeLoadFont(R.font.kanit),
            safeLoadFont(R.font.anuphan),
            safeLoadFont(R.font.baijamjuree),
            safeLoadFont(R.font.chakrapetch),
            safeLoadFont(R.font.charmonman),
            safeLoadFont(R.font.ibmplexsansthai),
            safeLoadFont(R.font.justanotherhand),
            safeLoadFont(R.font.mali),
            safeLoadFont(R.font.mitr),
            safeLoadFont(R.font.notosansthai),
            safeLoadFont(R.font.notoserifthai),
            safeLoadFont(R.font.playwriteausaguides),
            safeLoadFont(R.font.sriracha),
            Typeface.SANS_SERIF
        )

        val layoutHomeHub = findViewById<LinearLayout>(R.id.layoutHomeHub)
        val layoutEditorWorkspace = findViewById<LinearLayout>(R.id.layoutEditorWorkspace)
        val ribbonTopScroll = findViewById<HorizontalScrollView>(R.id.ribbonTopScroll)
        val ribbonSubBar = findViewById<HorizontalScrollView>(R.id.ribbonSubBar)
        val tvAppTitle = findViewById<TextView>(R.id.tvAppTitle)

        val btnOpenWord = findViewById<Button>(R.id.btnOpenWord)
        val btnOpenExcel = findViewById<Button>(R.id.btnOpenExcel)
        val btnOpenPpt = findViewById<Button>(R.id.btnOpenPpt)
        val btnBackHome = findViewById<Button>(R.id.btnBackHome)
        val btnQuickSave = findViewById<Button>(R.id.btnQuickSave)
        val btnQuickPrint = findViewById<Button>(R.id.btnQuickPrint)

        val tabHome = findViewById<Button>(R.id.tabHome)
        val tabInsert = findViewById<Button>(R.id.tabInsert)
        val tabDraw = findViewById<Button>(R.id.tabDraw)
        val tabLayout = findViewById<Button>(R.id.tabLayout)
        val tabView = findViewById<Button>(R.id.tabView)

        val groupHomeTools = findViewById<LinearLayout>(R.id.groupHomeTools)
        val groupInsertTools = findViewById<LinearLayout>(R.id.groupInsertTools)
        val groupDrawTools = findViewById<LinearLayout>(R.id.groupDrawTools)
        val groupLayoutTools = findViewById<LinearLayout>(R.id.groupLayoutTools)
        val groupViewTools = findViewById<LinearLayout>(R.id.groupViewTools)

        val btnFontFamily = findViewById<Button>(R.id.btnFontFamily)
        val btnFontSize = findViewById<Button>(R.id.btnFontSize)
        val btnBold = findViewById<Button>(R.id.btnBold)
        val btnItalic = findViewById<Button>(R.id.btnItalic)
        val btnUnderline = findViewById<Button>(R.id.btnUnderline)
        val btnStrike = findViewById<Button>(R.id.btnStrike)
        val btnClearFormat = findViewById<Button>(R.id.btnClearFormat)
        val btnTextColor = findViewById<Button>(R.id.btnTextColor)
        val btnTextHighlight = findViewById<Button>(R.id.btnTextHighlight)
        val btnBulletList = findViewById<Button>(R.id.btnBulletList)
        val btnNumberList = findViewById<Button>(R.id.btnNumberList)
        val btnIndent = findViewById<Button>(R.id.btnIndent)
        val btnAlignCycle = findViewById<Button>(R.id.btnAlignCycle)

        val btnInsertRealTable = findViewById<Button>(R.id.btnInsertRealTable)
        val btnInsertImage = findViewById<Button>(R.id.btnInsertImage)
        val btnInsertCallout = findViewById<Button>(R.id.btnInsertCallout)
        val btnInsertDate = findViewById<Button>(R.id.btnInsertDate)
        val btnInsertSymbol = findViewById<Button>(R.id.btnInsertSymbol)
        val btnInsertDivider = findViewById<Button>(R.id.btnInsertDivider)
        val btnPptAddSlide = findViewById<Button>(R.id.btnPptAddSlide)

        val btnModeType = findViewById<Button>(R.id.btnModeType)
        val btnPenTool = findViewById<Button>(R.id.btnPenTool)
        val btnHighlightTool = findViewById<Button>(R.id.btnHighlightTool)
        val btnEraserTool = findViewById<Button>(R.id.btnEraserTool)
        val btnPenColor = findViewById<Button>(R.id.btnPenColor)
        val btnPenSize = findViewById<Button>(R.id.btnPenSize)
        val btnUndoDraw = findViewById<Button>(R.id.btnUndoDraw)
        val btnClearDraw = findViewById<Button>(R.id.btnClearDraw)

        val btnPageMargin = findViewById<Button>(R.id.btnPageMargin)
        val btnLineSpacing = findViewById<Button>(R.id.btnLineSpacing)
        val btnPaperColor = findViewById<Button>(R.id.btnPaperColor)

        val btnWordCount = findViewById<Button>(R.id.btnWordCount)
        val btnToggleRuler = findViewById<Button>(R.id.btnToggleRuler)
        val btnStartSlideshow = findViewById<Button>(R.id.btnStartSlideshow)
        val btnExitSlideshow = findViewById<Button>(R.id.btnExitSlideshow)
        val btnExportPdf = findViewById<Button>(R.id.btnExportPdf)

        val excelFormulaBar = findViewById<LinearLayout>(R.id.excelFormulaBar)
        val tvSelectedCell = findViewById<TextView>(R.id.tvSelectedCell)
        val etFormulaInput = findViewById<EditText>(R.id.etFormulaInput)
        val btnCalcSum = findViewById<Button>(R.id.btnCalcSum)
        val btnCalcAvg = findViewById<Button>(R.id.btnCalcAvg)
        val btnCalcMax = findViewById<Button>(R.id.btnCalcMax)

        val tvWordRuler = findViewById<TextView>(R.id.tvWordRuler)
        val pptSlideSidebar = findViewById<ScrollView>(R.id.pptSlideSidebar)
        val pptSlideListContainer = findViewById<LinearLayout>(R.id.pptSlideListContainer)

        val scrollDocument = findViewById<ScrollView>(R.id.scrollDocument)
        docContentContainer = findViewById(R.id.docContentContainer)
        val etDocument = findViewById<EditText>(R.id.etDocument)
        val scrollExcel = findViewById<ScrollView>(R.id.scrollExcel)
        val tableExcel = findViewById<TableLayout>(R.id.tableExcel)
        val stylusCanvas = findViewById<StylusCanvasView>(R.id.stylusCanvas)
        val documentContainer = findViewById<FrameLayout>(R.id.documentContainer)

        etDocument.typeface = loadedFonts.first()
        btnFontFamily.text = "ฟอนต์: TH Sarabun ▼"
        stylusCanvas.isDrawingEnabled = false

        fun applySpanToSelection(spanFactory: () -> Any) {
            val start = etDocument.selectionStart
            val end = etDocument.selectionEnd
            if (start >= 0 && end > start) {
                etDocument.text.setSpan(spanFactory(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                Toast.makeText(this, "กรุณาลากคลุมดำข้อความก่อนครับ", Toast.LENGTH_SHORT).show()
            }
        }
        fun selectRibbonTab(tabIndex: Int) {
            groupHomeTools.visibility = if (tabIndex == 0) View.VISIBLE else View.GONE
            groupInsertTools.visibility = if (tabIndex == 1) View.VISIBLE else View.GONE
            groupDrawTools.visibility = if (tabIndex == 2) View.VISIBLE else View.GONE
            groupLayoutTools.visibility = if (tabIndex == 3) View.VISIBLE else View.GONE
            groupViewTools.visibility = if (tabIndex == 4) View.VISIBLE else View.GONE

            val tabs = listOf(tabHome, tabInsert, tabDraw, tabLayout, tabView)
            val themeColor = Color.parseColor(themeColorHex)
            for (i in tabs.indices) {
                if (i == tabIndex) {
                    tabs.get(i).setBackgroundColor(Color.parseColor("#F3F4F6"))
                    tabs.get(i).setTextColor(themeColor)
                } else {
                    tabs.get(i).setBackgroundColor(Color.argb(60, 255, 255, 255))
                    tabs.get(i).setTextColor(Color.WHITE)
                }
            }
        }

        tabHome.setOnClickListener { selectRibbonTab(0) }
        tabInsert.setOnClickListener { selectRibbonTab(1) }
        tabDraw.setOnClickListener { selectRibbonTab(2) }
        tabLayout.setOnClickListener { selectRibbonTab(3) }
        tabView.setOnClickListener { selectRibbonTab(4) }

        fun refreshPptSidebar() {
            pptSlideListContainer.removeAllViews()
            for (i in pptSlides.indices) {
                val slideBtn = Button(this).apply {
                    text = "สไลด์ ${i + 1}\n${pptSlides.get(i).take(12)}"
                    textSize = 12f
                    setPadding(8, 16, 8, 16)
                    setBackgroundColor(if (i == currentSlideIndex) Color.parseColor("#FED7AA") else Color.WHITE)
                    setTextColor(Color.BLACK)
                    setOnClickListener {
                        pptSlides.set(currentSlideIndex, etDocument.text.toString())
                        currentSlideIndex = i
                        etDocument.setText(pptSlides.get(currentSlideIndex))
                        refreshPptSidebar()
                    }
                }
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                params.setMargins(0, 0, 0, 10)
                pptSlideListContainer.addView(slideBtn, params)
            }
        }

        buildExcelGrid(tableExcel, tvSelectedCell, etFormulaInput)

        etFormulaInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!isSyncingFormula && activeExcelCell != null) {
                    isSyncingFormula = true
                    activeExcelCell?.setText(s?.toString() ?: "")
                    isSyncingFormula = false
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        fun openWorkspace(mode: String) {
            currentAppMode = mode
            layoutHomeHub.visibility = View.GONE
            layoutEditorWorkspace.visibility = View.VISIBLE
            stylusCanvas.clearCanvas()

            val prefs = getSharedPreferences("UniOfficeSaved", Context.MODE_PRIVATE)
            when (mode) {
                "WORD" -> {
                    themeColorHex = "#185ABD"
                    tvAppTitle.text = "Word"
                    ribbonTopScroll.setBackgroundColor(Color.parseColor(themeColorHex))
                    btnBackHome.setTextColor(Color.parseColor(themeColorHex))
                    scrollDocument.visibility = View.VISIBLE
                    scrollExcel.visibility = View.GONE
                    excelFormulaBar.visibility = View.GONE
                    tvWordRuler.visibility = View.VISIBLE
                    pptSlideSidebar.visibility = View.GONE
                    btnPptAddSlide.visibility = View.GONE
                    btnStartSlideshow.visibility = View.GONE
                    etDocument.setText(prefs.getString("SAVED_WORD", ""))
                }
                "EXCEL" -> {
                    themeColorHex = "#107C41"
                    tvAppTitle.text = "Excel"
                    ribbonTopScroll.setBackgroundColor(Color.parseColor(themeColorHex))
                    btnBackHome.setTextColor(Color.parseColor(themeColorHex))
                    scrollDocument.visibility = View.GONE
                    scrollExcel.visibility = View.VISIBLE
                    excelFormulaBar.visibility = View.VISIBLE
                    tvWordRuler.visibility = View.GONE
                    pptSlideSidebar.visibility = View.GONE
                    btnPptAddSlide.visibility = View.GONE
                    btnStartSlideshow.visibility = View.GONE
                }
                "PPT" -> {
                    themeColorHex = "#C43E1C"
                    tvAppTitle.text = "PowerPoint"
                    ribbonTopScroll.setBackgroundColor(Color.parseColor(themeColorHex))
                    btnBackHome.setTextColor(Color.parseColor(themeColorHex))
                    scrollDocument.visibility = View.VISIBLE
                    scrollExcel.visibility = View.GONE
                    excelFormulaBar.visibility = View.GONE
                    tvWordRuler.visibility = View.GONE
                    pptSlideSidebar.visibility = View.VISIBLE
                    btnPptAddSlide.visibility = View.VISIBLE
                    btnStartSlideshow.visibility = View.VISIBLE
                    currentSlideIndex = 0
                    pptSlides.set(0, prefs.getString("SAVED_PPT", "") ?: "")
                    etDocument.setText(pptSlides.first())
                    refreshPptSidebar()
                }
            }
            selectRibbonTab(0)
        }

        btnOpenWord.setOnClickListener { openWorkspace("WORD") }
        btnOpenExcel.setOnClickListener { openWorkspace("EXCEL") }
        btnOpenPpt.setOnClickListener { openWorkspace("PPT") }

        btnBackHome.setOnClickListener {
            layoutEditorWorkspace.visibility = View.GONE
            layoutHomeHub.visibility = View.VISIBLE
        }

        btnQuickSave.setOnClickListener {
            val prefs = getSharedPreferences("UniOfficeSaved", Context.MODE_PRIVATE).edit()
            if (currentAppMode == "WORD") {
                prefs.putString("SAVED_WORD", etDocument.text.toString()).apply()
            } else if (currentAppMode == "PPT") {
                prefs.putString("SAVED_PPT", etDocument.text.toString()).apply()
            }
            saveTextFileToDownloads(etDocument.text.toString())
        }

        btnQuickPrint.setOnClickListener {
            printDocumentView(documentContainer)
        }

        btnFontFamily.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("เลือกรูปแบบฟอนต์ (15 ฟอนต์ไทย)")
                .setSingleChoiceItems(fontNames, fontIndex) { dialog, which ->
                    fontIndex = which
                    val shortName = fontNames.get(which).substringBefore(" (")
                    btnFontFamily.text = "ฟอนต์: $shortName ▼"
                    etDocument.typeface = loadedFonts.get(fontIndex)
                    dialog.dismiss()
                }
                .setNegativeButton("ยกเลิก", null)
                .show()
        }

        btnFontSize.setOnClickListener {
            val sizeLabels = arrayOf("12 pt (เล็ก)", "14 pt (ปกติ)", "16 pt (มาตรฐานรายงาน)", "18 pt (อ่านง่าย)", "20 pt (หัวข้อย่อย)", "24 pt (หัวข้อหลัก)", "32 pt (หัวข้อใหญ่)", "48 pt (หน้าปก)")
            val sizeValues = floatArrayOf(12f, 14f, 16f, 18f, 20f, 24f, 32f, 48f)
            AlertDialog.Builder(this)
                .setTitle("เลือกขนาดตัวอักษร")
                .setItems(sizeLabels) { _, which ->
                    currentFontSize = sizeValues.get(which)
                    etDocument.textSize = currentFontSize
                    btnFontSize.text = "ขนาด: ${currentFontSize.toInt()} ▼"
                }
                .show()
        }

        btnBold.setOnClickListener { applySpanToSelection { StyleSpan(Typeface.BOLD) } }
        btnItalic.setOnClickListener { applySpanToSelection { StyleSpan(Typeface.ITALIC) } }
        btnUnderline.setOnClickListener { applySpanToSelection { UnderlineSpan() } }
        btnStrike.setOnClickListener { applySpanToSelection { StrikethroughSpan() } }

        btnClearFormat.setOnClickListener {
            val textOnly = etDocument.text.toString()
            etDocument.setText(textOnly)
            Toast.makeText(this, "ล้างรูปแบบตัวอักษรเรียบร้อย", Toast.LENGTH_SHORT).show()
        }

        btnTextColor.setOnClickListener {
            val colorNames = arrayOf("สีดำมาตรฐาน", "สีแดง", "สีน้ำเงินราชการ", "สีเขียว", "สีส้ม", "สีม่วง")
            val colorCodes = intArrayOf(
                Color.parseColor("#111827"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#185ABD"),
                Color.parseColor("#107C41"),
                Color.parseColor("#EA580C"),
                Color.parseColor("#7C3AED")
            )
            AlertDialog.Builder(this)
                .setTitle("เลือกสีตัวอักษร (คลุมดำข้อความก่อน)")
                .setItems(colorNames) { _, which ->
                    applySpanToSelection { ForegroundColorSpan(colorCodes.get(which)) }
                }
                .show()
        }

        btnTextHighlight.setOnClickListener {
            val hlNames = arrayOf("สีเหลืองสะท้อนแสง", "สีเขียวมิ้นต์", "สีฟ้าพาสเทล", "สีชมพู", "สีส้มอ่อน")
            val hlCodes = intArrayOf(
                Color.YELLOW,
                Color.parseColor("#86EFAC"),
                Color.parseColor("#93C5FD"),
                Color.parseColor("#F9A8D4"),
                Color.parseColor("#FED7AA")
            )
            AlertDialog.Builder(this)
                .setTitle("เลือกสีไฮไลต์ข้อความ")
                .setItems(hlNames) { _, which ->
                    applySpanToSelection { BackgroundColorSpan(hlCodes.get(which)) }
                }
                .show()
        }

        btnBulletList.setOnClickListener { etDocument.append("\n  • ") }
        btnNumberList.setOnClickListener { etDocument.append("\n  ${numberCounter++}. ") }
        btnIndent.setOnClickListener { etDocument.append("      ") }

        btnAlignCycle.setOnClickListener {
            alignIndex = (alignIndex + 1) % 3
            when (alignIndex) {
                0 -> { etDocument.gravity = Gravity.TOP or Gravity.START; btnAlignCycle.text = "ชิดซ้าย" }
                1 -> { etDocument.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; btnAlignCycle.text = "กึ่งกลาง" }
                2 -> { etDocument.gravity = Gravity.TOP or Gravity.END; btnAlignCycle.text = "ชิดขวา" }
            }
        }

        btnInsertRealTable.setOnClickListener {
            val newTable = TableLayout(this).apply {
                isStretchAllColumns = true
                setPadding(0, 16, 0, 16)
            }
            for (r in 0..3) {
                val row = TableRow(this)
                for (c in 0..2) {
                    val cell = EditText(this).apply {
                        hint = if (r == 0) "หัวข้อ ${c + 1}" else "ข้อมูล"
                        textSize = 15f
                        typeface = loadedFonts.get(fontIndex)
                        setPadding(14, 10, 14, 10)
                        setBackgroundResource(android.R.drawable.editbox_background)
                        if (r == 0) setTypeface(loadedFonts.get(fontIndex), Typeface.BOLD)
                    }
                    row.addView(cell)
                }
                newTable.addView(row)
            }
            docContentContainer.addView(newTable)
        }

        btnInsertImage.setOnClickListener { pickImageLauncher.launch("image/*") }

        btnInsertCallout.setOnClickListener {
            val box = EditText(this).apply {
                hint = "📌 พิมพ์ข้อความสรุปสำคัญในกล่องนี้..."
                setBackgroundColor(Color.parseColor("#EFF6FF"))
                setPadding(24, 20, 24, 20)
                textSize = 16f
                typeface = loadedFonts.get(fontIndex)
            }
            docContentContainer.addView(box)
        }

        btnInsertDate.setOnClickListener {
            val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
            etDocument.append("\nวันที่: $dateStr\n")
        }

        btnInsertSymbol.setOnClickListener {
            etDocument.append(" ∑  √  π  ±  ≠  ≤  ≥  →  ★  ✓ ")
        }

        btnInsertDivider.setOnClickListener {
            etDocument.append("\n────────────────────────────────────────\n")
        }

        btnPptAddSlide.setOnClickListener {
            pptSlides.set(currentSlideIndex, etDocument.text.toString())
            pptSlides.add("")
            currentSlideIndex = pptSlides.size - 1
            etDocument.setText("")
            refreshPptSidebar()
        }

        btnPageMargin.setOnClickListener {
            val marginOptions = arrayOf("แคบ (Narrow)", "ปกติ (Normal)", "ปานกลาง (Moderate)", "กว้างมาตรฐานรายงาน (Wide)")
            AlertDialog.Builder(this)
                .setTitle("เลือกระยะขอบกระดาษ")
                .setItems(marginOptions) { _, which ->
                    when (which) {
                        0 -> { docContentContainer.setPadding(12, 12, 12, 12); btnPageMargin.text = "📏 ขอบ: แคบ" }
                        1 -> { docContentContainer.setPadding(28, 28, 28, 28); btnPageMargin.text = "📏 ขอบ: ปกติ" }
                        2 -> { docContentContainer.setPadding(44, 36, 44, 36); btnPageMargin.text = "📏 ขอบ: กลาง" }
                        3 -> { docContentContainer.setPadding(64, 48, 64, 48); btnPageMargin.text = "📏 ขอบ: กว้าง" }
                    }
                }
                .show()
        }

        btnLineSpacing.setOnClickListener {
            val spacingLabels = arrayOf("1.0 (ชิด)", "1.15 (มาตรฐาน)", "1.5 (รายงานทั่วไป)", "2.0 (ห่างมาก)")
            val spacingValues = floatArrayOf(1.0f, 1.15f, 1.5f, 2.0f)
            AlertDialog.Builder(this)
                .setTitle("เลือกระยะห่างบรรทัด")
                .setItems(spacingLabels) { _, which ->
                    etDocument.setLineSpacing(0f, spacingValues.get(which))
                    btnLineSpacing.text = "↕️ บรรทัด: ${spacingValues.get(which)}"
                }
                .show()
        }

        btnPaperColor.setOnClickListener {
            paperColorIndex = (paperColorIndex + 1) % paperColors.size
            documentContainer.setBackgroundColor(paperColors.get(paperColorIndex))
        }

        btnWordCount.setOnClickListener {
            val txt = etDocument.text.toString().trim()
            val words = if (txt.isEmpty()) 0 else txt.split("\\s+".toRegex()).size
            Toast.makeText(this, "จำนวนตัวอักษร: ${txt.length} | จำนวนคำ: $words", Toast.LENGTH_LONG).show()
        }

        btnToggleRuler.setOnClickListener {
            tvWordRuler.visibility = if (tvWordRuler.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        btnStartSlideshow.setOnClickListener {
            ribbonTopScroll.visibility = View.GONE
            ribbonSubBar.visibility = View.GONE
            pptSlideSidebar.visibility = View.GONE
            btnExitSlideshow.visibility = View.VISIBLE
        }

        btnExitSlideshow.setOnClickListener {
            ribbonTopScroll.visibility = View.VISIBLE
            ribbonSubBar.visibility = View.VISIBLE
            if (currentAppMode == "PPT") pptSlideSidebar.visibility = View.VISIBLE
            btnExitSlideshow.visibility = View.GONE
        }

        btnCalcSum.setOnClickListener {
            val nums = excelCells.mapNotNull { it.text.toString().toDoubleOrNull() }
            Toast.makeText(this, "ผลรวม (SUM) = ${nums.sum()}", Toast.LENGTH_LONG).show()
        }

        btnCalcAvg.setOnClickListener {
            val nums = excelCells.mapNotNull { it.text.toString().toDoubleOrNull() }
            val avg = if (nums.isNotEmpty()) nums.average() else 0.0
            Toast.makeText(this, "ค่าเฉลี่ย (AVERAGE) = %.2f".format(avg), Toast.LENGTH_LONG).show()
        }

        btnCalcMax.setOnClickListener {
            val nums = excelCells.mapNotNull { it.text.toString().toDoubleOrNull() }
            val max = nums.maxOrNull() ?: 0.0
            Toast.makeText(this, "ค่าสูงสุด (MAX) = $max", Toast.LENGTH_LONG).show()
        }

        btnModeType.setOnClickListener {
            stylusCanvas.isDrawingEnabled = false
            Toast.makeText(this, "⌨️ โหมดพิมพ์และเลื่อนหน้าจอ (ล็อกปากกาแล้ว)", Toast.LENGTH_SHORT).show()
        }
        btnPenTool.setOnClickListener {
            stylusCanvas.isDrawingEnabled = true
            stylusCanvas.setPenMode()
            etDocument.clearFocus()
            Toast.makeText(this, "🖊️ โหมดปากกา Stylus พร้อมวาดเขียน", Toast.LENGTH_SHORT).show()
        }
        btnHighlightTool.setOnClickListener {
            stylusCanvas.isDrawingEnabled = true
            stylusCanvas.setHighlighterMode()
            etDocument.clearFocus()
        }
        btnEraserTool.setOnClickListener {
            stylusCanvas.isDrawingEnabled = true
            stylusCanvas.setEraserMode()
            etDocument.clearFocus()
        }

        btnPenColor.setOnClickListener {
            penColorIndex = (penColorIndex + 1) % penColors.size
            stylusCanvas.setPenColor(penColors.get(penColorIndex))
            btnPenColor.text = "🎨 หมึก: ${penColorNames.get(penColorIndex)}"
        }

        btnPenSize.setOnClickListener {
            penSizeIndex = (penSizeIndex + 1) % penSizes.size
            stylusCanvas.setStrokeWidth(penSizes.get(penSizeIndex))
            btnPenSize.text = "📏 ขนาด: ${penSizeNames.get(penSizeIndex)}"
        }

        btnUndoDraw.setOnClickListener { stylusCanvas.undo() }
        btnClearDraw.setOnClickListener { stylusCanvas.clearCanvas() }
        btnExportPdf.setOnClickListener { exportToPdf(documentContainer) }
    }

    private fun printDocumentView(view: FrameLayout) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)

        val printHelper = PrintHelper(this)
        printHelper.scaleMode = PrintHelper.SCALE_MODE_FIT
        printHelper.printBitmap("UniOffice_${currentAppMode}_Print", bitmap)
    }

    private fun saveTextFileToDownloads(content: String) {
        val fileName = "UniOffice_${currentAppMode}_${System.currentTimeMillis()}.txt"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                uri?.let { contentResolver.openOutputStream(it)?.use { out -> out.write(content.toByteArray()) } }
            }
            Toast.makeText(this, "💾 บันทึกไฟล์งาน ($fileName) สำเร็จ!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "บันทึกข้อมูลในแอปเรียบร้อย", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildExcelGrid(table: TableLayout, tvCellLabel: TextView, etFormula: EditText) {
        val cols = listOf("", "A", "B", "C", "D", "E", "F")
        val headerRow = TableRow(this)
        for (col in cols) {
            val tv = TextView(this).apply {
                text = col
                gravity = Gravity.CENTER
                setPadding(24, 10, 24, 10)
                setBackgroundColor(Color.parseColor("#E5E7EB"))
                setTextColor(Color.BLACK)
                setTypeface(null, Typeface.BOLD)
            }
            headerRow.addView(tv)
        }
        table.addView(headerRow)

        for (r in 1..20) {
            val row = TableRow(this)
            val rowNum = TextView(this).apply {
                text = "$r"
                gravity = Gravity.CENTER
                setPadding(20, 10, 20, 10)
                setBackgroundColor(Color.parseColor("#E5E7EB"))
                setTextColor(Color.BLACK)
            }
            row.addView(rowNum)

            for (c in 1..6) {
                val cellName = "${cols.get(c)}$r"
                val cell = EditText(this).apply {
                    minWidth = 140
                    setPadding(12, 8, 12, 8)
                    setBackgroundResource(android.R.drawable.edit_text)
                    inputType = InputType.TYPE_CLASS_TEXT
                    textSize = 14f
                    setOnFocusChangeListener { _, hasFocus ->
                        if (hasFocus) {
                            activeExcelCell = this
                            tvCellLabel.text = cellName
                            isSyncingFormula = true
                            etFormula.setText(this.text.toString())
                            isSyncingFormula = false
                        }
                    }
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            if (!isSyncingFormula && activeExcelCell == this@apply) {
                                isSyncingFormula = true
                                etFormula.setText(s?.toString() ?: "")
                                isSyncingFormula = false
                            }
                        }
                        override fun afterTextChanged(s: Editable?) {}
                    })
                }
                excelCells.add(cell)
                row.addView(cell)
            }
            table.addView(row)
        }
    }

    private fun exportToPdf(view: FrameLayout) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(view.width, view.height, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        view.draw(page.canvas)
        pdfDocument.finishPage(page)

        val fileName = "UniOffice_${currentAppMode}_${System.currentTimeMillis()}.pdf"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                uri?.let {
                    contentResolver.openOutputStream(it)?.use { outputStream ->
                        pdfDocument.writeTo(outputStream)
                    }
                }
            } else {
                val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName)
                FileOutputStream(file).use { outputStream ->
                    pdfDocument.writeTo(outputStream)
                }
            }
            Toast.makeText(this, "ส่งออก PDF ($currentAppMode) ลงโฟลเดอร์ Downloads สำเร็จ!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "เกิดข้อผิดพลาด: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            pdfDocument.close()
        }
    }
}
