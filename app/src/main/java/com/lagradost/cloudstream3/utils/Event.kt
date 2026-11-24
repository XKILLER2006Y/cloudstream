package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.mvvm.logError

class Event<T> {
    private val observers = mutableSetOf<(T) -> Unit>()

    val size: Int get() = synchronized(observers) { observers.size }

    operator fun plusAssign(observer: (T) -> Unit) {
        synchronized(observers) {
            observers.add(observer)
        }
    }

    operator fun minusAssign(observer: (T) -> Unit) {
        synchronized(observers) {
            observers.remove(observer)
        }
    }

    operator fun invoke(value: T) {
        val targets = synchronized(observers) {
            observers.toList()
        }
        for (observer in targets) {
            try {
                observer(value)
            } catch (t: Throwable) {
                logError(t)
            }
        }
    }
}

class EmptyEvent {
    private val observers = mutableSetOf<Runnable>()

    val size: Int get() = synchronized(observers) { observers.size }

    operator fun plusAssign(observer: Runnable) {
        synchronized(observers) {
            observers.add(observer)
        }
    }

    operator fun minusAssign(observer: Runnable) {
        synchronized(observers) {
            observers.remove(observer)
        }
    }

    operator fun invoke() {
        val targets = synchronized(observers) {
            observers.toList()
        }
        for (observer in targets) {
            try {
                observer.run()
            } catch (t: Throwable) {
                logError(t)
            }
        }
    }
}
