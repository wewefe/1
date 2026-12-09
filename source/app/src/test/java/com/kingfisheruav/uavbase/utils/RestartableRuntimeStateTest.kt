package com.kingfisheruav.uavbase.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartableRuntimeStateTest {
    @Test
    fun `取消后允许重新启动运行时`() {
        val state = RestartableRuntimeState()

        assertTrue(state.markRuntimeStarted())
        assertFalse(state.markRuntimeStarted())

        state.markRuntimeStopped()

        assertTrue(state.markRuntimeStarted())
    }

    @Test
    fun `监听启动应保持幂等并在停止后允许重启`() {
        val state = RestartableRuntimeState()

        assertTrue(state.markListenerStarted())
        assertFalse(state.markListenerStarted())

        state.markListenerStopped()

        assertTrue(state.markListenerStarted())
    }
}
