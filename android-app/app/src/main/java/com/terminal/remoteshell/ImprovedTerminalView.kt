package com.terminal.remoteshell

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import kotlin.math.max
import kotlin.math.min

/**
 * Native terminal renderer with enough VT100/xterm support to drive full-screen TUI apps
 * (claude, vim, htop, less, etc.).
 *
 * The previous implementation modeled the screen as an ever-growing line list, which
 * broke any program that uses absolute cursor positioning or the alternate screen buffer.
 * This version keeps a fixed-size screen + scrollback, with a separate alternate screen,
 * and parses a much wider set of CSI / SGR / DEC-private sequences.
 */
class ImprovedTerminalView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // ===== Paints =====
    private val textPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        textSize = 14f * resources.displayMetrics.density
    }
    private val bgPaint = Paint().apply { style = Paint.Style.FILL }
    private val cursorPaint = Paint().apply {
        color = CURSOR_COLOR
        style = Paint.Style.FILL
    }

    // ===== Char metrics =====
    private var charWidth = 0f
    private var charHeight = 0f
    private var charBaseline = 0f

    // ===== Screen geometry =====
    private var screenCols = 80
    private var screenRows = 24

    // ===== Buffers =====
    private var mainScreen: Array<Line> = makeBlankScreen(screenRows, screenCols)
    private var altScreen: Array<Line> = makeBlankScreen(screenRows, screenCols)
    private var activeScreen: Array<Line> = mainScreen
    private val scrollback = ArrayDeque<Line>()
    private var usingAlt = false

    // ===== Cursor =====
    private var cursorRow = 0
    private var cursorCol = 0
    private var pendingWrap = false

    private data class SavedCursor(
        val row: Int = 0,
        val col: Int = 0,
        val fg: Int = DEFAULT_FG,
        val bg: Int = DEFAULT_BG,
        val bold: Boolean = false,
        val underline: Boolean = false,
        val reverse: Boolean = false,
        val originMode: Boolean = false
    )
    private var savedCursorMain = SavedCursor()
    private var savedCursorAlt = SavedCursor()

    // ===== Scroll region (inclusive, screen-relative) =====
    private var scrollTop = 0
    private var scrollBottom = screenRows - 1

    // ===== Modes =====
    private var cursorVisible = true
    private var applicationCursorKeys = false
    private var bracketedPaste = false
    private var wrapMode = true
    private var originMode = false
    private var insertMode = false

    // ===== Current attributes =====
    private var curFg = DEFAULT_FG
    private var curBg = DEFAULT_BG
    private var curBold = false
    private var curUnderline = false
    private var curReverse = false
    private var curDim = false

    // ===== Scrollback view =====
    private var viewOffset = 0
    private var scrollAccumY = 0f

    // ===== Parser state =====
    private enum class P { GROUND, ESC, CSI, OSC, OSC_ESC, CHARSET, DCS, DCS_ESC }
    private var pstate = P.GROUND
    private val paramBuf = StringBuilder()
    private val oscBuf = StringBuilder()
    private var csiPrivate = ' '
    private var csiIntermediate = ' '

    // ===== Cursor blink =====
    private var cursorBlinkOn = true
    private val cursorBlinkRunnable = object : Runnable {
        override fun run() {
            cursorBlinkOn = !cursorBlinkOn
            invalidate()
            postDelayed(this, 500)
        }
    }

    // ===== Reusable draw buffer =====
    private val drawCharBuf = CharArray(2)

    // ===== Public listeners =====
    var onKeyListener: ((String) -> Unit)? = null
    /** Fired after the visible screen geometry changes; pass on to the PTY. */
    var onResizeListener: ((Int, Int) -> Unit)? = null

    // ===== Gesture for touch scroll =====
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            scrollAccumY = 0f
            return true
        }

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            requestFocus()
            showSoftKeyboard()
            return true
        }

        override fun onScroll(
            e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float
        ): Boolean {
            if (charHeight <= 0f) return false
            scrollAccumY += distanceY
            val lines = (scrollAccumY / charHeight).toInt()
            if (lines != 0) {
                scrollAccumY -= lines * charHeight
                scrollByLines(lines)
            }
            return true
        }

        override fun onFling(
            e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float
        ): Boolean {
            if (charHeight <= 0f) return false
            val lines = (-velocityY / (charHeight * 4f)).toInt()
            if (lines != 0) scrollByLines(lines)
            return true
        }
    })

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        calculateCharDimensions()
        post(cursorBlinkRunnable)
        post {
            requestFocus()
            showSoftKeyboard()
        }
    }

    // =========================================================================
    // Public API
    // =========================================================================

    fun writeOutput(data: String) {
        feed(data)
        invalidate()
    }

    fun clear() {
        for (r in 0 until screenRows) blankLine(activeScreen[r])
        cursorRow = 0
        cursorCol = 0
        pendingWrap = false
        scrollback.clear()
        viewOffset = 0
        invalidate()
    }

    fun getTerminalSize(): Pair<Int, Int> = Pair(screenCols, screenRows)

    /** Build the byte sequence for an arrow key honoring application-cursor-keys mode. */
    fun keyForArrow(direction: Char): String {
        val prefix = if (applicationCursorKeys) "O" else "["
        return prefix + direction
    }

    /** Snap the viewport back to the live position. Call when the user types. */
    fun snapToBottom() {
        if (viewOffset != 0) {
            viewOffset = 0
            invalidate()
        }
    }

    // =========================================================================
    // Sizing
    // =========================================================================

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
        val newCols = max(1, (w / charWidth).toInt())
        val newRows = max(1, (h / charHeight).toInt())
        if (newCols != screenCols || newRows != screenRows) {
            resizeScreen(newCols, newRows)
            onResizeListener?.invoke(screenCols, screenRows)
        }
    }

    private fun resizeScreen(newCols: Int, newRows: Int) {
        mainScreen = resizeBuffer(mainScreen, newRows, newCols, scrollback)
        altScreen = resizeBuffer(altScreen, newRows, newCols, null)
        activeScreen = if (usingAlt) altScreen else mainScreen
        screenCols = newCols
        screenRows = newRows
        scrollTop = 0
        scrollBottom = screenRows - 1
        cursorRow = cursorRow.coerceIn(0, screenRows - 1)
        cursorCol = cursorCol.coerceIn(0, screenCols - 1)
        pendingWrap = false
    }

    private fun resizeBuffer(
        old: Array<Line>, newRows: Int, newCols: Int, sb: ArrayDeque<Line>?
    ): Array<Line> {
        val result = Array(newRows) { newBlankLine(newCols) }
        val srcRows = old.size
        if (srcRows <= newRows) {
            for (r in 0 until srcRows) copyInto(old[r], result[r], newCols)
        } else {
            val overflow = srcRows - newRows
            if (sb != null) {
                for (r in 0 until overflow) {
                    sb.addLast(old[r])
                    while (sb.size > SCROLLBACK_MAX) sb.removeFirst()
                }
            }
            for (r in 0 until newRows) copyInto(old[overflow + r], result[r], newCols)
        }
        return result
    }

    private fun copyInto(src: Line, dst: Line, cols: Int) {
        // Defensive: pad dst up to `cols` before assigning so a too-small dst can't crash us.
        while (dst.cells.size < cols) dst.cells.add(blankCell())
        val n = min(min(src.cells.size, dst.cells.size), cols)
        for (i in 0 until n) dst.cells[i] = src.cells[i]
    }

    // =========================================================================
    // Drawing
    // =========================================================================

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        bgPaint.color = DEFAULT_BG
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // We always render screenRows lines. When viewOffset > 0, the top `viewOffset`
        // rows come from the tail of the scrollback; the rest come from the active screen.
        val sbSize = scrollback.size
        for (displayRow in 0 until screenRows) {
            val line: Line? = when {
                viewOffset == 0 -> activeScreen[displayRow]
                displayRow < viewOffset -> {
                    val sbIdx = sbSize - viewOffset + displayRow
                    if (sbIdx in 0 until sbSize) scrollback.elementAt(sbIdx) else null
                }
                else -> activeScreen[displayRow - viewOffset]
            }
            if (line != null) drawLine(canvas, line, displayRow)
        }

        // Cursor — only when at live position
        if (cursorVisible && cursorBlinkOn && isFocused && viewOffset == 0) {
            val cx = cursorCol * charWidth
            val cy = cursorRow * charHeight
            cursorPaint.color = CURSOR_COLOR
            canvas.drawRect(cx, cy, cx + charWidth, cy + charHeight, cursorPaint)
            val cell = activeScreen[cursorRow].cells.getOrNull(cursorCol) ?: Cell.BLANK
            if (cell.ch != SPACE) {
                textPaint.color = DEFAULT_BG
                textPaint.isFakeBoldText = cell.bold
                textPaint.isUnderlineText = cell.underline
                writeCellChar(canvas, cell.ch, cx, cy)
                textPaint.isFakeBoldText = false
                textPaint.isUnderlineText = false
            }
        }
    }

    private fun drawLine(canvas: Canvas, line: Line, displayRow: Int) {
        val y = displayRow * charHeight
        var col = 0
        val cells = line.cells
        val end = min(cells.size, screenCols)
        while (col < end) {
            val cell = cells[col]
            val fg = if (cell.reverse) cell.bg else cell.fg
            val bg = if (cell.reverse) cell.fg else cell.bg

            if (bg != DEFAULT_BG) {
                bgPaint.color = bg
                canvas.drawRect(col * charWidth, y, (col + 1) * charWidth, y + charHeight, bgPaint)
            }
            if (cell.ch != SPACE || cell.underline) {
                textPaint.color = fg
                textPaint.isFakeBoldText = cell.bold
                textPaint.isUnderlineText = cell.underline
                writeCellChar(canvas, cell.ch, col * charWidth, y)
            }
            col++
        }
        textPaint.isFakeBoldText = false
        textPaint.isUnderlineText = false
    }

    private fun writeCellChar(canvas: Canvas, codepoint: Int, x: Float, y: Float) {
        if (codepoint <= 0xFFFF) {
            drawCharBuf[0] = codepoint.toChar()
            canvas.drawText(drawCharBuf, 0, 1, x, y + charBaseline, textPaint)
        } else {
            val high = ((codepoint - 0x10000) shr 10) + 0xD800
            val low = ((codepoint - 0x10000) and 0x3FF) + 0xDC00
            drawCharBuf[0] = high.toChar()
            drawCharBuf[1] = low.toChar()
            canvas.drawText(drawCharBuf, 0, 2, x, y + charBaseline, textPaint)
        }
    }

    // =========================================================================
    // Parser
    // =========================================================================

    private fun feed(data: String) {
        var i = 0
        val n = data.length
        while (i < n) {
            val ch = data[i]
            when (pstate) {
                P.GROUND -> handleGround(ch)
                P.ESC -> handleEsc(ch)
                P.CSI -> handleCsi(ch)
                P.OSC -> handleOsc(ch)
                P.OSC_ESC -> handleOscEsc(ch)
                P.CHARSET -> pstate = P.GROUND   // consume one byte, ignore
                P.DCS -> handleDcs(ch)
                P.DCS_ESC -> handleDcsEsc(ch)
            }
            i++
        }
    }

    private fun handleGround(ch: Char) {
        when (ch) {
            ESC -> {
                pstate = P.ESC
                paramBuf.setLength(0)
                csiPrivate = ' '
                csiIntermediate = ' '
            }
            '\r' -> { cursorCol = 0; pendingWrap = false }
            '\n', '', '' -> lineFeed()
            '\b' -> {
                if (cursorCol > 0) cursorCol--
                pendingWrap = false
            }
            '\t' -> {
                cursorCol = min(((cursorCol / 8) + 1) * 8, screenCols - 1)
                pendingWrap = false
            }
            '' -> Unit // BEL
            '', '' -> Unit // SO/SI — ignore
            else -> if (ch.code >= 0x20) writeChar(ch.code)
        }
    }

    private fun handleEsc(ch: Char) {
        when (ch) {
            '[' -> { pstate = P.CSI; paramBuf.setLength(0) }
            ']' -> { pstate = P.OSC; oscBuf.setLength(0) }
            'P' -> { pstate = P.DCS; paramBuf.setLength(0) }
            '(', ')', '*', '+' -> pstate = P.CHARSET
            '7' -> { saveCursor(); pstate = P.GROUND }
            '8' -> { restoreCursor(); pstate = P.GROUND }
            'D' -> { lineFeed(); pstate = P.GROUND }
            'E' -> { cursorCol = 0; lineFeed(); pstate = P.GROUND }
            'M' -> { reverseIndex(); pstate = P.GROUND }
            'c' -> { fullReset(); pstate = P.GROUND }
            '=' , '>' -> pstate = P.GROUND // keypad modes — ignore
            '\\' -> pstate = P.GROUND // stray ST
            else -> pstate = P.GROUND
        }
    }

    private fun handleCsi(ch: Char) {
        when {
            ch == '?' || ch == '>' || ch == '<' || ch == '=' -> {
                if (paramBuf.isEmpty()) csiPrivate = ch else paramBuf.append(ch)
            }
            ch in '0'..'9' || ch == ';' || ch == ':' -> paramBuf.append(ch)
            ch == ' ' || ch == '!' || ch == '"' || ch == '$' || ch == '\'' -> csiIntermediate = ch
            ch.code in 0x40..0x7E -> {
                dispatchCsi(ch)
                pstate = P.GROUND
            }
            else -> pstate = P.GROUND
        }
    }

    private fun handleOsc(ch: Char) {
        when (ch) {
            '' -> { applyOsc(oscBuf.toString()); pstate = P.GROUND }
            ESC -> pstate = P.OSC_ESC
            else -> oscBuf.append(ch)
        }
    }

    private fun handleOscEsc(ch: Char) {
        // ESC \  in OSC terminates the sequence (ST). Anything else aborts.
        applyOsc(oscBuf.toString())
        pstate = P.GROUND
        if (ch != '\\') handleGround(ch)
    }

    private fun handleDcs(ch: Char) {
        if (ch == '') pstate = P.GROUND
        else if (ch == ESC) pstate = P.DCS_ESC
    }

    private fun handleDcsEsc(ch: Char) {
        pstate = P.GROUND
        if (ch != '\\') handleGround(ch)
    }

    private fun applyOsc(@Suppress("UNUSED_PARAMETER") payload: String) {
        // OSC 0/1/2 (title), 4/10/11 (color queries), etc. — accepted and discarded.
    }

    // =========================================================================
    // CSI dispatch
    // =========================================================================

    private fun parseParams(): IntArray {
        if (paramBuf.isEmpty()) return IntArray(0)
        val parts = paramBuf.toString().split(';')
        val result = IntArray(parts.size)
        for (i in parts.indices) {
            val v = parts[i].substringBefore(':')
            result[i] = v.toIntOrNull() ?: 0
        }
        return result
    }

    private fun param(args: IntArray, idx: Int, default: Int = 1): Int {
        val v = args.getOrNull(idx) ?: return default
        return if (v == 0) default else v
    }

    private fun dispatchCsi(finalByte: Char) {
        val args = parseParams()
        if (csiPrivate == '?') {
            when (finalByte) {
                'h' -> args.forEach { setPrivateMode(it, true) }
                'l' -> args.forEach { setPrivateMode(it, false) }
            }
            return
        }
        if (csiPrivate == '>' || csiPrivate == '<' || csiPrivate == '=') {
            // Secondary device attrs etc. — ignore
            return
        }
        when (finalByte) {
            '@' -> insertChars(param(args, 0))
            'A' -> { cursorRow = max(scrollTop, cursorRow - param(args, 0)); pendingWrap = false }
            'B' -> { cursorRow = min(scrollBottom, cursorRow + param(args, 0)); pendingWrap = false }
            'C' -> { cursorCol = min(screenCols - 1, cursorCol + param(args, 0)); pendingWrap = false }
            'D' -> { cursorCol = max(0, cursorCol - param(args, 0)); pendingWrap = false }
            'E' -> { cursorRow = min(scrollBottom, cursorRow + param(args, 0)); cursorCol = 0; pendingWrap = false }
            'F' -> { cursorRow = max(scrollTop, cursorRow - param(args, 0)); cursorCol = 0; pendingWrap = false }
            'G', '`' -> { cursorCol = (param(args, 0) - 1).coerceIn(0, screenCols - 1); pendingWrap = false }
            'H', 'f' -> {
                val r = param(args, 0) - 1
                val c = param(args, 1) - 1
                val baseRow = if (originMode) scrollTop else 0
                cursorRow = (baseRow + r).coerceIn(0, screenRows - 1)
                cursorCol = c.coerceIn(0, screenCols - 1)
                pendingWrap = false
            }
            'I' -> repeat(param(args, 0)) {
                cursorCol = min(((cursorCol / 8) + 1) * 8, screenCols - 1)
            }
            'J' -> eraseInDisplay(args.getOrNull(0) ?: 0)
            'K' -> eraseInLine(args.getOrNull(0) ?: 0)
            'L' -> insertLines(param(args, 0))
            'M' -> deleteLines(param(args, 0))
            'P' -> deleteChars(param(args, 0))
            'S' -> repeat(param(args, 0)) { scrollRegionUp(1) }
            'T' -> repeat(param(args, 0)) { scrollRegionDown(1) }
            'X' -> eraseChars(param(args, 0))
            'Z' -> repeat(param(args, 0)) {
                cursorCol = max(0, ((cursorCol - 1) / 8) * 8)
            }
            'd' -> { cursorRow = (param(args, 0) - 1).coerceIn(0, screenRows - 1); pendingWrap = false }
            'h' -> args.forEach { setMode(it, true) }
            'l' -> args.forEach { setMode(it, false) }
            'm' -> sgr(args)
            'n' -> deviceStatusReport(args.getOrNull(0) ?: 0)
            'r' -> {
                val top = (args.getOrNull(0) ?: 1) - 1
                val bot = (args.getOrNull(1)?.takeIf { it != 0 } ?: screenRows) - 1
                if (top < bot && top >= 0 && bot < screenRows) {
                    scrollTop = top
                    scrollBottom = bot
                } else {
                    scrollTop = 0
                    scrollBottom = screenRows - 1
                }
                cursorRow = if (originMode) scrollTop else 0
                cursorCol = 0
                pendingWrap = false
            }
            's' -> saveCursor()
            'u' -> restoreCursor()
            't' -> Unit // window manipulation — ignore
            'c' -> onKeyListener?.invoke("[?1;2c") // primary device attrs (VT100)
            else -> Unit
        }
    }

    private fun deviceStatusReport(code: Int) {
        when (code) {
            5 -> onKeyListener?.invoke("[0n")
            6 -> {
                val r = (if (originMode) cursorRow - scrollTop else cursorRow) + 1
                val c = cursorCol + 1
                onKeyListener?.invoke("[$r;${c}R")
            }
        }
    }

    // =========================================================================
    // Modes
    // =========================================================================

    private fun setMode(code: Int, on: Boolean) {
        when (code) {
            4 -> insertMode = on
            20 -> Unit // LNM — ignore
        }
    }

    private fun setPrivateMode(code: Int, on: Boolean) {
        when (code) {
            1 -> applicationCursorKeys = on
            3 -> Unit // 80/132 columns — ignore
            5 -> Unit // reverse video — ignore
            6 -> { originMode = on; cursorRow = if (on) scrollTop else 0; cursorCol = 0 }
            7 -> wrapMode = on
            12 -> Unit // cursor blink
            25 -> cursorVisible = on
            47, 1047 -> switchScreen(on, clearOnEnter = on, saveCursorOnSwitch = false)
            1048 -> if (on) saveCursor() else restoreCursor()
            1049 -> switchScreen(on, clearOnEnter = on, saveCursorOnSwitch = true)
            2004 -> bracketedPaste = on
            1000, 1002, 1003, 1004, 1005, 1006, 1015 -> Unit // mouse — ignore
            else -> Unit
        }
    }

    private fun switchScreen(toAlt: Boolean, clearOnEnter: Boolean, saveCursorOnSwitch: Boolean) {
        if (toAlt && !usingAlt) {
            if (saveCursorOnSwitch) savedCursorMain = currentCursor()
            usingAlt = true
            activeScreen = altScreen
            if (clearOnEnter) {
                for (r in 0 until screenRows) blankLine(activeScreen[r])
                cursorRow = 0
                cursorCol = 0
                pendingWrap = false
            }
            scrollTop = 0
            scrollBottom = screenRows - 1
            viewOffset = 0
        } else if (!toAlt && usingAlt) {
            usingAlt = false
            activeScreen = mainScreen
            if (saveCursorOnSwitch) restoreCursorFrom(savedCursorMain)
            scrollTop = 0
            scrollBottom = screenRows - 1
            viewOffset = 0
        }
    }

    private fun currentCursor() = SavedCursor(
        cursorRow, cursorCol, curFg, curBg, curBold, curUnderline, curReverse, originMode
    )

    private fun saveCursor() {
        if (usingAlt) savedCursorAlt = currentCursor()
        else savedCursorMain = currentCursor()
    }

    private fun restoreCursor() {
        restoreCursorFrom(if (usingAlt) savedCursorAlt else savedCursorMain)
    }

    private fun restoreCursorFrom(s: SavedCursor) {
        cursorRow = s.row.coerceIn(0, screenRows - 1)
        cursorCol = s.col.coerceIn(0, screenCols - 1)
        curFg = s.fg
        curBg = s.bg
        curBold = s.bold
        curUnderline = s.underline
        curReverse = s.reverse
        originMode = s.originMode
        pendingWrap = false
    }

    private fun fullReset() {
        usingAlt = false
        activeScreen = mainScreen
        for (r in 0 until screenRows) {
            blankLine(mainScreen[r])
            blankLine(altScreen[r])
        }
        cursorRow = 0; cursorCol = 0; pendingWrap = false
        scrollTop = 0; scrollBottom = screenRows - 1
        cursorVisible = true; applicationCursorKeys = false; bracketedPaste = false
        wrapMode = true; originMode = false; insertMode = false
        curFg = DEFAULT_FG; curBg = DEFAULT_BG
        curBold = false; curUnderline = false; curReverse = false; curDim = false
        viewOffset = 0
    }

    // =========================================================================
    // SGR
    // =========================================================================

    private fun sgr(args: IntArray) {
        if (args.isEmpty()) { resetSgr(); return }
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when (a) {
                0 -> resetSgr()
                1 -> curBold = true
                2 -> curDim = true
                4 -> curUnderline = true
                7 -> curReverse = true
                22 -> { curBold = false; curDim = false }
                24 -> curUnderline = false
                27 -> curReverse = false
                in 30..37 -> curFg = ANSI[a - 30]
                38 -> {
                    if (i + 1 < args.size) {
                        when (args[i + 1]) {
                            5 -> if (i + 2 < args.size) { curFg = color256(args[i + 2]); i += 2 }
                            2 -> if (i + 4 < args.size) {
                                curFg = Color.rgb(
                                    args[i + 2].coerceIn(0, 255),
                                    args[i + 3].coerceIn(0, 255),
                                    args[i + 4].coerceIn(0, 255)
                                )
                                i += 4
                            }
                        }
                    }
                }
                39 -> curFg = DEFAULT_FG
                in 40..47 -> curBg = ANSI[a - 40]
                48 -> {
                    if (i + 1 < args.size) {
                        when (args[i + 1]) {
                            5 -> if (i + 2 < args.size) { curBg = color256(args[i + 2]); i += 2 }
                            2 -> if (i + 4 < args.size) {
                                curBg = Color.rgb(
                                    args[i + 2].coerceIn(0, 255),
                                    args[i + 3].coerceIn(0, 255),
                                    args[i + 4].coerceIn(0, 255)
                                )
                                i += 4
                            }
                        }
                    }
                }
                49 -> curBg = DEFAULT_BG
                in 90..97 -> curFg = ANSI[a - 90 + 8]
                in 100..107 -> curBg = ANSI[a - 100 + 8]
            }
            i++
        }
    }

    private fun resetSgr() {
        curFg = DEFAULT_FG
        curBg = DEFAULT_BG
        curBold = false
        curUnderline = false
        curReverse = false
        curDim = false
    }

    private fun color256(code: Int): Int {
        return when {
            code < 16 -> ANSI[code]
            code in 16..231 -> {
                val n = code - 16
                val r = (n / 36) % 6
                val g = (n / 6) % 6
                val b = n % 6
                Color.rgb(steps6(r), steps6(g), steps6(b))
            }
            code in 232..255 -> {
                val gray = 8 + (code - 232) * 10
                Color.rgb(gray, gray, gray)
            }
            else -> DEFAULT_FG
        }
    }

    private fun steps6(i: Int): Int = if (i == 0) 0 else 55 + i * 40

    // =========================================================================
    // Character output and scroll mechanics
    // =========================================================================

    private fun writeChar(codepoint: Int) {
        if (pendingWrap && wrapMode) {
            cursorCol = 0
            lineFeed()
        }
        pendingWrap = false

        val line = activeScreen[cursorRow]
        ensureLineWidth(line, cursorCol + 1)

        if (insertMode) {
            ensureLineWidth(line, screenCols)
            val cells = line.cells
            for (i in screenCols - 1 downTo cursorCol + 1) {
                cells[i] = cells[i - 1]
            }
        }

        line.cells[cursorCol] = Cell(
            codepoint, curFg, curBg, curBold, curUnderline, curReverse
        )

        if (cursorCol >= screenCols - 1) {
            pendingWrap = true
        } else {
            cursorCol++
        }
    }

    private fun lineFeed() {
        pendingWrap = false
        if (cursorRow == scrollBottom) {
            scrollRegionUp(1)
        } else if (cursorRow < screenRows - 1) {
            cursorRow++
        }
    }

    private fun reverseIndex() {
        pendingWrap = false
        if (cursorRow == scrollTop) {
            scrollRegionDown(1)
        } else if (cursorRow > 0) {
            cursorRow--
        }
    }

    private fun scrollRegionUp(n: Int) {
        val fullRegion = scrollTop == 0 && scrollBottom == screenRows - 1
        for (k in 0 until n) {
            val first = activeScreen[scrollTop]
            if (!usingAlt && fullRegion) {
                scrollback.addLast(first)
                while (scrollback.size > SCROLLBACK_MAX) scrollback.removeFirst()
            }
            for (r in scrollTop until scrollBottom) {
                activeScreen[r] = activeScreen[r + 1]
            }
            activeScreen[scrollBottom] = newBlankLine(screenCols)
        }
        if (viewOffset > 0) {
            viewOffset = min(viewOffset + n, scrollback.size)
        }
    }

    private fun scrollRegionDown(n: Int) {
        for (k in 0 until n) {
            for (r in scrollBottom downTo scrollTop + 1) {
                activeScreen[r] = activeScreen[r - 1]
            }
            activeScreen[scrollTop] = newBlankLine(screenCols)
        }
    }

    private fun insertLines(n: Int) {
        if (cursorRow < scrollTop || cursorRow > scrollBottom) return
        val count = min(n, scrollBottom - cursorRow + 1)
        for (k in 0 until count) {
            for (r in scrollBottom downTo cursorRow + 1) {
                activeScreen[r] = activeScreen[r - 1]
            }
            activeScreen[cursorRow] = newBlankLine(screenCols)
        }
        cursorCol = 0
        pendingWrap = false
    }

    private fun deleteLines(n: Int) {
        if (cursorRow < scrollTop || cursorRow > scrollBottom) return
        val count = min(n, scrollBottom - cursorRow + 1)
        for (k in 0 until count) {
            for (r in cursorRow until scrollBottom) {
                activeScreen[r] = activeScreen[r + 1]
            }
            activeScreen[scrollBottom] = newBlankLine(screenCols)
        }
        cursorCol = 0
        pendingWrap = false
    }

    private fun insertChars(n: Int) {
        val line = activeScreen[cursorRow]
        ensureLineWidth(line, screenCols)
        val count = min(n, screenCols - cursorCol)
        for (i in screenCols - 1 downTo cursorCol + count) {
            line.cells[i] = line.cells[i - count]
        }
        for (i in cursorCol until cursorCol + count) {
            line.cells[i] = blankCell()
        }
    }

    private fun deleteChars(n: Int) {
        val line = activeScreen[cursorRow]
        ensureLineWidth(line, screenCols)
        val count = min(n, screenCols - cursorCol)
        for (i in cursorCol until screenCols - count) {
            line.cells[i] = line.cells[i + count]
        }
        for (i in screenCols - count until screenCols) {
            line.cells[i] = blankCell()
        }
    }

    private fun eraseChars(n: Int) {
        val line = activeScreen[cursorRow]
        ensureLineWidth(line, cursorCol + n)
        val end = min(cursorCol + n, screenCols)
        for (i in cursorCol until end) line.cells[i] = blankCell()
    }

    private fun eraseInDisplay(mode: Int) {
        when (mode) {
            0 -> {
                val line = activeScreen[cursorRow]
                ensureLineWidth(line, screenCols)
                for (i in cursorCol until screenCols) line.cells[i] = blankCell()
                for (r in cursorRow + 1 until screenRows) blankLine(activeScreen[r])
            }
            1 -> {
                for (r in 0 until cursorRow) blankLine(activeScreen[r])
                val line = activeScreen[cursorRow]
                ensureLineWidth(line, cursorCol + 1)
                for (i in 0..min(cursorCol, screenCols - 1)) line.cells[i] = blankCell()
            }
            2 -> for (r in 0 until screenRows) blankLine(activeScreen[r])
            3 -> { scrollback.clear(); viewOffset = 0 }
        }
    }

    private fun eraseInLine(mode: Int) {
        val line = activeScreen[cursorRow]
        ensureLineWidth(line, screenCols)
        when (mode) {
            0 -> for (i in cursorCol until screenCols) line.cells[i] = blankCell()
            1 -> for (i in 0..min(cursorCol, screenCols - 1)) line.cells[i] = blankCell()
            2 -> for (i in 0 until screenCols) line.cells[i] = blankCell()
        }
    }

    private fun ensureLineWidth(line: Line, width: Int) {
        // Padding for cells the program hasn't written yet uses default colors so
        // we don't paint stray background blocks when the cursor jumps ahead.
        while (line.cells.size < width) line.cells.add(Cell.BLANK)
    }

    private fun blankLine(line: Line) {
        line.cells.clear()
        for (i in 0 until screenCols) line.cells.add(blankCell())
    }

    private fun blankCell(): Cell = Cell(SPACE, DEFAULT_FG, curBg, false, false, false)

    private fun newBlankLine(cols: Int): Line {
        val line = Line()
        val n = cols.coerceAtLeast(0)
        for (i in 0 until n) line.cells.add(blankCell())
        return line
    }

    private fun makeBlankScreen(rows: Int, cols: Int): Array<Line> {
        return Array(rows) { newBlankLine(cols) }
    }

    // =========================================================================
    // Scroll viewport
    // =========================================================================

    private fun scrollByLines(delta: Int) {
        val maxOff = scrollback.size
        val newOff = (viewOffset + delta).coerceIn(0, maxOff)
        if (newOff != viewOffset) {
            viewOffset = newOff
            invalidate()
        }
    }

    // =========================================================================
    // Input
    // =========================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return gestureDetector.onTouchEvent(event) || super.onTouchEvent(event)
    }

    private fun showSoftKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                as? android.view.inputmethod.InputMethodManager
        imm?.showSoftInput(this, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = EditorInfo.TYPE_CLASS_TEXT or
            EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_ACTION_NONE
        return TerminalInputConnection(this, true)
    }

    private fun emit(s: String) {
        snapToBottom()
        onKeyListener?.invoke(s)
    }

    private inner class TerminalInputConnection(
        targetView: View, fullEditor: Boolean
    ) : BaseInputConnection(targetView, fullEditor) {

        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            text?.let { emit(it.toString()) }
            return true
        }

        override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
            text?.let { emit(it.toString()) }
            return true
        }

        override fun finishComposingText(): Boolean = true

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (beforeLength > 0) emit("".repeat(beforeLength))
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_ENTER -> { emit("\r"); return true }
                    KeyEvent.KEYCODE_DEL -> { emit(""); return true }
                    KeyEvent.KEYCODE_FORWARD_DEL -> { emit("[3~"); return true }
                    KeyEvent.KEYCODE_ESCAPE -> { emit(""); return true }
                    KeyEvent.KEYCODE_TAB -> { emit("\t"); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { emit(keyForArrow('A')); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { emit(keyForArrow('B')); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { emit(keyForArrow('C')); return true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { emit(keyForArrow('D')); return true }
                    KeyEvent.KEYCODE_MOVE_HOME -> { emit("[H"); return true }
                    KeyEvent.KEYCODE_MOVE_END -> { emit("[F"); return true }
                    KeyEvent.KEYCODE_PAGE_UP -> { emit("[5~"); return true }
                    KeyEvent.KEYCODE_PAGE_DOWN -> { emit("[6~"); return true }
                }
                if (event.isCtrlPressed) {
                    val unicode = event.getUnicodeChar(event.metaState and KeyEvent.META_CTRL_ON.inv())
                    if (unicode in 'a'.code..'z'.code) {
                        emit((unicode - 'a'.code + 1).toChar().toString())
                        return true
                    }
                    if (unicode in 'A'.code..'Z'.code) {
                        emit((unicode - 'A'.code + 1).toChar().toString())
                        return true
                    }
                }
            }
            return super.sendKeyEvent(event)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(cursorBlinkRunnable)
    }

    // =========================================================================
    // Data classes
    // =========================================================================

    data class Cell(
        val ch: Int = SPACE,
        val fg: Int = DEFAULT_FG,
        val bg: Int = DEFAULT_BG,
        val bold: Boolean = false,
        val underline: Boolean = false,
        val reverse: Boolean = false
    ) {
        companion object {
            val BLANK = Cell()
        }
    }

    class Line {
        val cells: MutableList<Cell> = mutableListOf()
    }

    companion object {
        private const val SCROLLBACK_MAX = 5000
        private const val SPACE = 0x20
        private const val ESC = ''
        private val DEFAULT_FG = Color.parseColor("#d4d4d4")
        private val DEFAULT_BG = Color.parseColor("#1e1e1e")
        private val CURSOR_COLOR = Color.parseColor("#4ec9b0")
        private val ANSI = intArrayOf(
            Color.parseColor("#000000"),
            Color.parseColor("#cd3131"),
            Color.parseColor("#0dbc79"),
            Color.parseColor("#e5e510"),
            Color.parseColor("#2472c8"),
            Color.parseColor("#bc3fbc"),
            Color.parseColor("#11a8cd"),
            Color.parseColor("#e5e5e5"),
            Color.parseColor("#666666"),
            Color.parseColor("#f14c4c"),
            Color.parseColor("#23d18b"),
            Color.parseColor("#f5f543"),
            Color.parseColor("#3b8eea"),
            Color.parseColor("#d670d6"),
            Color.parseColor("#29b8db"),
            Color.parseColor("#ffffff")
        )
    }
}
