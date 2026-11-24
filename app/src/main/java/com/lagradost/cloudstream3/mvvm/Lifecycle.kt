package com.lagradost.cloudstream3.mvvm

import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.view.doOnAttach
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.viewbinding.ViewBinding
import com.lagradost.cloudstream3.ui.BaseFragment
import java.util.WeakHashMap

private val viewObservers =
    WeakHashMap<View, MutableMap<LiveData<*>, Pair<View.OnAttachStateChangeListener, () -> Unit>>>()

/** NOTE: Only one observer at a time per value */
fun <T> ComponentActivity.observe(liveData: LiveData<T>, action: (T) -> Unit) {
    observeNullable(liveData) { t -> t?.run(action) }
}

/** NOTE: Only one observer at a time per value */
fun <T> ComponentActivity.observeNullable(liveData: LiveData<T>, action: (T?) -> Unit) {
    liveData.removeObservers(this)
    liveData.observe(this, action)
}

/** NOTE: Only one observer at a time per value */
fun <T, V : ViewBinding> BaseFragment<V>.observe(liveData: LiveData<T>, action: (T) -> Unit) {
    observeNullable(liveData) { t -> t?.run(action) }
}

/**
 * Attaches an observable to the root binding, instead of the fragment. This is more efficient as
 * it will not call observe if the view is in the background.
 *
 * NOTE: Only one observer at a time per value
 * */
fun <T, V : ViewBinding> BaseFragment<V>.observeNullable(
    liveData: LiveData<T>, action: (T?) -> Unit
) {
    val root = this.binding?.root
    if (root == null) {
        liveData.removeObservers(this)
        liveData.observe(this, action)
    } else {
        root.doOnAttach { view ->
            // On attach should make findViewTreeLifecycleOwner non-null, but use "this" just in case
            val owner: LifecycleOwner = view.findViewTreeLifecycleOwner() ?: this@observeNullable
            liveData.removeObservers(owner)
            liveData.observe(owner, action)
        }
    }
}

/** NOTE: Only one observer at a time per value */
fun <T> View.observe(liveData: LiveData<T>, action: (T) -> Unit) {
    observeNullable(liveData) { t -> t?.run(action) }
}

/** NOTE: Attaches an observer scoped to view attachment lifecycle without purging other observers */
fun <T> View.observeNullable(liveData: LiveData<T>, action: (T?) -> Unit) {
    synchronized(viewObservers) {
        viewObservers[this]?.remove(liveData)?.let { (oldListener, cleanup) ->
            removeOnAttachStateChangeListener(oldListener)
            cleanup()
        }
    }

    val observer = Observer<T> { action(it) }
    val listener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            val owner = v.findViewTreeLifecycleOwner()
            if (owner != null) {
                liveData.observe(owner, observer)
            }
        }

        override fun onViewDetachedFromWindow(v: View) {
            liveData.removeObserver(observer)
        }
    }
    synchronized(viewObservers) {
        viewObservers.getOrPut(this) { mutableMapOf() }[liveData] =
            listener to { liveData.removeObserver(observer) }
    }
    addOnAttachStateChangeListener(listener)

    if (isAttachedToWindow) {
        val owner = findViewTreeLifecycleOwner()
        if (owner != null) {
            liveData.observe(owner, observer)
        }
    }
}