package com.kingfisheruav.uavbase.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One opportunity to apply the legacy default per confirmed methane connection. */
internal class AlarmSnapshotInitialization<P : Any> {
    val photos = AlarmPhotoPolicy()
    data class Connection<P>(val port: P, val generation: Long)

    private val active = MutableStateFlow<Connection<P>?>(null)
    val connection = active.asStateFlow()
    private var generation = 0L
    private var pending = false
    private val commandsBeforeIdentification = mutableSetOf<P>()

    @Synchronized
    fun bind(port: P) {
        if (active.value?.port == port) return
        pending = !commandsBeforeIdentification.remove(port)
        photos.connect(++generation)
        active.value = Connection(port, generation)
    }

    @Synchronized
    fun disconnect(port: P) {
        commandsBeforeIdentification.remove(port)
        if (active.value?.port == port) {
            photos.connect(null)
            active.value = null
        }
    }

    @Synchronized
    fun clear() {
        photos.connect(null)
        active.value = null
        commandsBeforeIdentification.clear()
    }

    @Synchronized
    fun explicitCommand(port: P) {
        if (active.value?.port == port) pending = false
        else commandsBeforeIdentification.add(port)
    }

    @Synchronized
    fun explicitObservation(connection: Connection<P>) {
        if (active.value == connection) pending = false
    }

    @Synchronized
    fun observe(connection: Connection<P>, scanning: Boolean, photo: Int?, requireSentFilter: Boolean = false, enable: () -> Unit) {
        if (!pending || active.value != connection) return
        if (!scanning && photo != 0 && photo != 1) return
        if (requireSentFilter && !scanning && photo == 0) {
            photos.withSentFilter(connection.generation) {
                pending = false
                enable()
            }
            return
        }
        pending = false
        if (!scanning && photo == 0) enable()
    }
}
