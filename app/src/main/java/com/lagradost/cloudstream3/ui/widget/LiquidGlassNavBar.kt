package com.lagradost.cloudstream3.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import com.lagradost.cloudstream3.utils.GlassHelper
import kotlin.math.abs

class LiquidGlassNavBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    enum class BackdropPipeline {
        DISABLED,
        GPU_LIQUID_RENDER_NODE,
        GPU_FROSTED_RENDER_NODE,
        CPU_FROSTED_BITMAP,
    }

    private val density = context.resources.displayMetrics.density
    private val defaultElevation = elevation
    private val windowBgColor: Int = resolveWindowBgColor(context)
    private val isLightTheme: Boolean = GlassHelper.isLightTheme(context)
    private val dockPalette: DockPalette = resolveDockPalette(isLightTheme)

    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dockPalette.tintPaintColor
        style = Paint.Style.FILL
    }

    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }

    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * density
    }

    private val fallbackGlassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dockPalette.fallbackGlassColor
        style = Paint.Style.FILL
    }

    // Pre-allocated geometry (Zero allocation in dispatchDraw)
    private val glassRect = RectF()
    private val specularRect = RectF()
    private val outerBorderRect = RectF()
    private val innerRimRect = RectF()
    private val pillPath = Path()
    private var cornerRadius = 0f
    private var outerRadius = 0f
    private var innerRadius = 0f

    // Pre-allocated location arrays for CPU fallback
    private val myLoc = IntArray(2)
    private val parentLoc = IntArray(2)

    private var glassEnabled: Boolean = !GlassHelper.isTv()
    private var isPreDrawRegistered = false
    private var shaderFailed = false
    private var renderNodeFailed = false

    // Hardware RenderNode + RenderEffect holders (API 31+ / API 33+)
    @RequiresApi(Build.VERSION_CODES.S)
    private class HardwareBackdropHolder {
        val renderNode = RenderNode("LiquidGlassNavBarBackdrop")
        var blurEffect: RenderEffect? = null
        var blurRadiusPx: Float = -1f
        var hasRecordedFrame: Boolean = false

        fun ensureBlurEffect(radiusPx: Float): RenderEffect {
            val safeRadius = radiusPx.coerceAtLeast(1f)
            val existing = blurEffect
            if (existing != null && abs(blurRadiusPx - safeRadius) < 0.1f) {
                return existing
            }
            return RenderEffect.createBlurEffect(safeRadius, safeRadius, Shader.TileMode.CLAMP).also {
                blurEffect = it
                blurRadiusPx = safeRadius
            }
        }

        fun discard() {
            renderNode.discardDisplayList()
            hasRecordedFrame = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class LiquidShaderHolder {
        val runtimeShader = RuntimeShader(LIQUID_GLASS_AGSL)

        fun buildChainedEffect(
            width: Float,
            height: Float,
            cornerRadius: Float,
            highlightX: Float,
            palette: DockPalette,
            isLightTheme: Boolean,
            blurEffect: RenderEffect,
        ): RenderEffect {
            runtimeShader.setFloatUniform("resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
            runtimeShader.setFloatUniform("cornerRadius", cornerRadius)
            runtimeShader.setFloatUniform("highlightX", highlightX)
            runtimeShader.setFloatUniform("tintColor", palette.tintR, palette.tintG, palette.tintB)
            runtimeShader.setFloatUniform("tintAlpha", palette.tintAlpha)
            runtimeShader.setFloatUniform("isLight", if (isLightTheme) 1f else 0f)
            val liquidEffect = RenderEffect.createRuntimeShaderEffect(runtimeShader, "backdrop")
            return RenderEffect.createChainEffect(liquidEffect, blurEffect)
        }
    }

    private var hardwareBackdropHolder: HardwareBackdropHolder? = null
    private var liquidShaderHolder: LiquidShaderHolder? = null

    // Legacy CPU fallback buffers (API < 31 or software canvas)
    private val cpuScaleFactor = 6f
    private var downscaleBitmap: Bitmap? = null
    private var downscaleCanvas: Canvas? = null
    private var blurredBitmap: Bitmap? = null
    private var pixelBuffer: IntArray? = null
    private var blurR: IntArray? = null
    private var blurG: IntArray? = null
    private var blurB: IntArray? = null
    private var blurA: IntArray? = null
    private var blurVmin: IntArray? = null

    private var isRenderingUnderlying = false
    private var isSelfInvalidating = false
    private var hasValidCpuBackdrop = false
    private var lastCaptureTime = 0L

    private var highlightFraction = 0.1f
    private var highlightAnimator: ValueAnimator? = null

    private val capsuleOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val w = view.width
            val h = view.height
            if (w > 0 && h > 0) {
                outline.setRoundRect(0, 0, w, h, h * 0.5f)
            }
        }
    }

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        if (isSelfInvalidating) {
            isSelfInvalidating = false
            return@OnPreDrawListener true
        }
        val pipeline = currentPipeline(isHardwareAccelerated)
        if (pipeline == BackdropPipeline.DISABLED) return@OnPreDrawListener true

        val intervalMs = if (pipeline == BackdropPipeline.CPU_FROSTED_BITMAP) 32L else 16L
        val now = SystemClock.uptimeMillis()
        if (now - lastCaptureTime >= intervalMs && isShown && visibility == VISIBLE && alpha > 0.01f && width > 0 && height > 0) {
            lastCaptureTime = now
            captureBackdrop(pipeline)
        }
        true
    }

    init {
        setWillNotDraw(false)
        clipToOutline = false
        if (glassEnabled) {
            outlineProvider = capsuleOutlineProvider
        } else {
            elevation = 0f
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hardwareBackdropHolder = HardwareBackdropHolder()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            initLiquidShader()
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun initLiquidShader() {
        try {
            liquidShaderHolder = LiquidShaderHolder()
        } catch (_: Throwable) {
            shaderFailed = true
            liquidShaderHolder = null
        }
    }

    private fun currentPipeline(hwAccelerated: Boolean): BackdropPipeline =
        resolveBackdropPipeline(
            glassEnabled = glassEnabled,
            sdkInt = Build.VERSION.SDK_INT,
            isHardwareAccelerated = hwAccelerated,
            shaderFailed = shaderFailed,
            renderNodeFailed = renderNodeFailed,
        )

    fun setGlassEnabled(enabled: Boolean) {
        val effective = enabled && !GlassHelper.isTv()
        if (glassEnabled == effective) return
        glassEnabled = effective

        if (!effective) {
            unregisterPreDrawListener()
            discardHardwareBackdrop()
            recycleCpuBitmaps()
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = 0f
            invalidate()
        } else {
            outlineProvider = capsuleOutlineProvider
            elevation = defaultElevation
            if (width > 0 && height > 0 && currentPipeline(isHardwareAccelerated) == BackdropPipeline.CPU_FROSTED_BITMAP) {
                allocateCpuBitmaps(width, height)
            }
            if (isAttachedToWindow) {
                registerPreDrawListener()
            }
            invalidate()
        }
    }

    fun setActiveTabFraction(fraction: Float, animate: Boolean = true) {
        val target = fraction.coerceIn(0f, 1f)
        if (!animate || !glassEnabled || !isAttachedToWindow) {
            highlightAnimator?.cancel()
            highlightFraction = target
            if (glassEnabled) {
                refreshShaderHighlight()
            }
            return
        }
        if (abs(highlightFraction - target) < 0.002f) return
        val start = highlightFraction
        highlightAnimator?.cancel()
        highlightAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                highlightFraction = anim.animatedValue as Float
                refreshShaderHighlight()
            }
            start()
        }
    }

    private fun refreshShaderHighlight() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            currentPipeline(isHardwareAccelerated) == BackdropPipeline.GPU_LIQUID_RENDER_NODE &&
            width > 0 && height > 0
        ) {
            try {
                applyHardwareRenderEffect(isLiquidTier = true)
            } catch (_: Throwable) {
                shaderFailed = true
                try {
                    applyHardwareRenderEffect(isLiquidTier = false)
                } catch (_: Throwable) {}
            }
        }
        isSelfInvalidating = true
        invalidate()
    }

    private fun registerPreDrawListener() {
        if (!isPreDrawRegistered && viewTreeObserver.isAlive) {
            viewTreeObserver.addOnPreDrawListener(preDrawListener)
            isPreDrawRegistered = true
        }
    }

    private fun unregisterPreDrawListener() {
        if (isPreDrawRegistered && viewTreeObserver.isAlive) {
            viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        }
        isPreDrawRegistered = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (glassEnabled) {
            if (width > 0 && height > 0 && currentPipeline(isHardwareAccelerated) == BackdropPipeline.CPU_FROSTED_BITMAP) {
                allocateCpuBitmaps(width, height)
            }
            registerPreDrawListener()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        highlightAnimator?.cancel()
        highlightAnimator = null
        unregisterPreDrawListener()
        discardHardwareBackdrop()
        recycleCpuBitmaps()
    }

    private fun discardHardwareBackdrop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hardwareBackdropHolder?.discard()
        }
    }

    private fun recycleCpuBitmaps() {
        hasValidCpuBackdrop = false
        downscaleBitmap?.recycle()
        downscaleBitmap = null
        downscaleCanvas = null
        blurredBitmap?.recycle()
        blurredBitmap = null
        pixelBuffer = null
        blurR = null
        blurG = null
        blurB = null
        blurA = null
        blurVmin = null
    }

    private fun allocateCpuBitmaps(w: Int, h: Int) {
        if (!glassEnabled || w <= 0 || h <= 0) return
        val dw = (w / cpuScaleFactor).toInt().coerceAtLeast(1)
        val dh = (h / cpuScaleFactor).toInt().coerceAtLeast(1)

        if (downscaleBitmap?.width != dw || downscaleBitmap?.height != dh) {
            recycleCpuBitmaps()
            try {
                val wh = dw * dh
                downscaleBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
                downscaleCanvas = Canvas(downscaleBitmap!!)
                blurredBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
                pixelBuffer = IntArray(wh)
                blurR = IntArray(wh)
                blurG = IntArray(wh)
                blurB = IntArray(wh)
                blurA = IntArray(wh)
                blurVmin = IntArray(maxOf(dw, dh))
            } catch (_: Throwable) {
                recycleCpuBitmaps()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        cornerRadius = h * 0.5f
        glassRect.set(0f, 0f, w.toFloat(), h.toFloat())
        specularRect.set(3f, 1f, w - 3f, h * 0.44f)

        val outerInset = outerBorderPaint.strokeWidth * 0.5f
        outerBorderRect.set(
            glassRect.left + outerInset,
            glassRect.top + outerInset,
            glassRect.right - outerInset,
            glassRect.bottom - outerInset
        )
        outerRadius = (cornerRadius - outerInset).coerceAtLeast(0f)

        val innerInset = outerBorderPaint.strokeWidth + innerRimPaint.strokeWidth * 0.5f
        innerRimRect.set(
            glassRect.left + innerInset,
            glassRect.top + innerInset,
            glassRect.right - innerInset,
            glassRect.bottom - innerInset
        )
        innerRadius = (cornerRadius - innerInset).coerceAtLeast(0f)

        pillPath.reset()
        pillPath.addRoundRect(glassRect, cornerRadius, cornerRadius, Path.Direction.CW)

        specularPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.44f,
            dockPalette.specularColors,
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        outerBorderPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            dockPalette.outerBorderColors,
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )

        innerRimPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            dockPalette.innerRimColors,
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )

        if (glassEnabled) {
            invalidateOutline()
            if (currentPipeline(isHardwareAccelerated) == BackdropPipeline.CPU_FROSTED_BITMAP) {
                allocateCpuBitmaps(w, h)
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (isRenderingUnderlying) return
        super.draw(canvas)
    }

    private fun captureBackdrop(pipeline: BackdropPipeline) {
        if (!glassEnabled || !isShown || visibility != VISIBLE || alpha <= 0.01f || width <= 0 || height <= 0) {
            return
        }
        when (pipeline) {
            BackdropPipeline.DISABLED -> Unit
            BackdropPipeline.GPU_LIQUID_RENDER_NODE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    recordHardwareBackdrop(isLiquidTier = true)
                }
            }
            BackdropPipeline.GPU_FROSTED_RENDER_NODE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    recordHardwareBackdrop(isLiquidTier = false)
                }
            }
            BackdropPipeline.CPU_FROSTED_BITMAP -> captureCpuBackdrop()
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun applyHardwareRenderEffect(isLiquidTier: Boolean) {
        val holder = hardwareBackdropHolder ?: return
        val blurRadiusPx = (if (isLiquidTier) 16f else 20f) * density
        val blur = holder.ensureBlurEffect(blurRadiusPx)
        val shaderHolder = liquidShaderHolder
        if (isLiquidTier && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
            val effect = shaderHolder.buildChainedEffect(
                width = width.toFloat(),
                height = height.toFloat(),
                cornerRadius = cornerRadius,
                highlightX = highlightFraction,
                palette = dockPalette,
                isLightTheme = isLightTheme,
                blurEffect = blur,
            )
            holder.renderNode.setRenderEffect(effect)
        } else {
            holder.renderNode.setRenderEffect(blur)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun recordHardwareBackdrop(isLiquidTier: Boolean) {
        val parentGroup = parent as? ViewGroup ?: return
        val holder = hardwareBackdropHolder ?: return

        isRenderingUnderlying = true
        try {
            holder.renderNode.setPosition(0, 0, width, height)
            holder.renderNode.setClipToBounds(true)

            val myLeft = left + translationX
            val myTop = top + translationY
            val myRight = myLeft + width
            val myBottom = myTop + height

            val recCanvas = holder.renderNode.beginRecording(width, height)
            try {
                recCanvas.drawColor(windowBgColor)
                parentGroup.background?.let { bg ->
                    val s = recCanvas.save()
                    recCanvas.translate(-myLeft, -myTop)
                    bg.draw(recCanvas)
                    recCanvas.restoreToCount(s)
                }

                for (i in 0 until parentGroup.childCount) {
                    val child = parentGroup.getChildAt(i)
                    if (child === this || child.visibility != VISIBLE || child.alpha <= 0f) continue
                    val cLeft = child.left + child.translationX
                    val cTop = child.top + child.translationY
                    val cRight = cLeft + child.width
                    val cBottom = cTop + child.height
                    if (cRight <= myLeft || cLeft >= myRight || cBottom <= myTop || cTop >= myBottom) continue

                    val s = recCanvas.save()
                    recCanvas.translate(cLeft - myLeft, cTop - myTop)
                    child.draw(recCanvas)
                    recCanvas.restoreToCount(s)
                }
            } finally {
                holder.renderNode.endRecording()
            }

            try {
                applyHardwareRenderEffect(isLiquidTier)
            } catch (_: Throwable) {
                if (isLiquidTier) {
                    shaderFailed = true
                    applyHardwareRenderEffect(isLiquidTier = false)
                } else {
                    throw IllegalStateException("Frosted RenderEffect failed")
                }
            }

            holder.hasRecordedFrame = true
            isSelfInvalidating = true
            invalidate()
        } catch (_: Throwable) {
            renderNodeFailed = true
            holder.discard()
            allocateCpuBitmaps(width, height)
        } finally {
            isRenderingUnderlying = false
        }
    }

    private fun captureCpuBackdrop() {
        val targetView = rootView ?: (parent as? ViewGroup) ?: return
        if (blurredBitmap == null) {
            allocateCpuBitmaps(width, height)
        }
        val dsBitmap = downscaleBitmap ?: return
        val dsCanvas = downscaleCanvas ?: return
        val outBitmap = blurredBitmap ?: return
        val buffer = pixelBuffer ?: return
        val dw = dsBitmap.width
        val dh = dsBitmap.height

        val saveCount = dsCanvas.save()
        isRenderingUnderlying = true
        try {
            dsCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            dsCanvas.scale(1f / cpuScaleFactor, 1f / cpuScaleFactor)
            getLocationInWindow(myLoc)
            targetView.getLocationInWindow(parentLoc)
            dsCanvas.translate(
                (parentLoc[0] - myLoc[0]).toFloat(),
                (parentLoc[1] - myLoc[1]).toFloat()
            )

            targetView.draw(dsCanvas)

            dsBitmap.getPixels(buffer, 0, dw, 0, 0, dw, dh)
            fastBoxBlur(buffer, dw, dh, 4)
            fastBoxBlur(buffer, dw, dh, 4)
            outBitmap.setPixels(buffer, 0, dw, 0, 0, dw, dh)

            hasValidCpuBackdrop = true
            isSelfInvalidating = true
            invalidate()
        } catch (_: Throwable) {
            hasValidCpuBackdrop = false
        } finally {
            dsCanvas.restoreToCount(saveCount)
            isRenderingUnderlying = false
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (isRenderingUnderlying) return
        if (!glassEnabled) {
            super.dispatchDraw(canvas)
            return
        }

        val pipeline = currentPipeline(canvas.isHardwareAccelerated)
        when (pipeline) {
            BackdropPipeline.DISABLED -> {
                super.dispatchDraw(canvas)
                return
            }

            BackdropPipeline.GPU_LIQUID_RENDER_NODE -> {
                val holder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hardwareBackdropHolder else null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && holder != null && holder.hasRecordedFrame) {
                    canvas.drawRenderNode(holder.renderNode)
                } else {
                    drawFallbackPill(canvas)
                }
            }

            BackdropPipeline.GPU_FROSTED_RENDER_NODE -> {
                val holder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hardwareBackdropHolder else null
                canvas.save()
                canvas.clipPath(pillPath)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && holder != null && holder.hasRecordedFrame) {
                    canvas.drawRenderNode(holder.renderNode)
                } else {
                    canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, fallbackGlassPaint)
                }
                canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, tintPaint)
                canvas.drawRoundRect(specularRect, cornerRadius, cornerRadius * 0.4f, specularPaint)
                canvas.restore()

                canvas.drawRoundRect(outerBorderRect, outerRadius, outerRadius, outerBorderPaint)
                canvas.drawRoundRect(innerRimRect, innerRadius, innerRadius, innerRimPaint)
            }

            BackdropPipeline.CPU_FROSTED_BITMAP -> {
                if (blurredBitmap == null && width > 0 && height > 0) {
                    allocateCpuBitmaps(width, height)
                }
                canvas.save()
                canvas.clipPath(pillPath)
                val blur = blurredBitmap
                if (hasValidCpuBackdrop && blur != null && !blur.isRecycled) {
                    canvas.drawBitmap(blur, null, glassRect, backdropPaint)
                } else {
                    canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, fallbackGlassPaint)
                }
                canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, tintPaint)
                canvas.drawRoundRect(specularRect, cornerRadius, cornerRadius * 0.4f, specularPaint)
                canvas.restore()

                canvas.drawRoundRect(outerBorderRect, outerRadius, outerRadius, outerBorderPaint)
                canvas.drawRoundRect(innerRimRect, innerRadius, innerRadius, innerRimPaint)
            }
        }

        super.dispatchDraw(canvas)
    }

    private fun drawFallbackPill(canvas: Canvas) {
        canvas.save()
        canvas.clipPath(pillPath)
        canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, fallbackGlassPaint)
        canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, tintPaint)
        canvas.drawRoundRect(specularRect, cornerRadius, cornerRadius * 0.4f, specularPaint)
        canvas.restore()

        canvas.drawRoundRect(outerBorderRect, outerRadius, outerRadius, outerBorderPaint)
        canvas.drawRoundRect(innerRimRect, innerRadius, innerRadius, innerRimPaint)
    }

    private fun fastBoxBlur(pixels: IntArray, w: Int, h: Int, radius: Int) {
        if (radius < 1 || w <= 0 || h <= 0) return
        val r = blurR ?: return
        val g = blurG ?: return
        val b = blurB ?: return
        val a = blurA ?: return
        val vmin = blurVmin ?: return

        val wm = w - 1
        val hm = h - 1
        val div = radius + radius + 1

        var rsum: Int
        var gsum: Int
        var bsum: Int
        var asum: Int
        var p: Int
        var yi = 0
        var yw = 0

        for (y in 0 until h) {
            rsum = 0; gsum = 0; bsum = 0; asum = 0
            for (i in -radius..radius) {
                p = pixels[yi + i.coerceIn(0, wm)]
                asum += (p ushr 24) and 0xff
                rsum += (p ushr 16) and 0xff
                gsum += (p ushr 8) and 0xff
                bsum += p and 0xff
            }
            for (x in 0 until w) {
                a[yi] = asum / div
                r[yi] = rsum / div
                g[yi] = gsum / div
                b[yi] = bsum / div

                if (y == 0) vmin[x] = (x + radius + 1).coerceAtMost(wm)
                val p1 = pixels[yw + vmin[x]]
                val p2 = pixels[yw + (x - radius).coerceAtLeast(0)]

                asum += ((p1 ushr 24) and 0xff) - ((p2 ushr 24) and 0xff)
                rsum += ((p1 ushr 16) and 0xff) - ((p2 ushr 16) and 0xff)
                gsum += ((p1 ushr 8) and 0xff) - ((p2 ushr 8) and 0xff)
                bsum += (p1 and 0xff) - (p2 and 0xff)
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            rsum = 0; gsum = 0; bsum = 0; asum = 0
            for (i in -radius..radius) {
                yi = x + i.coerceIn(0, hm) * w
                asum += a[yi]
                rsum += r[yi]
                gsum += g[yi]
                bsum += b[yi]
            }
            yi = x
            for (y in 0 until h) {
                pixels[yi] = ((asum / div).coerceIn(0, 255) shl 24) or
                    ((rsum / div).coerceIn(0, 255) shl 16) or
                    ((gsum / div).coerceIn(0, 255) shl 8) or
                    (bsum / div).coerceIn(0, 255)

                if (x == 0) vmin[y] = (y + radius + 1).coerceAtMost(hm) * w
                val p1 = x + vmin[y]
                val p2 = x + (y - radius).coerceAtLeast(0) * w

                asum += a[p1] - a[p2]
                rsum += r[p1] - r[p2]
                gsum += g[p1] - g[p2]
                bsum += b[p1] - b[p2]
                yi += w
            }
        }
    }

    companion object {
        data class DockPalette(
            val tintR: Float,
            val tintG: Float,
            val tintB: Float,
            val tintAlpha: Float,
            val tintPaintColor: Int,
            val fallbackGlassColor: Int,
            val specularColors: IntArray,
            val outerBorderColors: IntArray,
            val innerRimColors: IntArray,
            val activeIconColor: Int,
            val inactiveIconColor: Int,
            val activeIndicatorColor: Int,
            val rippleColor: Int,
        )

        fun resolveDockPalette(isLightTheme: Boolean): DockPalette = if (isLightTheme) {
            DockPalette(
                tintR = 0.965f,
                tintG = 0.976f,
                tintB = 0.992f,
                tintAlpha = 0.62f,
                tintPaintColor = 0xA6F6F9FD.toInt(),
                fallbackGlassColor = 0xEDF4F7FC.toInt(),
                specularColors = intArrayOf(0x8CFFFFFF.toInt(), 0x34FFFFFF, 0x00FFFFFF),
                outerBorderColors = intArrayOf(0xCCFFFFFF.toInt(), 0x330F172A, 0x520284C7),
                innerRimColors = intArrayOf(0x80FFFFFF.toInt(), 0x24FFFFFF, 0x00000000),
                activeIconColor = 0xFF0284C7.toInt(),
                inactiveIconColor = 0xCC0F172A.toInt(),
                activeIndicatorColor = 0x260284C7,
                rippleColor = 0x1A0284C7,
            )
        } else {
            DockPalette(
                tintR = 0.043f,
                tintG = 0.082f,
                tintB = 0.149f,
                tintAlpha = 0.34f,
                tintPaintColor = 0x380B1526,
                fallbackGlassColor = 0xE00F1B2E.toInt(),
                specularColors = intArrayOf(0x50FFFFFF, 0x18FFFFFF, 0x00FFFFFF),
                outerBorderColors = intArrayOf(0x80FFFFFF.toInt(), 0x30FFFFFF, 0x3D38BDF8),
                innerRimColors = intArrayOf(0x35FFFFFF, 0x10FFFFFF, 0x00000000),
                activeIconColor = 0xFF38BDF8.toInt(),
                inactiveIconColor = 0xE6FFFFFF.toInt(),
                activeIndicatorColor = 0x3338BDF8,
                rippleColor = 0x2038BDF8,
            )
        }

        fun resolveBackdropPipeline(
            glassEnabled: Boolean,
            sdkInt: Int = Build.VERSION.SDK_INT,
            isHardwareAccelerated: Boolean = true,
            shaderFailed: Boolean = false,
            renderNodeFailed: Boolean = false,
        ): BackdropPipeline = when {
            !glassEnabled -> BackdropPipeline.DISABLED
            isHardwareAccelerated && !renderNodeFailed && sdkInt >= Build.VERSION_CODES.TIRAMISU && !shaderFailed ->
                BackdropPipeline.GPU_LIQUID_RENDER_NODE
            isHardwareAccelerated && !renderNodeFailed && sdkInt >= Build.VERSION_CODES.S ->
                BackdropPipeline.GPU_FROSTED_RENDER_NODE
            else -> BackdropPipeline.CPU_FROSTED_BITMAP
        }

        fun tabFractionForIndex(index: Int, count: Int): Float {
            if (count <= 0) return 0.5f
            val clamped = index.coerceIn(0, count - 1)
            return (clamped + 0.5f) / count.toFloat()
        }

        private fun resolveWindowBgColor(context: Context): Int {
            val tv = TypedValue()
            if (context.theme.resolveAttribute(android.R.attr.colorBackground, tv, true)) {
                if (tv.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT) {
                    return tv.data
                }
            }
            return Color.parseColor("#060A13")
        }

        private const val LIQUID_GLASS_AGSL = """
            uniform shader backdrop;
            uniform float2 resolution;
            uniform float cornerRadius;
            uniform float highlightX;
            uniform float3 tintColor;
            uniform float tintAlpha;
            uniform float isLight;

            float sdPill(float2 p, float2 halfSize, float r) {
                float2 q = abs(p) - (halfSize - float2(r));
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
            }

            half4 main(float2 fragCoord) {
                float2 halfSize = resolution * 0.5;
                float2 p = fragCoord - halfSize;
                float sdf = sdPill(p, halfSize, cornerRadius);
                float mask = clamp(0.5 - sdf, 0.0, 1.0);
                if (mask <= 0.001) {
                    return half4(0.0);
                }

                float edgeWidth = min(resolution.y * 0.34, 28.0);
                float distFromEdge = clamp(-sdf, 0.0, edgeWidth);
                float t = 1.0 - (distFromEdge / max(edgeWidth, 1.0));
                float lens = t * t * (3.0 - 2.0 * t);

                float2 maxCoord = max(resolution - float2(1.0), float2(1.0));
                half3 glassRgb;
                if (lens <= 0.02) {
                    glassRgb = backdrop.eval(clamp(fragCoord, float2(0.0), maxCoord)).rgb;
                } else {
                    float eps = 1.5;
                    float gx = sdPill(p + float2(eps, 0.0), halfSize, cornerRadius) - sdPill(p - float2(eps, 0.0), halfSize, cornerRadius);
                    float gy = sdPill(p + float2(0.0, eps), halfSize, cornerRadius) - sdPill(p - float2(0.0, eps), halfSize, cornerRadius);
                    float2 grad = float2(gx, gy);
                    float2 normal = grad / max(length(grad), 0.0001);

                    float2 sampleCoord = fragCoord - normal * (lens * resolution.y * 0.14);
                    float2 disp = normal * (lens * resolution.y * 0.016);
                    half rCh = backdrop.eval(clamp(sampleCoord + disp, float2(0.0), maxCoord)).r;
                    half gCh = backdrop.eval(clamp(sampleCoord, float2(0.0), maxCoord)).g;
                    half bCh = backdrop.eval(clamp(sampleCoord - disp, float2(0.0), maxCoord)).b;
                    glassRgb = half3(rCh, gCh, bCh);
                }

                half luma = dot(glassRgb, half3(0.299, 0.587, 0.114));
                glassRgb = mix(half3(luma), glassRgb, 1.18);
                glassRgb = mix(glassRgb, half3(tintColor), tintAlpha);

                float topFactor = clamp(1.0 - (fragCoord.y / max(resolution.y * 0.48, 1.0)), 0.0, 1.0);
                float tabDist = abs(fragCoord.x - (highlightX * resolution.x)) / max(resolution.x * 0.22, 1.0);
                float tabGlow = exp(-tabDist * tabDist * 2.4) * topFactor;
                float rimBand = smoothstep(2.4, 0.0, abs(sdf + 0.8));
                float verticalNorm = clamp(fragCoord.y / max(resolution.y, 1.0), 0.0, 1.0);

                if (isLight > 0.5) {
                    glassRgb = mix(glassRgb, half3(1.0), topFactor * topFactor * 0.20);
                    glassRgb = mix(glassRgb, half3(0.76, 0.91, 1.0), tabGlow * 0.45);
                    half3 rimColor = mix(half3(1.0, 1.0, 1.0), half3(0.55, 0.66, 0.78), verticalNorm);
                    float rimAlpha = mix(0.75, 0.42, verticalNorm) * rimBand;
                    glassRgb = mix(glassRgb, rimColor, rimAlpha);
                } else {
                    glassRgb += half3(0.30) * (topFactor * topFactor * 0.62) + half3(0.22, 0.34, 0.44) * tabGlow;
                    half3 rimColor = mix(half3(0.96, 0.99, 1.0), half3(0.22, 0.74, 0.97), verticalNorm);
                    float rimAlpha = mix(0.72, 0.38, verticalNorm) * rimBand;
                    glassRgb = mix(glassRgb, rimColor, rimAlpha);
                }

                return half4(glassRgb * mask, mask);
            }
        """
    }
}
