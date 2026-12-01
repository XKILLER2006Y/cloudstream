package com.lagradost.cloudstream3.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isGone
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.databinding.HomeScrollViewBinding
import com.lagradost.cloudstream3.databinding.HomeScrollViewTvBinding
import com.lagradost.cloudstream3.ui.BaseDiffCallback
import com.lagradost.cloudstream3.ui.NoStateAdapter
import com.lagradost.cloudstream3.ui.ViewHolderState
import com.lagradost.cloudstream3.ui.result.ResultFragment.bindLogo
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.html
import com.lagradost.cloudstream3.utils.GlassHelper
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import com.lagradost.cloudstream3.utils.UIHelper
import androidx.core.graphics.drawable.toBitmap
import coil3.asDrawable

class HomeScrollAdapter(
    val callback: ((View, Int, LoadResponse) -> Unit)
) : NoStateAdapter<LoadResponse>(diffCallback = BaseDiffCallback(itemSame = { a, b ->
    a.uniqueUrl == b.uniqueUrl && a.name == b.name
})) {
    var hasMoreItems: Boolean = false

    override fun onCreateContent(parent: ViewGroup): ViewHolderState<Any> {
        val inflater = LayoutInflater.from(parent.context)
        val binding = if (isLayout(TV or EMULATOR)) {
            HomeScrollViewTvBinding.inflate(inflater, parent, false)
        } else {
            HomeScrollViewBinding.inflate(inflater, parent, false)
        }

        return ViewHolderState(binding)
    }

    override fun onClearView(holder: ViewHolderState<Any>) {
        when (val binding = holder.view) {
            is HomeScrollViewBinding -> {
                binding.titleShadow.setBackgroundResource(com.lagradost.cloudstream3.R.drawable.background_shadow)
                clearImage(binding.homeScrollPreview)
            }

            is HomeScrollViewTvBinding -> {
                clearImage(binding.homeScrollPreview)
            }
        }
    }

    override fun onBindContent(
        holder: ViewHolderState<Any>,
        item: LoadResponse,
        position: Int,
    ) {
        val binding = holder.view

        val posterUrl = item.backgroundPosterUrl ?: item.posterUrl

        when (binding) {
            is HomeScrollViewBinding -> {
                binding.titleShadow.setBackgroundResource(com.lagradost.cloudstream3.R.drawable.background_shadow)
                loadHeroImage(
                    binding = binding,
                    url = posterUrl,
                    headers = item.posterHeaders,
                    fallbackUrl = if (item.backgroundPosterUrl != null) item.posterUrl else null,
                )
                binding.homeScrollPreviewTags.apply {
                    text = item.tags?.joinToString(" • ") ?: ""
                    isGone = item.tags.isNullOrEmpty()
                    maxLines = 2
                }
                binding.homeScrollPreviewTitle.text = item.name.html()

                bindLogo(
                    url = item.logoUrl,
                    headers = item.posterHeaders,
                    titleView = binding.homeScrollPreviewTitle,
                    logoView = binding.homePreviewLogo
                )
            }

            is HomeScrollViewTvBinding -> {
                binding.homeScrollPreview.isFocusable = false
                binding.homeScrollPreview.setOnClickListener { view ->
                    callback.invoke(view ?: return@setOnClickListener, position, item)
                }
                binding.homeScrollPreview.loadImage(posterUrl, item.posterHeaders)
            }
        }
    }

    private fun loadHeroImage(
        binding: HomeScrollViewBinding,
        url: String?,
        headers: Map<String, String>?,
        fallbackUrl: String?,
    ) {
        binding.homeScrollPreview.loadImage(url, headers) {
            listener(
                onError = { _, _ ->
                    if (!fallbackUrl.isNullOrBlank() && fallbackUrl != url) {
                        binding.homeScrollPreview.post {
                            loadHeroImage(binding, fallbackUrl, headers, fallbackUrl = null)
                        }
                    }
                },
                onSuccess = { _, result ->
                    try {
                        val res = binding.root.context.resources
                        val bitmap = try {
                            result.image.asDrawable(res).toBitmap()
                        } catch (_: Throwable) {
                            null
                        }
                        if (bitmap != null && url != null) {
                            UIHelper.createPaletteAsync(url, bitmap) { palette ->
                                (binding.root.context as? android.app.Activity)?.runOnUiThread {
                                    try {
                                        GlassHelper.applyBottomHeroScrim(binding.titleShadow, palette)
                                    } catch (_: Throwable) {}
                                }
                            }
                        }
                    } catch (_: Throwable) {}
                }
            )
        }
    }
}
