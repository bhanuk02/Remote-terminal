
package com.terminal.remoteshell

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ImprovedTerminalView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val textPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        textSize = 14f * resources.displayMetrics.density
    }

    private val backgroundPaint = Paint().apply {
        color = Color.parseColor("#1e1e1e")
        style = Paint.Style.FILL
    }

    private val cursorPaint = Paint().apply {
        color = Color.parseColor("#4ec9b0")
        style = Paint.Style.FILL
        alpha = 180
    }

    // Terminal state
    private val buffer = mutableListOf<TerminalLine>()
    private var cursorRow = 0
    private var cursorCol = 0
    private var scrollOffset = 0
    private val maxBufferLines = 5000
    private var lastWasCarriageReturn = false
    
    // Character dimensions
    private var charWidth = 0f
    private var charHeight = 0f
    private var charBaseline = 0f
    
    // Visible dimensions
    private var visibleRows = 0
    private var visibleCols = 0
    
    // Current text attributes
    private var currentFg = Color.parseColor("#d4d4d4")
    private var currentBg = Color.parseColor("#1e1e1e")
    private var currentBold = false
    private var currentUnderline = false
    
    // ANSI Color palette
    private val ansiColors = intArrayOf(
        Color.parseColor("#000000"), // 0: Black
        Color.parseColor("#cd3131"), // 1: Red
        Color.parseColor("#0dbc79"), // 2: Green
        Color.parseColor("#e5e510"), // 3: Yellow
        Color.parseColor("#2472c8"), // 4: Blue
        Color.parseColor("#bc3fbc"), // 5: Magenta
        Color.parseColor("#11a8cd"), // 6: Cyan
        Color.parseColor("#e5e5e5"), // 7: White
        Color.parseColor("#666666"), // 8: Bright Black
        Color.parseColor("#f14c4c"), // 9: Bright Red
        Color.parseColor("#23d18b"), // 10: Bright Green
        Color.parseColor("#f5f543"), // 11: Bright Yellow
        Color.parseColor("#3b8eea"), // 12: Bright Blue
        Color.parseColor("#d670d6"), // 13: Bright Magenta
        Color.parseColor("#29b8db"), // 14: Bright Cyan
        Color.parseColor("#ffffff")  // 15: Bright White
    )
    
    var onKeyListener: ((String) -> Unit)? = null
    private var cursorBlinkState = true
    private val cursorBlinkRunnable = object : Runnable {
        override fun run() {
            cursorBlinkState = !cursorBlinkState
            invalidate()
            postDelayed(this, 500)
        }
    }
    
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            requestFocus()
            showSoftKeyboard()
            return true
        }
        
        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float
        ): Boolean {
            // Handle scrolling
            val scrollLines = (distanceY / charHeight).toInt()
            if (scrollLines != 0) {
                scrollOffset = max(0, min(scrollOffset + scrollLines, buffer.size - visibleRows))
                invalidate()
            }
            return true
        }
        
        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            // Handle fast scroll (fling)
            val scrollLines = (-velocityY / 1000).toInt()
            scrollOffset = max(0, min(scrollOffset + scrollLines, buffer.size - visibleRows))
            invalidate()
            return true
        }
    })

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        
        // Initialize buffer
        for (i in 0 until 100) {
            buffer.add(TerminalLine())
        }
        
        calculateCharDimensions()
        post(cursorBlinkRunnable)
        
        // Request focus and show keyboard after view is ready
        post {
            requestFocus()
            showSoftKeyboard()
        }
    }

    private fun calculateCharDimensions() {
        val bounds = Rect()
        textPaint.getTextBounds("W", 0, 1, bounds)
        charWidth = textPaint.measureText("W")
        charHeight = bounds.height() + 6f
        charBaseline = -bounds.top.toFloat() + 3f
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculateCharDimensions()
        visibleRows = max(1, (h / charHeight).toInt())
        visibleCols = max(1, (w / charWidth).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        // Draw background
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        
        // Draw visible lines
        val startRow = scrollOffset
        val endRow = min(startRow + visibleRows, buffer.size)
        
        for (row in startRow until endRow) {
            val y = (row - startRow) * charHeight
            drawLine(canvas, buffer[row], y)
        }
        
        // Draw cursor (blinking)
        if (isFocused && cursorBlinkState) {
            val cursorX = cursorCol * charWidth
            val cursorY = (cursorRow - scrollOffset) * charHeight
            if (cursorY >= 0 && cursorY < height) {
                canvas.drawRect(
                    cursorX,
                    cursorY,
                    cursorX + charWidth,
                    cursorY + charHeight,
                    cursorPaint
                )
            }
        }
    }

    private fun drawLine(canvas: Canvas, line: TerminalLine, y: Float) {
        var x = 0f
        val chars = line.chars
        
        for (i in 0 until min(chars.size, visibleCols)) {
            val cell = chars[i]
            
            // Draw background if different from default
            if (cell.bg != Color.parseColor("#1e1e1e")) {
                val bgPaint = Paint().apply {
                    color = cell.bg
                    style = Paint.Style.FILL
                }
                canvas.drawRect(x, y, x + charWidth, y + charHeight, bgPaint)
            }
            
            // Draw character
            textPaint.color = cell.fg
            textPaint.isFakeBoldText = cell.bold
            textPaint.isUnderlineText = cell.underline
            
            canvas.drawText(
                cell.char.toString(),
                x,
                y + charBaseline,
                textPaint
            )
            
            x += charWidth
        }
    }

    fun writeOutput(data: String) {
        processOutput(data)
        invalidate()
    }

    private fun processOutput(data: String) {
        var i = 0
        while (i < data.length) {
            val ch = data[i]
            
            when {
                // ESC sequences
                ch == '\u001b' -> {
                    val seqEnd = findEscapeSequenceEnd(data, i)
                    if (seqEnd > i) {
                        handleEscapeSequence(data.substring(i, seqEnd))
                        i = seqEnd
                    } else {
                        i++
                    }
                }
                // Control characters
                ch == '\r' -> {
                    cursorCol = 0
                    lastWasCarriageReturn = true
                    i++
                }
                ch == '\n' -> {
                    cursorRow++
                    cursorCol = 0
                    lastWasCarriageReturn = false
                    ensureRow(cursorRow)
                    i++
                }
                ch == '\b' -> {
                    if (cursorCol > 0) {
                        cursorCol--
                        // Optionally erase the character at cursor position
                        ensureRow(cursorRow)
                        val line = buffer[cursorRow]
                        if (cursorCol < line.chars.size) {
                            line.chars[cursorCol] = TerminalCell(' ')
                        }
                    }
                    i++
                }
                ch == '\t' -> {
                    cursorCol = ((cursorCol / 8) + 1) * 8
                    i++
                }
                ch == '\u0007' -> {
                    // Bell - ignore
                    i++
                }
                // Printable characters
                else -> {
                    ensureRow(cursorRow)
                    val line = buffer[cursorRow]
                    
                    // Extend line if needed
                    while (line.chars.size <= cursorCol) {
                        line.chars.add(TerminalCell(' '))
                    }
                    
                    // Write character at cursor position
                    if (cursorCol < line.chars.size) {
                        line.chars[cursorCol] = TerminalCell(
                            ch,
                            currentFg,
                            currentBg,
                            currentBold,
                            currentUnderline
                        )
                    } else {
                        line.chars.add(TerminalCell(
                            ch,
                            currentFg,
                            currentBg,
                            currentBold,
                            currentUnderline
                        ))
                    }
                    cursorCol++
                    i++
                }
            }
        }
        
        // Auto-scroll
        if (cursorRow >= scrollOffset + visibleRows) {
            scrollOffset = cursorRow - visibleRows + 1
        }
        
        // Trim buffer if too large
        if (buffer.size > maxBufferLines) {
            val removeCount = buffer.size - maxBufferLines
            repeat(removeCount) { buffer.removeAt(0) }
            cursorRow -= removeCount
            scrollOffset = max(0, scrollOffset - removeCount)
        }
    }

    private fun findEscapeSequenceEnd(data: String, start: Int): Int {
        if (start + 1 >= data.length) return start
        
        return when (data[start + 1]) {
            '[' -> {
                // CSI sequence
                var i = start + 2
                while (i < data.length) {
                    val c = data[i]
                    if (c in 'A'..'Z' || c in 'a'..'z' || c == '@' || c == '`') {
                        return i + 1
                    }
                    i++
                }
                start
            }
            ']' -> {
                // OSC sequence - ends with BEL or ST
                var i = start + 2
                while (i < data.length) {
                    if (data[i] == '\u0007') return i + 1
                    if (i + 1 < data.length && data[i] == '\u001b' && data[i + 1] == '\\') {
                        return i + 2
                    }
                    i++
                }
                start
            }
            else -> start + 2
        }
    }

    private fun handleEscapeSequence(seq: String) {
        if (seq.length < 2) return
        
        when (seq[1]) {
            '[' -> handleCSI(seq.substring(2))
            ']' -> handleOSC(seq.substring(2))
        }
    }

    private fun handleCSI(params: String) {
        if (params.isEmpty()) return
        
        val command = params.last()
        val args = if (params.length > 1) {
            params.substring(0, params.length - 1)
                .split(';')
                .mapNotNull { it.toIntOrNull() }
        } else {
            emptyList()
        }
        
        when (command) {
            'A' -> { // Cursor up
                val n = args.getOrNull(0) ?: 1
                cursorRow = max(0, cursorRow - n)
            }
            'B' -> { // Cursor down
                val n = args.getOrNull(0) ?: 1
                cursorRow = min(buffer.size - 1, cursorRow + n)
                ensureRow(cursorRow)
            }
            'C' -> { // Cursor forward
                val n = args.getOrNull(0) ?: 1
                cursorCol += n
            }
            'D' -> { // Cursor back
                val n = args.getOrNull(0) ?: 1
                cursorCol = max(0, cursorCol - n)
            }
            'H', 'f' -> { // Cursor position
                val row = (args.getOrNull(0) ?: 1) - 1
                val col = (args.getOrNull(1) ?: 1) - 1
                cursorRow = max(0, row)
                cursorCol = max(0, col)
                ensureRow(cursorRow)
            }
            'J' -> { // Erase in display
                val mode = args.getOrNull(0) ?: 0
                when (mode) {
                    0 -> clearFromCursor()
                    1 -> clearToCursor()
                    2 -> clearScreen()
                }
            }
            'K' -> { // Erase in line
                val mode = args.getOrNull(0) ?: 0
                ensureRow(cursorRow)
                val line = buffer[cursorRow]
                when (mode) {
                    0 -> { // Clear from cursor to end
                        for (i in cursorCol until line.chars.size) {
                            line.chars[i] = TerminalCell(' ')
                        }
                    }
                    1 -> { // Clear from start to cursor
                        for (i in 0..min(cursorCol, line.chars.size - 1)) {
                            line.chars[i] = TerminalCell(' ')
                        }
                    }
                    2 -> { // Clear entire line
                        line.chars.clear()
                    }
                }
            }
            'm' -> { // SGR - Set graphics rendition
                handleSGR(args)
            }
        }
    }

    private fun handleSGR(args: List<Int>) {
        if (args.isEmpty()) {
            // Reset all attributes
            currentFg = Color.parseColor("#d4d4d4")
            currentBg = Color.parseColor("#1e1e1e")
            currentBold = false
            currentUnderline = false
            return
        }
        
        var i = 0
        while (i < args.size) {
            when (args[i]) {
                0 -> { // Reset
                    currentFg = Color.parseColor("#d4d4d4")
                    currentBg = Color.parseColor("#1e1e1e")
                    currentBold = false
                    currentUnderline = false
                }
                1 -> currentBold = true
                4 -> currentUnderline = true
                22 -> currentBold = false
                24 -> currentUnderline = false
                in 30..37 -> currentFg = ansiColors[args[i] - 30]
                in 40..47 -> currentBg = ansiColors[args[i] - 40]
                in 90..97 -> currentFg = ansiColors[args[i] - 90 + 8]
                in 100..107 -> currentBg = ansiColors[args[i] - 100 + 8]
                38 -> { // 256 color or RGB foreground
                    if (i + 1 < args.size && args[i + 1] == 5 && i + 2 < args.size) {
                        // 256 color
                        currentFg = get256Color(args[i + 2])
                        i += 2
                    }
                }
                48 -> { // 256 color or RGB background
                    if (i + 1 < args.size && args[i + 1] == 5 && i + 2 < args.size) {
                        // 256 color
                        currentBg = get256Color(args[i + 2])
                        i += 2
                    }
                }
            }
            i++
        }
    }

    private fun get256Color(code: Int): Int {
        return when {
            code < 16 -> ansiColors[code]
            code < 232 -> {
                // 216 color cube
                val index = code - 16
                val r = (index / 36) * 51
                val g = ((index % 36) / 6) * 51
                val b = (index % 6) * 51
                Color.rgb(r, g, b)
            }
            else -> {
                // Grayscale
                val gray = 8 + (code - 232) * 10
                Color.rgb(gray, gray, gray)
            }
        }
    }

    private fun handleOSC(params: String) {
        // OSC sequences (e.g., title changes) - ignore for now
    }

    private fun clearScreen() {
        buffer.clear()
        for (i in 0 until 100) {
            buffer.add(TerminalLine())
        }
        cursorRow = 0
        cursorCol = 0
        scrollOffset = 0
    }

    private fun clearFromCursor() {
        ensureRow(cursorRow)
        val line = buffer[cursorRow]
        for (i in cursorCol until line.chars.size) {
            line.chars[i] = TerminalCell(' ')
        }
        for (i in cursorRow + 1 until buffer.size) {
            buffer[i].chars.clear()
        }
    }

    private fun clearToCursor() {
        ensureRow(cursorRow)
        for (i in 0 until cursorRow) {
            buffer[i].chars.clear()
        }
        val line = buffer[cursorRow]
        for (i in 0..min(cursorCol, line.chars.size - 1)) {
            line.chars[i] = TerminalCell(' ')
        }
    }

    private fun ensureRow(row: Int) {
        while (buffer.size <= row) {
            buffer.add(TerminalLine())
        }
    }

    fun clear() {
        clearScreen()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return gestureDetector.onTouchEvent(event) || super.onTouchEvent(event)
    }
    
    private fun showSoftKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.showSoftInput(this, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_ACTION_NONE
        return TerminalInputConnection(this, true)
    }

    private inner class TerminalInputConnection(
        targetView: View,
        fullEditor: Boolean
    ) : BaseInputConnection(targetView, fullEditor) {

        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            text?.let { onKeyListener?.invoke(it.toString()) }
            return true
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (beforeLength > 0) {
                onKeyListener?.invoke("\b".repeat(beforeLength))
            }
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_ENTER -> {
                        onKeyListener?.invoke("\r")
                        return true
                    }
                    KeyEvent.KEYCODE_DEL -> {
                        onKeyListener?.invoke("\b")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        onKeyListener?.invoke("\u001b[A")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        onKeyListener?.invoke("\u001b[B")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onKeyListener?.invoke("\u001b[C")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onKeyListener?.invoke("\u001b[D")
                        return true
                    }
                    KeyEvent.KEYCODE_TAB -> {
                        onKeyListener?.invoke("\t")
                        return true
                    }
                }
            }
            return super.sendKeyEvent(event)
        }
    }

    data class TerminalCell(
        val char: Char,
        val fg: Int = Color.parseColor("#d4d4d4"),
        val bg: Int = Color.parseColor("#1e1e1e"),
        val bold: Boolean = false,
        val underline: Boolean = false
    )

    data class TerminalLine(
        val chars: MutableList<TerminalCell> = mutableListOf()
    )

    fun getTerminalSize(): Pair<Int, Int> {
        return Pair(visibleCols, visibleRows)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(cursorBlinkRunnable)
    }
}
