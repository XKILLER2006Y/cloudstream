package com.lagradost.cloudstream4.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

/**
 * Use with the DefaultStateContainer
 *
 * `X : ViewModel(), StateContainer<XState> by DefaultStateContainer(XState)`
 */
interface StateContainer<State> {
    val state: StateFlow<State>
    fun updateState(reducer: State.() -> State)
}

/**
 * Use with the DefaultEffectContainer
 *
 * `X : ViewModel(), EffectContainer<XEffect> by DefaultEffectContainer()`
 */
interface EffectContainer<Effect> {
    val effect: Flow<Effect>
    suspend fun postEffect(builder: () -> Effect)
}

/**
 * Use an interface on the viewmodel directly
 *
 * `X : ViewModel(), ActionHandler<XAction>`
 */
interface ActionHandler<Action> {
    fun onAction(action: Action)
}

/**
 * The default implementation of a state container to allow by delegate.
 *
 * All state should be updated with updateState + copy to allow atomic operations
 * */
class DefaultStateContainer<State>(initialState: State) : StateContainer<State> {
    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<State> = _state.asStateFlow()

    /** Do not do expensive operations in updateState, as this can get rerun twice or more if we have concurrent writers */
    override fun updateState(reducer: State.() -> State) {
        _state.update(reducer)
    }
}

/**
 * The default implementation of an effect container to allow by delegate
 * */
class DefaultEffectContainer<Effect> : EffectContainer<Effect> {
    private val _effect = Channel<Effect>(capacity = Channel.BUFFERED) // Buffered to prevent indefinite suspension
    override val effect: Flow<Effect> = _effect.receiveAsFlow()

    override suspend fun postEffect(builder: () -> Effect) {
        _effect.send(builder())
    }
}

/**
 * Observe the viewmodel EffectContainer in the UI on the Main thread for e.g. toasts
 * */
@Composable
fun <T> ObserveEffect(flow: Flow<T>, onEvent: (T) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(flow, lifecycleOwner.lifecycle) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) { // To ensure events are sent
                flow.collect { currentOnEvent(it) }
            }
        }
    }
}

/** Single active job, replacing the old job by cancellation if launched again */
data class SingleActiveQuery(
    val dispatcher: CoroutineDispatcher,
    private var job: Job? = null,
    private val mutex: Mutex = Mutex(),
    private val supervisor: Job = SupervisorJob(),
) {
    fun cancelAllNow() {
        supervisor.cancelChildren()
    }

    suspend fun cancel() {
        val oldJob = mutex.withLock {
            job.also { job = null }
        }
        oldJob?.cancelAndJoin()
    }

    suspend fun launch(block: suspend CoroutineScope.() -> Unit) {
        val currentScope = CoroutineScope(supervisor)
        val obj: suspend CoroutineScope.() -> Unit = {
            try {
                withContext(dispatcher) {
                    block()
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                //logError(t)
            }
        }
        val oldJob: Job?
        val newJob: Job
        mutex.withLock {
            oldJob = job
            newJob = currentScope.launch(start = CoroutineStart.LAZY, block = obj)
            job = newJob
        }
        try {
            oldJob?.cancelAndJoin()
        } catch (t: Throwable) {
            newJob.cancel()
            withContext(NonCancellable) {
                mutex.withLock {
                    if (job === newJob) job = null
                }
            }
            throw t
        }
        newJob.start()
    }
}

/** Multiple active jobs with labels, cancelling the old job if a new one is launched with the same label */
data class MultiActiveQuery<T>(
    val dispatcher: CoroutineDispatcher,
    private var supervisor: Job = SupervisorJob(),
    private val mutex: Mutex = Mutex(),
    private val queries: MutableMap<T, Job> = mutableMapOf()
) {
    fun cancelAllNow() {
        supervisor.cancelChildren()
    }

    suspend fun cancelAll() {
        val oldSupervisor: Job
        mutex.withLock {
            oldSupervisor = supervisor
            queries.clear()
            supervisor = SupervisorJob()
        }
        oldSupervisor.cancelAndJoin()
    }

    suspend fun cancelOne(label: T, message: String? = null) {
        val job = mutex.withLock {
            queries.remove(label)
        }
        job?.let {
            if (message != null) {
                it.cancel(message)
            } else {
                it.cancel()
            }
            it.join()
        }
    }

    suspend fun launch(label: T, block: suspend CoroutineScope.() -> Unit): Job {
        var newJob: Job? = null
        val obj: suspend CoroutineScope.() -> Unit = {
            try {
                withContext(dispatcher) {
                    block()
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
            } finally {
                withContext(NonCancellable) {
                    mutex.withLock {
                        // Clean up the key so we do not leak, but only if it's still this job
                        if (queries[label] === newJob) {
                            queries.remove(label)
                        }
                    }
                }
            }
        }

        val oldJob: Job?
        val launchedJob: Job
        mutex.withLock {
            val currentScope = CoroutineScope(currentCoroutineContext() + supervisor)
            oldJob = queries[label]
            launchedJob = currentScope.launch(start = CoroutineStart.LAZY, block = obj)
            newJob = launchedJob
            queries[label] = launchedJob
        }

        try {
            oldJob?.let { activeJob ->
                activeJob.cancel()
                activeJob.join()
            }
        } catch (t: Throwable) {
            launchedJob.cancel()
            withContext(NonCancellable) {
                mutex.withLock {
                    if (queries[label] === launchedJob) {
                        queries.remove(label)
                    }
                }
            }
            throw t
        }
        launchedJob.start()
        return launchedJob
    }

    suspend fun joinAll() {
        val activeJobs = mutex.withLock { queries.values.toList() }
        activeJobs.joinAll()
    }
}

/** Debounce Query to handle e.g. user search without spamming the endpoint */
data class DebounceQuery(
    private val pipe: MutableSharedFlow<String> = MutableSharedFlow(
        extraBufferCapacity = 64,
        replay = 64
    )
) {
    @OptIn(FlowPreview::class)
    suspend fun launch(collector: FlowCollector<String>) {
        pipe.debounce(200L.milliseconds).distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .collect(collector)
    }

    suspend fun emit(query: String) {
        this.pipe.emit(query)
    }
}

/**
 * This interface is used to mark each item as unique no matter the content.
 *
 * For UI, we might have to display the item as a list
 * To do this we use a randomized uuid to act as a unique "key" to act as a cheap hash function.
 * */
interface UniqueItem {
    val uuid: Uuid
}

/**
 * Allows the use of `UniqueItem by NonCopyUniqueItem()` on regular classes by using `Uuid.random()`
 *
 * HOWEVER: This is different from using `: UniqueItem` on a data class, because a `.copy(...)` will
 * generate a ***New*** `randomUuid` as opposed to keeping the same `randomUuid`.
 *
 * For data classes the preferred behavior is almost always:
 * `override val randomUuid : Uuid = Uuid.random()` and `: UniqueItem`
 * */
data class NonCopyUniqueItem(override val uuid: Uuid = Uuid.random()) : UniqueItem