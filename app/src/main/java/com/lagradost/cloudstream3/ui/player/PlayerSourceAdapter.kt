package com.lagradost.cloudstream3.ui.player

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.SourceHealthTier
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.GlassHelper

/**
 * Liquid Glass adapter for in-player and Cast source pickers.
 * Renders clean two-line rows with hairline metadata pills and semantic vector status dots.
 */
class PlayerSourceAdapter(
    private val context: Context,
) : BaseAdapter() {

    private var items: List<Pair<ExtractorLink?, Any?>> = emptyList()
    private val inflater = LayoutInflater.from(context)
    private val isLight = GlassHelper.isLightTheme(context)
    private val density = context.resources.displayMetrics.density

    private data class HealthVisuals(
        val dotColor: Int,
        val textColor: Int,
        val fillColor: Int,
        val strokeColor: Int,
    )

    private class ViewHolder(view: View) {
        val title: TextView = view.findViewById(R.id.source_title)
        val metaRow: LinearLayout = view.findViewById(R.id.source_meta_row)
        val qualityBadge: TextView = view.findViewById(R.id.source_quality_badge)
        val protocolBadge: TextView = view.findViewById(R.id.source_protocol_badge)
        val audioBadge: TextView = view.findViewById(R.id.source_audio_badge)
        val healthPill: LinearLayout = view.findViewById(R.id.source_health_pill)
        val healthDot: View = view.findViewById(R.id.source_health_dot)
        val healthText: TextView = view.findViewById(R.id.source_health_text)
    }

    fun updateItems(newItems: List<Pair<ExtractorLink?, Any?>>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): Pair<ExtractorLink?, Any?> = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view: View
        val holder: ViewHolder
        if (convertView == null) {
            view = inflater.inflate(R.layout.player_source_choice_item, parent, false)
            view.background = createSelectionBackground()
            holder = ViewHolder(view)
            view.tag = holder
        } else {
            view = convertView
            holder = view.tag as ViewHolder
        }

        val (link, uri) = items[position]
        val info = GhostScanner.describeExtractorLink(link, uri)
        val isDead = info.healthTier == SourceHealthTier.DEAD

        holder.title.text = info.title
        holder.title.alpha = if (isDead) 0.50f else 1.0f

        val badgeAlpha = if (isDead) 0.55f else 1.0f
        var visiblePillCount = 0

        val qualityTag = info.qualityTag
        if (qualityTag != null) {
            holder.qualityBadge.isVisible = true
            holder.qualityBadge.text = qualityTag
            holder.qualityBadge.alpha = badgeAlpha
            applyQualityPillStyle(holder.qualityBadge, isHighDefQuality(qualityTag))
            visiblePillCount++
        } else {
            holder.qualityBadge.isVisible = false
        }

        val protocolTag = info.protocolTag
        if (protocolTag != null) {
            holder.protocolBadge.isVisible = true
            holder.protocolBadge.text = protocolTag
            holder.protocolBadge.alpha = badgeAlpha
            applySubtlePillStyle(holder.protocolBadge)
            visiblePillCount++
        } else {
            holder.protocolBadge.isVisible = false
        }

        if (info.audioTrackCount > 0) {
            holder.audioBadge.isVisible = true
            holder.audioBadge.text = "${info.audioTrackCount} Audio"
            holder.audioBadge.alpha = badgeAlpha
            applySubtlePillStyle(holder.audioBadge)
            visiblePillCount++
        } else {
            holder.audioBadge.isVisible = false
        }

        val healthLabel = info.healthLabel()
        val healthVisuals = resolveHealthVisuals(info.healthTier)
        if (healthLabel != null && healthVisuals != null) {
            holder.healthPill.isVisible = true
            holder.healthPill.alpha = 1.0f
            holder.healthPill.background = createPillDrawable(
                fillColor = healthVisuals.fillColor,
                strokeColor = healthVisuals.strokeColor,
                cornerRadiusDp = 999f,
            )
            holder.healthDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(healthVisuals.dotColor)
            }
            holder.healthText.text = healthLabel
            holder.healthText.setTextColor(healthVisuals.textColor)
            visiblePillCount++
        } else {
            holder.healthPill.isVisible = false
        }

        holder.metaRow.isVisible = visiblePillCount > 0
        return view
    }

    private fun dp(value: Float): Int = (value * density + 0.5f).toInt()

    private fun createPillDrawable(
        fillColor: Int,
        strokeColor: Int,
        cornerRadiusDp: Float,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = cornerRadiusDp * density
        setColor(fillColor)
        setStroke(dp(1f).coerceAtLeast(1), strokeColor)
    }

    private fun createSelectionBackground(): StateListDrawable {
        val activeDrawable = createPillDrawable(
            fillColor = Color.parseColor(if (isLight) "#E6FFFFFF" else "#1AFFFFFF"),
            strokeColor = Color.parseColor(if (isLight) "#1F111318" else "#2EFFFFFF"),
            cornerRadiusDp = 14f,
        )
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_activated), activeDrawable)
            addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        }
    }

    private fun isHighDefQuality(quality: String): Boolean {
        val upper = quality.uppercase()
        return upper.contains("4K") ||
            upper.contains("2160") ||
            upper.contains("1440") ||
            upper.contains("1080")
    }

    private fun applyQualityPillStyle(view: TextView, isHighDef: Boolean) {
        if (isHighDef) {
            view.setTextColor(Color.parseColor(if (isLight) "#111318" else "#F4F6FA"))
            view.background = createPillDrawable(
                fillColor = Color.parseColor(if (isLight) "#18111318" else "#24FFFFFF"),
                strokeColor = Color.parseColor(if (isLight) "#2E111318" else "#40FFFFFF"),
                cornerRadiusDp = 999f,
            )
        } else {
            applySubtlePillStyle(view)
        }
    }

    private fun applySubtlePillStyle(view: TextView) {
        view.setTextColor(Color.parseColor(if (isLight) "#3C404B" else "#D1D5DB"))
        view.background = createPillDrawable(
            fillColor = Color.parseColor(if (isLight) "#0D111318" else "#14FFFFFF"),
            strokeColor = Color.parseColor(if (isLight) "#1A111318" else "#22FFFFFF"),
            cornerRadiusDp = 999f,
        )
    }

    private fun resolveHealthVisuals(tier: SourceHealthTier): HealthVisuals? = when (tier) {
        SourceHealthTier.FAST -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#059669"),
                textColor = Color.parseColor("#047857"),
                fillColor = Color.parseColor("#18059669"),
                strokeColor = Color.parseColor("#38059669"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#34D399"),
                textColor = Color.parseColor("#6EE7B7"),
                fillColor = Color.parseColor("#1E34D399"),
                strokeColor = Color.parseColor("#4034D399"),
            )
        }

        SourceHealthTier.GOOD -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#10B981"),
                textColor = Color.parseColor("#065F46"),
                fillColor = Color.parseColor("#1410B981"),
                strokeColor = Color.parseColor("#3010B981"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#34D399"),
                textColor = Color.parseColor("#A7F3D0"),
                fillColor = Color.parseColor("#1634D399"),
                strokeColor = Color.parseColor("#3034D399"),
            )
        }

        SourceHealthTier.FAIR -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#D97706"),
                textColor = Color.parseColor("#B45309"),
                fillColor = Color.parseColor("#18D97706"),
                strokeColor = Color.parseColor("#38D97706"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#FBBF24"),
                textColor = Color.parseColor("#FDE68A"),
                fillColor = Color.parseColor("#1CFBBF24"),
                strokeColor = Color.parseColor("#40FBBF24"),
            )
        }

        SourceHealthTier.SLOW -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#EA580C"),
                textColor = Color.parseColor("#C2410C"),
                fillColor = Color.parseColor("#18EA580C"),
                strokeColor = Color.parseColor("#38EA580C"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#FB923C"),
                textColor = Color.parseColor("#FDBA74"),
                fillColor = Color.parseColor("#1CFB923C"),
                strokeColor = Color.parseColor("#40FB923C"),
            )
        }

        SourceHealthTier.DEAD -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#DC2626"),
                textColor = Color.parseColor("#B91C1C"),
                fillColor = Color.parseColor("#16DC2626"),
                strokeColor = Color.parseColor("#38DC2626"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#F87171"),
                textColor = Color.parseColor("#FCA5A5"),
                fillColor = Color.parseColor("#1CF87171"),
                strokeColor = Color.parseColor("#42F87171"),
            )
        }

        SourceHealthTier.PROBING -> if (isLight) {
            HealthVisuals(
                dotColor = Color.parseColor("#6B7280"),
                textColor = Color.parseColor("#4B5563"),
                fillColor = Color.parseColor("#10111318"),
                strokeColor = Color.parseColor("#20111318"),
            )
        } else {
            HealthVisuals(
                dotColor = Color.parseColor("#9CA3AF"),
                textColor = Color.parseColor("#9CA3AF"),
                fillColor = Color.parseColor("#14FFFFFF"),
                strokeColor = Color.parseColor("#24FFFFFF"),
            )
        }

        SourceHealthTier.UNKNOWN -> null
    }
}
