
package com.terminal.remoteshell

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import kotlin.math.max
import kotlin.math.min

class TerminalView @JvmOverloads constructor(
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
    }

    // Terminal state
    private val buffer = mutableListOf<CharLine>()
    private var cursorRow = 0
    private var cursorCol = 0
    private var scrollOffset = 0
    
    // Character dimensions
    private var charWidth = 0f
    private var charHeight = 0f
    private var charBaseline = 0f
    
    // Visible dimensions
    private var visibleRows = 0
    private var visibleCols = 0
    
    // Color palette (ANSI colors)
    private val colorMap = mapOf(
        0 to Color.parseColor("#000000"),  // Black
        1 to Color.parseColor("#cd3131"),  // Red
        2 to Color.parseColor("#0dbc79"),  // Green
        3 to Color.parseColor("#e5e510"),  // Yellow
        4 to Color.parseColor("#2472c8"),  // Blue
        5 to Color.parseColor("#bc3fbc"),  // Magenta
        6 to Color.parseColor("#11a8cd"),  // Cyan
        7 to Color.parseColor("#e5e5e5"),  // White
        // Bright colors
        8 to Color.parseColor("#666666"),  // Bright Black
        9 to Color.parseColor("#f14c4c"),  // Bright Red
        10 to Color.parseColor("#23d18b"), // Bright Green
        11 to Color.parseColor("#f5f543"), // Bright Yellow
        12 to Color.parseColor("#3b8eea"), // Bright Blue
        13 to Color.parseColor("#d670d6"), // Bright Magenta
        14 to Color.parseColor("#29b8db"), // Bright Cyan
        15 to Color.parseColor("#e5e5e5")  // Bright White
    )

    private var defaultForeground = Color.parseColor("#d4d4d4")
    private var defaultBackground = Color.parseColor("#1e1e1e")
    
    var onKeyListener: ((String) -> Unit)? = null

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        
        // Initialize buffer with empty lines
        for (i in 0 until 1000) {
            buffer.add(CharLine())
        }
        
        calculateCharDimensions()
    }

    private fun calculateCharDimensions() {
        val bounds = Rect()
        textPaint.getTextBounds("W", 0, 1, bounds)
        charWidth = textPaint.measureText("W")
        charHeight = bounds.height() + 4f
        charBaseline = -bounds.top.toFloat() + 2f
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
        
        // Draw cursor
        if (isFocused) {
            val cursorX = cursorCol * charWidth
            val cursorY = (cursorRow - scrollOffset) * charHeight
            canvas.drawRect(
                cursorX,
                cursorY,
                cursorX + charWidth,
                cursorY + charHeight,
                cursorPaint
            )
        }
    }

    private fun drawLine(canvas: Canvas, line: CharLine, y: Float) {
        var x = 0f
        
        for (i in 0 until min(line.chars.size, visibleCols)) {
            val char = line.chars[i]
            
            // Draw character background if not default
            if (char.background != defaultBackground) {
                backgroundPaint.color = char.background
                canvas.drawRect(x, y, x + charWidth, y + charHeight, backgroundPaint)
                backgroundPaint.color = defaultBackground
            }
            
            // Draw character
            textPaint.color = char.foreground
            canvas.drawText(
                char.char.toString(),
                x,
                y + charBaseline,
                textPaint
            )
            
            x += charWidth
        }
    }

    fun writeOutput(data: String) {
        processAnsiSequence(data)
        invalidate()
    }

    private fun processAnsiSequence(data: String) {
        var i = 0
        while (i < data.length) {
            when {
                data[i] == '\u001b' && i + 1 < data.length && data[i + 1] == '[' -> {
                    // ANSI escape sequence
                    val endIndex = data.indexOf('m', i + 2)
                    if (endIndex != -1) {
                        handleAnsiColor(data.substring(i + 2, endIndex))
                        i = endIndex + 1
                    } else {
                        i += 2
                    }
                }
                data[i] == '\r' -> {
                    cursorCol = 0
                    i++
                }
                data[i] == '\n' -> {
                    cursorRow++
                    cursorCol = 0
                    ensureRow(cursorRow)
                    i++
                }
                data[i] == '\b' -> {
                    if (cursorCol > 0) cursorCol--
                    i++
                }
                data[i] == '\t' -> {
                    cursorCol = ((cursorCol / 8) + 1) * 8
                    i++
                }
                else -> {
                    ensureRow(cursorRow)
                    val line = buffer[cursorRow]
                    while (line.chars.size <= cursorCol) {
                        line.chars.add(TerminalChar(' '))
                    }
                    line.chars[cursorCol] = TerminalChar(
                        data[i],
                        defaultForeground,
                        defaultBackground
                    )
                    cursorCol++
                    i++
                }
            }
        }
        
        // Auto-scroll to show cursor
        if (cursorRow >= scrollOffset + visibleRows) {
            scrollOffset = cursorRow - visibleRows + 1
        }
    }

    private fun handleAnsiColor(code: String) {
        val parts = code.split(';').mapNotNull { it.toIntOrNull() }
        for (i in parts.indices) {
            when (parts[i]) {
                0 -> {
                    // Reset
                    defaultForeground = Color.parseColor("#d4d4d4")
                    defaultBackground = Color.parseColor("#1e1e1e")
                }
                in 30..37 -> {
                    // Foreground color
                    defaultForeground = colorMap[parts[i] - 30] ?: defaultForeground
                }
                in 40..47 -> {
                    // Background color
                    defaultBackground = colorMap[parts[i] - 40] ?: defaultBackground
                }
                in 90..97 -> {
                    // Bright foreground color
                    defaultForeground = colorMap[parts[i] - 90 + 8] ?: defaultForeground
                }
                in 100..107 -> {
                    // Bright background color
                    defaultBackground = colorMap[parts[i] - 100 + 8] ?: defaultBackground
                }
            }
        }
    }

    private fun ensureRow(row: Int) {
        while (buffer.size <= row) {
            buffer.add(CharLine())
        }
    }

    fun clear() {
        buffer.clear()
        for (i in 0 until 1000) {
            buffer.add(CharLine())
        }
        cursorRow = 0
        cursorCol = 0
        scrollOffset = 0
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            requestFocus()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = EditorInfo.TYPE_CLASS_TEXT
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or 
                              EditorInfo.IME_ACTION_NONE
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
                }
            }
            return super.sendKeyEvent(event)
        }
    }

    data class TerminalChar(
        val char: Char,
        val foreground: Int = Color.parseColor("#d4d4d4"),
        val background: Int = Color.parseColor("#1e1e1e")
    )

    data class CharLine(
        val chars: MutableList<TerminalChar> = mutableListOf()
    )

    fun getTerminalSize(): Pair<Int, Int> {
        return Pair(visibleCols, visibleRows)
    }
}
