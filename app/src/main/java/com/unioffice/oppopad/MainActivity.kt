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

        etDocument.typeface = loadedFonts[0]
        btnFontFamily.text = "ฟอนต์: TH Sarabun ▼"
        stylusCanvas.isDrawingEnabled = false

        fun applySpanToSelection(spanFactory: () -> Any) {
            val start = etDocument.selectionStart
            val end = etDocument.selectionEnd
            if (start >= 0 && end > start) {
                etDocument.text.setSpan(spanFactory(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                Toast.makeText(this, "กรุณาลากคลุมดำข้อความที่ต้องการจัดรูปแบบก่อนครับ", Toast.LENGTH_SHORT).show()
            }
