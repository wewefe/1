package com.kingfisheruav.uavbase.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PilotVideoSubscriptionTest {
    @Test fun enhancedReplayRequiresOneKnownChannelAndConsumer() {
        val camera = "PORT_1"
        val other = "FPV"
        val sources = listOf(camera to 3, other to 1)
        assertTrue(hasExclusivePilotChannel(camera, 3, sources, 1))
        assertFalse(hasExclusivePilotChannel(camera, 3, sources, 2))
        assertFalse(hasExclusivePilotChannel(camera, 3, sources, 0))
        assertFalse(hasExclusivePilotChannel(camera, 3, sources + (other to 3), 1))
        assertFalse(hasExclusivePilotChannel(camera, 3, sources + (null to 3), 1))
        assertFalse(hasExclusivePilotChannel(camera, 3, sources + (camera to 4), 1))
        assertFalse(hasExclusivePilotChannel(camera, 4, sources, 1))
    }
    @Test fun releaseCanRecoverOnFirstConnectionAndReconnect() {
        val release = "com.dji:dji-sdk-v5-aircraft:5.21.0"
        assertFalse(supportsPilotVideoReplay(release, 0))
        assertTrue(supportsPilotVideoReplay(release, 1))
        assertTrue(supportsPilotVideoReplay(release, 4))
    }

    @Test fun betaKeepsItsReconnectOnlyPolicyAndUnknownBuildsUseTheSdkFallback() {
        val beta = "aircraft-release-5.21.0_beta2_2456_sec.aar"
        assertFalse(supportsPilotVideoReplay(beta, 1))
        assertTrue(supportsPilotVideoReplay(beta, 2))
        assertFalse(supportsPilotVideoReplay("com.dji:dji-sdk-v5-aircraft:5.22.0", 2))
    }
}
