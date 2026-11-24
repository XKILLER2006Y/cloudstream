package com.lagradost.cloudstream3.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout

class LiquidGlassNavBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val density = context.resources.displayMetrics.density

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#70000000")
        maskFilter = BlurMaskFilter(14f * density, BlurMaskFilter.Blur.NORMAL)
    }

    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#380B1526")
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
        color = Color.parseColor("#E00F1B2E")
        style = Paint.Style.FILL
    }

    // Pre-allocated geometry (Zero allocation in dispatchDraw)
    private val glassRect = RectF()
    private val shadowRect = RectF()
    private val specularRect = RectF()
    private val outerBorderRect = RectF()
    private val innerRimRect = RectF()
    private val pillPath = Path()
    private var cornerRadius = 0f
    private var outerRadius = 0f
    private var innerRadius = 0f

    // Pre-allocated location arrays
    private val myLoc = IntArray(2)
    private val parentLoc = IntArray(2)

    private val scaleFactor = 6f
    private var downscaleBitmap: Bitmap? = null
    private var downscaleCanvas: Canvas? = null
    private var blurredBitmap: Bitmap? = null
    private var pixelBuffer: IntArray? = null

    // Pre-allocated blur scratch buffers (Zero allocation in fastBoxBlur)
    private var blurR: IntArray? = null
    private var blurG: IntArray? = null
    private var blurB: IntArray? = null
    private var blurA: IntArray? = null
    private var blurVmin: IntArray? = null

    private var isRenderingUnderlying = false
    private var isSelfInvalidating = false
    private var hasValidBackdrop = false
    private var lastCaptureTime = 0L
    private val minCaptureIntervalMs = 32L // ~30fps backdrop cap is enough for glass

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        if (isSelfInvalidating) {
            isSelfInvalidating = false
            return@OnPreDrawListener true
        }
        val now = SystemClock.uptimeMillis()
        if (now - lastCaptureTime >= minCaptureIntervalMs && isShown && width > 0 && height > 0) {
            lastCaptureTime = now
            captureBackdrop()
        }
        true
    }

    init {
        setWillNotDraw(false)
        // Removed LAYER_TYPE_HARDWARE to prevent constant texture re-uploads
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (width > 0 && height > 0 && downscaleBitmap == null) {
            allocateBitmaps(width, height)
        }
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        recycleBitmaps()
    }

    private fun recycleBitmaps() {
        hasValidBackdrop = false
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

    private fun allocateBitmaps(w: Int, h: Int) {
        val dw = (w / scaleFactor).toInt().coerceAtLeast(1)
        val dh = (h / scaleFactor).toInt().coerceAtLeast(1)

        if (downscaleBitmap?.width != dw || downscaleBitmap?.height != dh) {
            recycleBitmaps()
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
                recycleBitmaps()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        cornerRadius = h * 0.5f
        glassRect.set(0f, 0f, w.toFloat(), h.toFloat())
        val shadowDy = 5f * density
        shadowRect.set(4f, shadowDy, w - 4f, h + shadowDy * 0.5f)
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
            intArrayOf(
                Color.parseColor("#50FFFFFF"),
                Color.parseColor("#18FFFFFF"),
                Color.parseColor("#00FFFFFF")
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        outerBorderPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#80FFFFFF"),
                Color.parseColor("#30FFFFFF"),
                Color.parseColor("#3D38BDF8")
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )

        innerRimPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#35FFFFFF"),
                Color.parseColor("#10FFFFFF"),
                Color.parseColor("#00000000")
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )

        allocateBitmaps(w, h)
    }

    override fun draw(canvas: Canvas) {
        if (isRenderingUnderlying) return
        super.draw(canvas)
    }

    private fun captureBackdrop() {
        val targetView = rootView ?: (parent as? ViewGroup) ?: return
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
            dsCanvas.scale(1f / scaleFactor, 1f / scaleFactor)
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

            hasValidBackdrop = true
            isSelfInvalidating = true
            invalidate()
        } catch (_: Throwable) {
            hasValidBackdrop = false
        } finally {
            dsCanvas.restoreToCount(saveCount)
            isRenderingUnderlying = false
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (isRenderingUnderlying) return

        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

        canvas.save()
        canvas.clipPath(pillPath)

        val blur = blurredBitmap
        if (hasValidBackdrop && blur != null && !blur.isRecycled) {
            canvas.drawBitmap(blur, null, glassRect, backdropPaint)
        } else {
            canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, fallbackGlassPaint)
        }

        canvas.drawRoundRect(glassRect, cornerRadius, cornerRadius, tintPaint)
        canvas.drawRoundRect(specularRect, cornerRadius, cornerRadius * 0.4f, specularPaint)
        canvas.restore()

        canvas.drawRoundRect(outerBorderRect, outerRadius, outerRadius, outerBorderPaint)
        canvas.drawRoundRect(innerRimRect, innerRadius, innerRadius, innerRimPaint)

        super.dispatchDraw(canvas)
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
}
