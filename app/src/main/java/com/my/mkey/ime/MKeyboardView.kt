package com.my.mkey.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.my.mkey.keyboard.CaseMode
import com.my.mkey.keyboard.Direction
import com.my.mkey.keyboard.GestureInterpreter
import com.my.mkey.keyboard.KeyAction
import com.my.mkey.keyboard.KeyActionType
import com.my.mkey.keyboard.KeySpec
import com.my.mkey.keyboard.KeyboardLanguage
import com.my.mkey.keyboard.KeyboardLayer
import com.my.mkey.keyboard.KeyboardLayouts
import com.my.mkey.keyboard.LanguageLoopTracker
import kotlin.math.hypot
import kotlin.math.min

class MKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    interface Listener {
        fun onKeyAction(action: KeyAction)
        fun onToggleLayer()
        fun onLanguageLoop()
        fun onPaste()
        fun onCopy()
        fun onBackspace()
        fun onEnter()
        fun onSpace()
        fun onShowImePicker()
    }

    private enum class TargetType {
        KEY,
        MODE,
        BACKSPACE,
        ENTER,
        SPACE,
        IME_PICKER,
    }

    private data class HitTarget(
        val type: TargetType,
        val bounds: RectF,
        val key: KeySpec? = null,
    )

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val gestureInterpreter = GestureInterpreter()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textBounds = Rect()
    private val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val tracePath = Path()
    private val tracePoints = mutableListOf<PointF>()
    private val targets = mutableListOf<HitTarget>()
    private val languageLoopTracker = LanguageLoopTracker()

    private var preferences = KeyboardPreferences(context)
    private var language = preferences.language
    private var layer = KeyboardLayer.LETTERS
    private var caseMode = CaseMode.LOWER
    private var editorActionLabel = "↵"
    private var imeSwitcherVisible = false

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var activeTarget: HitTarget? = null
    private var activeDirection: Direction? = null
    private var downX = 0f
    private var downY = 0f
    private var maxDistance = 0f
    private var centerLetterBounds: RectF? = null
    private var backspaceRepeated = false
    private var backspaceStartedAt = 0L
    private var spaceLongPressed = false

    // Lowercase glyphs have a larger visual variation in the default typeface.
    // Keeping the scale here makes the visual adjustment easy to tune without
    // changing the key geometry or the touch targets.
    private val lowercaseLetterScale = 0.88f

    // Keep the bottom row clear of the system navigation controls.
    private val navigationClearance = dp(24f).toInt()

    private val isLandscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private val backspaceRunnable = object : Runnable {
        override fun run() {
            if (activeTarget?.type != TargetType.BACKSPACE) return
            backspaceRepeated = true
            listener?.onBackspace()
            val elapsed = SystemClock.uptimeMillis() - backspaceStartedAt
            postDelayed(this, if (elapsed < 1_500L) 100L else 50L)
        }
    }

    private val spaceLongPressRunnable = Runnable {
        if (activeTarget?.type == TargetType.SPACE && maxDistance < activeDeadZone()) {
            spaceLongPressed = true
            listener?.onShowImePicker()
            invalidate()
        }
    }

    init {
        isFocusable = true
        isClickable = true
        contentDescription = "Жестовая клавиатура MKeyboard"
        setBackgroundColor(preferences.backgroundColor)
    }

    fun updateState(
        language: KeyboardLanguage,
        layer: KeyboardLayer,
        caseMode: CaseMode,
    ) {
        this.language = language
        this.layer = layer
        this.caseMode = caseMode
        rebuildGeometry(width, height)
        invalidate()
    }

    fun updateEditorAction(label: String) {
        editorActionLabel = label
        invalidate()
    }

    fun setImeSwitcherVisible(visible: Boolean) {
        if (imeSwitcherVisible == visible) return
        imeSwitcherVisible = visible
        rebuildGeometry(width, height)
        invalidate()
    }

    fun reloadPreferences() {
        preferences = KeyboardPreferences(context)
        setBackgroundColor(preferences.backgroundColor)
        invalidate()
    }

    fun cancelActiveInput() {
        removeCallbacks(backspaceRunnable)
        removeCallbacks(spaceLongPressRunnable)
        clearGesture()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val desiredHeight = dp(if (isLandscape) 238f else 326f).toInt() + navigationClearance
        val measuredHeight = resolveSize(desiredHeight, heightMeasureSpec)
        setMeasuredDimension(width, measuredHeight)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        rebuildGeometry(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (target in targets) {
            when (target.type) {
                TargetType.KEY -> drawCharacterKey(canvas, target)
                TargetType.MODE -> drawModeKey(canvas, target)
                TargetType.BACKSPACE -> drawUtilityKey(canvas, target, "⌫")
                TargetType.ENTER -> drawUtilityKey(canvas, target, editorActionLabel)
                TargetType.SPACE -> drawUtilityKey(canvas, target, "")
                TargetType.IME_PICKER -> drawUtilityKey(canvas, target, "⌨")
            }
        }
        drawTrace(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return handleDown(event)
            MotionEvent.ACTION_MOVE -> handleMove(event)
            MotionEvent.ACTION_UP -> {
                handleUp(event.x, event.y)
                performClick()
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    handleUp(event.getX(event.actionIndex), event.getY(event.actionIndex))
                }
            }
            MotionEvent.ACTION_CANCEL -> cancelActiveInput()
        }
        return activeTarget != null
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        cancelActiveInput()
        super.onDetachedFromWindow()
    }

    private fun handleDown(event: MotionEvent): Boolean {
        val target = targets.lastOrNull { it.bounds.contains(event.x, event.y) } ?: return false
        parent?.requestDisallowInterceptTouchEvent(true)
        activePointerId = event.getPointerId(0)
        activeTarget = target
        activeDirection = null
        downX = event.x
        downY = event.y
        maxDistance = 0f
        languageLoopTracker.reset()
        tracePath.reset()
        tracePath.moveTo(event.x, event.y)
        tracePoints.clear()
        tracePoints += PointF(event.x, event.y)
        backspaceRepeated = false
        spaceLongPressed = false

        when (target.type) {
            TargetType.BACKSPACE -> {
                backspaceStartedAt = SystemClock.uptimeMillis()
                postDelayed(backspaceRunnable, 400L)
            }
            TargetType.SPACE -> postDelayed(spaceLongPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
            else -> Unit
        }
        invalidate()
        return true
    }

    private fun handleMove(event: MotionEvent) {
        val pointerIndex = event.findPointerIndex(activePointerId)
        if (pointerIndex < 0 || activeTarget == null) return

        for (historyIndex in 0 until event.historySize) {
            processMovePoint(
                event.getHistoricalX(pointerIndex, historyIndex),
                event.getHistoricalY(pointerIndex, historyIndex),
            )
        }
        processMovePoint(event.getX(pointerIndex), event.getY(pointerIndex))
        invalidate()
    }

    private fun processMovePoint(x: Float, y: Float) {
        val distance = hypot(x - downX, y - downY)
        maxDistance = maxOf(maxDistance, distance)

        val previousPoint = tracePoints.lastOrNull()
        if (previousPoint == null || hypot(x - previousPoint.x, y - previousPoint.y) >= dp(2f)) {
            tracePath.lineTo(x, y)
            tracePoints += PointF(x, y)
        }

        when (activeTarget?.type) {
            TargetType.KEY -> {
                activeDirection = gestureInterpreter.classify(
                    deltaX = x - downX,
                    deltaY = y - downY,
                    deadZonePx = activeDeadZone(),
                    previous = activeDirection,
                )
            }
            TargetType.MODE -> {
                activeDirection = gestureInterpreter.classify(
                    deltaX = x - downX,
                    deltaY = y - downY,
                    deadZonePx = activeDeadZone(),
                    previous = activeDirection,
                )
                updateLanguageLoop(x, y)
            }
            TargetType.SPACE -> if (distance >= activeDeadZone()) removeCallbacks(spaceLongPressRunnable)
            else -> Unit
        }
    }

    private fun handleUp(x: Float, y: Float) {
        val target = activeTarget ?: return
        removeCallbacks(backspaceRunnable)
        removeCallbacks(spaceLongPressRunnable)

        when (target.type) {
            TargetType.KEY -> {
                val action = if (maxDistance < activeDeadZone()) {
                    target.key?.center
                } else {
                    activeDirection?.let { target.key?.directions?.get(it) }
                }
                if (action != null) listener?.onKeyAction(action)
            }
            TargetType.MODE -> {
                if (languageLoopTracker.isComplete(target.bounds.contains(x, y))) {
                    listener?.onLanguageLoop()
                } else if (activeDirection == Direction.NORTH) {
                    listener?.onPaste()
                } else if (activeDirection == Direction.SOUTH) {
                    listener?.onCopy()
                } else if (maxDistance < activeDeadZone() && target.bounds.contains(x, y)) {
                    listener?.onToggleLayer()
                }
            }
            TargetType.BACKSPACE -> if (!backspaceRepeated) listener?.onBackspace()
            TargetType.ENTER -> listener?.onEnter()
            TargetType.SPACE -> {
                if (!spaceLongPressed && maxDistance < activeDeadZone()) {
                    listener?.onSpace()
                }
            }
            TargetType.IME_PICKER -> listener?.onShowImePicker()
        }
        clearGesture()
    }

    private fun updateLanguageLoop(x: Float, y: Float) {
        if (layer != KeyboardLayer.LETTERS && !isLandscape) return
        val center = centerLetterBounds ?: return
        val mode = activeTarget?.bounds ?: return
        languageLoopTracker.update(
            isInsideCenter = center.contains(x, y),
            isInsideStart = mode.contains(x, y),
        )
    }

    private fun clearGesture() {
        activePointerId = MotionEvent.INVALID_POINTER_ID
        activeTarget = null
        activeDirection = null
        languageLoopTracker.reset()
        maxDistance = 0f
        tracePath.reset()
        tracePoints.clear()
        backspaceRepeated = false
        spaceLongPressed = false
        invalidate()
    }

    private fun activeDeadZone(): Float {
        val bounds = activeTarget?.bounds ?: return dp(24f)
        return maxOf(dp(24f), min(bounds.width(), bounds.height()) * preferences.gestureThresholdFraction)
    }

    private fun rebuildGeometry(viewWidth: Int, viewHeight: Int) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        targets.clear()
        centerLetterBounds = null
        val keyboardHeight = (viewHeight - navigationClearance).coerceAtLeast(0)
        if (keyboardHeight == 0) return
        if (isLandscape) {
            buildLandscapeGeometry(viewWidth.toFloat(), keyboardHeight.toFloat())
        } else {
            buildPortraitGeometry(viewWidth.toFloat(), keyboardHeight.toFloat())
        }
    }

    private fun buildPortraitGeometry(viewWidth: Float, viewHeight: Float) {
        val gap = dp(3f)
        val outer = dp(2f)
        val utilityWidth = maxOf(dp(72f), viewWidth * 0.235f)
        val gridLeft = outer
        val gridRight = viewWidth - outer - utilityWidth - gap
        val utilityLeft = gridRight + gap
        val utilityRight = viewWidth - outer
        val rowHeight = (viewHeight - outer * 2f - gap * 3f) / 4f

        fun rowRect(left: Float, right: Float, row: Int): RectF {
            val top = outer + row * (rowHeight + gap)
            return RectF(left, top, right, top + rowHeight)
        }

        val shownLayout = if (layer == KeyboardLayer.LETTERS) {
            KeyboardLayouts.letters(language)
        } else {
            KeyboardLayouts.numbers
        }
        addThreeByThree(shownLayout.keys.take(9), gridLeft, gridRight, outer, rowHeight, gap)

        if (layer == KeyboardLayer.LETTERS) {
            val space = rowRect(gridLeft, gridRight, 3)
            targets += HitTarget(TargetType.SPACE, space)
            centerLetterBounds = targets.firstOrNull { it.key?.id == centerKeyId() }?.bounds
        } else {
            val colWidth = (gridRight - gridLeft - gap * 2f) / 3f
            val zeroRight = gridLeft + colWidth * 2f + gap
            targets += HitTarget(TargetType.KEY, rowRect(gridLeft, zeroRight, 3), KeyboardLayouts.numbers.keys[9])
            targets += HitTarget(TargetType.SPACE, rowRect(zeroRight + gap, gridRight, 3))
        }

        if (imeSwitcherVisible) {
            targets += HitTarget(TargetType.IME_PICKER, rowRect(utilityLeft, utilityRight, 0))
        }
        targets += HitTarget(TargetType.MODE, rowRect(utilityLeft, utilityRight, 1))
        targets += HitTarget(TargetType.BACKSPACE, rowRect(utilityLeft, utilityRight, 2))
        targets += HitTarget(TargetType.ENTER, rowRect(utilityLeft, utilityRight, 3))
    }

    private fun buildLandscapeGeometry(viewWidth: Float, viewHeight: Float) {
        val gap = dp(3f)
        val outer = dp(2f)
        val utilityWidth = maxOf(dp(68f), viewWidth * 0.105f)
        val available = viewWidth - outer * 2f - utilityWidth - gap * 2f
        val letterWidth = available * 0.5f
        val numberWidth = available - letterWidth
        val letterLeft = outer
        val letterRight = letterLeft + letterWidth
        val utilityLeft = letterRight + gap
        val utilityRight = utilityLeft + utilityWidth
        val numberLeft = utilityRight + gap
        val numberRight = numberLeft + numberWidth
        val rowHeight = (viewHeight - outer * 2f - gap * 3f) / 4f

        fun rowRect(left: Float, right: Float, row: Int): RectF {
            val top = outer + row * (rowHeight + gap)
            return RectF(left, top, right, top + rowHeight)
        }

        addThreeByThree(
            KeyboardLayouts.letters(language).keys.take(9),
            letterLeft,
            letterRight,
            outer,
            rowHeight,
            gap,
        )
        targets += HitTarget(TargetType.SPACE, rowRect(letterLeft, letterRight, 3))
        centerLetterBounds = targets.firstOrNull { it.key?.id == centerKeyId() }?.bounds

        if (imeSwitcherVisible) {
            targets += HitTarget(TargetType.IME_PICKER, rowRect(utilityLeft, utilityRight, 0))
        }
        targets += HitTarget(TargetType.MODE, rowRect(utilityLeft, utilityRight, 1))
        targets += HitTarget(TargetType.BACKSPACE, rowRect(utilityLeft, utilityRight, 2))
        targets += HitTarget(TargetType.ENTER, rowRect(utilityLeft, utilityRight, 3))

        addThreeByThree(
            KeyboardLayouts.numbers.keys.take(9),
            numberLeft,
            numberRight,
            outer,
            rowHeight,
            gap,
        )
        val numberColWidth = (numberRight - numberLeft - gap * 2f) / 3f
        val zeroRight = numberLeft + numberColWidth * 2f + gap
        targets += HitTarget(TargetType.KEY, rowRect(numberLeft, zeroRight, 3), KeyboardLayouts.numbers.keys[9])
        targets += HitTarget(TargetType.SPACE, rowRect(zeroRight + gap, numberRight, 3))
    }

    private fun addThreeByThree(
        keys: List<KeySpec>,
        left: Float,
        right: Float,
        top: Float,
        rowHeight: Float,
        gap: Float,
    ) {
        val columnWidth = (right - left - gap * 2f) / 3f
        keys.forEachIndexed { index, key ->
            val row = index / 3
            val column = index % 3
            val keyLeft = left + column * (columnWidth + gap)
            val keyTop = top + row * (rowHeight + gap)
            targets += HitTarget(
                type = TargetType.KEY,
                bounds = RectF(keyLeft, keyTop, keyLeft + columnWidth, keyTop + rowHeight),
                key = key,
            )
        }
    }

    private fun drawCharacterKey(canvas: Canvas, target: HitTarget) {
        val key = target.key ?: return
        val bounds = target.bounds
        val isActive = activeTarget === target
        paint.style = Paint.Style.FILL
        paint.color = if (isActive) blend(preferences.keyColor, preferences.traceColor, 0.18f) else preferences.keyColor
        canvas.drawRoundRect(bounds, dp(12f), dp(12f), paint)

        val selectedAction = if (isActive) {
            if (activeDirection == null) key.center else key.directions[activeDirection]
        } else {
            null
        }

        drawAction(
            canvas = canvas,
            action = key.center,
            x = bounds.centerX(),
            y = bounds.centerY(),
            bounds = bounds,
            primary = true,
            selected = selectedAction == key.center,
        )
        key.directions.forEach { (direction, action) ->
            val point = directionPoint(bounds, direction)
            drawAction(
                canvas = canvas,
                action = action,
                x = point.x,
                y = point.y,
                bounds = bounds,
                primary = false,
                selected = selectedAction == action,
            )
        }
    }

    private fun drawUtilityKey(canvas: Canvas, target: HitTarget, label: String) {
        drawUtilityKeyBackground(canvas, target)
        if (label.isEmpty()) return

        paint.color = Color.rgb(90, 98, 110)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        paint.textSize = min(target.bounds.width(), target.bounds.height()) * 0.36f
        paint.style = Paint.Style.FILL
        drawCenteredText(canvas, label, target.bounds.centerX(), target.bounds.centerY(), paint)
    }

    private fun drawModeKey(canvas: Canvas, target: HitTarget) {
        drawUtilityKeyBackground(canvas, target)

        val bounds = target.bounds
        val minSide = min(bounds.width(), bounds.height())
        val iconSize = minSide * 0.25f
        val labelColor = Color.rgb(90, 98, 110)

        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        paint.textSize = minSide * 0.27f
        paint.style = Paint.Style.FILL
        paint.color = labelColor
        drawCenteredText(canvas, modeLabel(), bounds.centerX(), bounds.centerY(), paint)

        drawPasteIcon(
            canvas = canvas,
            centerX = bounds.centerX(),
            centerY = bounds.top + bounds.height() * 0.19f,
            size = iconSize,
            color = if (activeTarget === target && activeDirection == Direction.NORTH) Color.WHITE else labelColor,
        )
        drawCopyIcon(
            canvas = canvas,
            centerX = bounds.centerX(),
            centerY = bounds.bottom - bounds.height() * 0.19f,
            size = iconSize,
            color = if (activeTarget === target && activeDirection == Direction.SOUTH) Color.WHITE else labelColor,
        )
    }

    private fun drawUtilityKeyBackground(canvas: Canvas, target: HitTarget) {
        val isActive = activeTarget === target
        paint.style = Paint.Style.FILL
        paint.color = if (isActive) blend(preferences.utilityColor, preferences.traceColor, 0.24f) else preferences.utilityColor
        canvas.drawRoundRect(target.bounds, dp(12f), dp(12f), paint)
    }

    private fun drawPasteIcon(canvas: Canvas, centerX: Float, centerY: Float, size: Float, color: Int) {
        val stroke = maxOf(dp(1.2f), size * 0.09f)
        val sheetWidth = size * 0.44f
        val sheetHeight = size * 0.57f
        val offsetX = size * 0.09f
        val offsetY = size * 0.095f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeJoin = Paint.Join.MITER
        paint.color = color
        canvas.drawRect(
            centerX - offsetX - sheetWidth / 2f,
            centerY - offsetY - sheetHeight / 2f,
            centerX - offsetX + sheetWidth / 2f,
            centerY - offsetY + sheetHeight / 2f,
            paint,
        )
        canvas.drawRect(
            centerX + offsetX - sheetWidth / 2f,
            centerY + offsetY - sheetHeight / 2f,
            centerX + offsetX + sheetWidth / 2f,
            centerY + offsetY + sheetHeight / 2f,
            paint,
        )

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT
        paint.textSize = size * 0.42f
        drawCenteredText(canvas, "P", centerX, centerY + offsetY * 0.55f, paint)
    }

    private fun drawCopyIcon(canvas: Canvas, centerX: Float, centerY: Float, size: Float, color: Int) {
        val stroke = maxOf(dp(1.2f), size * 0.09f)
        val halfWidth = size * 0.31f
        val halfHeight = size * 0.38f
        val notchHalfWidth = size * 0.13f
        val notchDepth = size * 0.17f
        val path = Path().apply {
            moveTo(centerX - halfWidth, centerY - halfHeight)
            lineTo(centerX - notchHalfWidth, centerY - halfHeight)
            lineTo(centerX, centerY - halfHeight + notchDepth)
            lineTo(centerX + notchHalfWidth, centerY - halfHeight)
            lineTo(centerX + halfWidth, centerY - halfHeight)
            lineTo(centerX + halfWidth, centerY + halfHeight)
            lineTo(centerX - halfWidth, centerY + halfHeight)
            close()
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeJoin = Paint.Join.MITER
        paint.color = color
        canvas.drawPath(path, paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT
        paint.textSize = size * 0.19f
        drawCenteredText(canvas, "COPY", centerX, centerY + size * 0.12f, paint)
    }

    private fun drawAction(
        canvas: Canvas,
        action: KeyAction,
        x: Float,
        y: Float,
        bounds: RectF,
        primary: Boolean,
        selected: Boolean,
    ) {
        val minSide = min(bounds.width(), bounds.height())
        if (selected) {
            paint.color = withAlpha(preferences.traceColor, 150)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(x, y, minSide * if (primary) 0.25f else 0.17f, paint)
        }

        val label = when (action.type) {
            KeyActionType.TEXT -> displayText(action)
            KeyActionType.SHIFT_UP -> "▲"
            KeyActionType.LOWERCASE -> "▼"
        }
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = if (primary) android.graphics.Typeface.DEFAULT else android.graphics.Typeface.DEFAULT_BOLD
        val baseTextSize = if (primary) {
            (minSide * 0.44f).coerceIn(sp(22f), sp(38f))
        } else {
            (minSide * 0.20f).coerceIn(sp(11f), sp(17f))
        }
        val isLowercaseLetter = action.isLetter && caseMode == CaseMode.LOWER
        val letterScale = if (isLowercaseLetter) {
            lowercaseLetterScale
        } else {
            1f
        }
        paint.textSize = baseTextSize * letterScale
        paint.color = when {
            selected -> Color.WHITE
            primary -> preferences.primaryColor
            action.type == KeyActionType.SHIFT_UP && caseMode != CaseMode.LOWER -> preferences.traceColor
            action.type == KeyActionType.LOWERCASE && caseMode == CaseMode.LOWER -> preferences.traceColor
            else -> preferences.secondaryColor
        }
        paint.style = Paint.Style.FILL
        if (isLowercaseLetter) {
            drawVisuallyCenteredText(canvas, label, x, y, paint)
        } else {
            drawCenteredText(canvas, label, x, y, paint)
        }

        if (action.type == KeyActionType.SHIFT_UP && caseMode == CaseMode.CAPS_LOCK) {
            paint.color = preferences.traceColor
            paint.strokeWidth = dp(2f)
            canvas.drawLine(x - minSide * 0.09f, y + minSide * 0.13f, x + minSide * 0.09f, y + minSide * 0.13f, paint)
        }
    }

    private fun drawTrace(canvas: Canvas) {
        if (activeTarget == null || tracePoints.size < 2) return
        tracePaint.color = withAlpha(preferences.traceColor, 145)
        tracePaint.strokeWidth = dp(13f)
        canvas.drawPath(tracePath, tracePaint)

        paint.style = Paint.Style.FILL
        tracePoints.forEachIndexed { index, point ->
            val alpha = (55 + 80f * index / tracePoints.lastIndex.coerceAtLeast(1)).toInt()
            paint.color = withAlpha(preferences.traceColor, alpha)
            canvas.drawCircle(point.x, point.y, dp(8f), paint)
        }
    }

    private fun directionPoint(bounds: RectF, direction: Direction): PointF {
        val left = bounds.left + bounds.width() * 0.16f
        val centerX = bounds.centerX()
        val right = bounds.right - bounds.width() * 0.16f
        val top = bounds.top + bounds.height() * 0.17f
        val centerY = bounds.centerY()
        val bottom = bounds.bottom - bounds.height() * 0.17f
        return when (direction) {
            Direction.NORTH -> PointF(centerX, top)
            Direction.NORTH_EAST -> PointF(right, top)
            Direction.EAST -> PointF(right, centerY)
            Direction.SOUTH_EAST -> PointF(right, bottom)
            Direction.SOUTH -> PointF(centerX, bottom)
            Direction.SOUTH_WEST -> PointF(left, bottom)
            Direction.WEST -> PointF(left, centerY)
            Direction.NORTH_WEST -> PointF(left, top)
        }
    }

    private fun displayText(action: KeyAction): String {
        if (!action.isLetter || caseMode == CaseMode.LOWER) return action.value
        return action.value.uppercase(
            if (language == KeyboardLanguage.RU) java.util.Locale.forLanguageTag("ru") else java.util.Locale.ENGLISH,
        )
    }

    private fun modeLabel(): String = when {
        isLandscape -> "123"
        layer == KeyboardLayer.LETTERS -> "123"
        else -> "ABC"
    }

    private fun centerKeyId(): String = if (language == KeyboardLanguage.RU) "о" else "o"

    private fun drawCenteredText(canvas: Canvas, text: String, centerX: Float, centerY: Float, textPaint: Paint) {
        val metrics = textPaint.fontMetrics
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, centerX, baseline, textPaint)
    }

    private fun drawVisuallyCenteredText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        centerY: Float,
        textPaint: Paint,
    ) {
        val originalTextAlign = textPaint.textAlign
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.getTextBounds(text, 0, text.length, textBounds)
        val originX = centerX - textBounds.exactCenterX()
        val baseline = centerY - textBounds.exactCenterY()
        canvas.drawText(text, originX, baseline, textPaint)
        textPaint.textAlign = originalTextAlign
    }

    private fun blend(first: Int, second: Int, ratio: Float): Int {
        val inverse = 1f - ratio
        return Color.rgb(
            (Color.red(first) * inverse + Color.red(second) * ratio).toInt(),
            (Color.green(first) * inverse + Color.green(second) * ratio).toInt(),
            (Color.blue(first) * inverse + Color.blue(second) * ratio).toInt(),
        )
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(
        alpha.coerceIn(0, 255),
        Color.red(color),
        Color.green(color),
        Color.blue(color),
    )

    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        resources.displayMetrics,
    )
}
