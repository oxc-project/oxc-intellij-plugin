package com.github.oxc.project.oxcintellijplugin.backend.lsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LspRestartRecoveryCoordinatorTest {

  @Test
  fun queuedSignals_shareOneDrain() {
    val scheduledDrains = ArrayDeque<() -> Unit>()
    var scans = 0
    val coordinator = LspRestartRecoveryCoordinator(scheduledDrains::addLast) { scans++ }

    coordinator.request()
    coordinator.request()
    assertEquals(1, scheduledDrains.size)

    scheduledDrains.removeFirst().invoke()

    assertEquals(1, scans)
  }

  @Test
  fun staleWakeup_doesNotHideAnotherCurrentFailure() {
    val scheduledDrains = ArrayDeque<() -> Unit>()
    var currentFailures = setOf("root-a", "root-b")
    var restartRequested = false
    val coordinator = LspRestartRecoveryCoordinator(scheduledDrains::addLast) {
      restartRequested = currentFailures.isNotEmpty()
    }

    coordinator.request()
    coordinator.request()
    currentFailures = setOf("root-b")
    scheduledDrains.removeFirst().invoke()

    assertTrue(restartRequested)
  }

  @Test
  fun signalDuringDrain_triggersAnotherScanBeforeGoingIdle() {
    val scheduledDrains = ArrayDeque<() -> Unit>()
    var scans = 0
    lateinit var coordinator: LspRestartRecoveryCoordinator
    coordinator = LspRestartRecoveryCoordinator(scheduledDrains::addLast) {
      scans++
      if (scans == 1) coordinator.request()
    }

    coordinator.request()
    scheduledDrains.removeFirst().invoke()

    assertEquals(2, scans)
    assertTrue(scheduledDrains.isEmpty())
  }

  @Test
  fun signalAfterDrain_schedulesAnotherPass() {
    val scheduledDrains = ArrayDeque<() -> Unit>()
    var scans = 0
    val coordinator = LspRestartRecoveryCoordinator(scheduledDrains::addLast) { scans++ }

    coordinator.request()
    scheduledDrains.removeFirst().invoke()
    coordinator.request()

    assertEquals(1, scheduledDrains.size)
    scheduledDrains.removeFirst().invoke()
    assertEquals(2, scans)
  }
}
