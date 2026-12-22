package com.github.oxc.project.oxcintellijplugin.backend.lsp

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test

class LspServerRestartPolicyTest {

  private val timeSource = TestTimeSource()

  private val policy = LspServerRestartPolicy(maxRestarts = 3, window = 1.seconds, timeSource = timeSource)

  @Test
  fun requestsWithinTheBudget_areAllowed() {
    repeat(3) {
      assertEquals(RestartDecision.RESTART, policy.requestRestart())
      timeSource += 100.milliseconds
    }
  }

  @Test
  fun requestsBeyondTheBudget_areRefused() {
    repeat(3) { policy.requestRestart() }

    assertEquals(RestartDecision.BUDGET_EXHAUSTED, policy.requestRestart())
  }

  @Test
  fun reset_allowsTheFullBudgetAgain() {
    repeat(4) { policy.requestRestart() }

    policy.reset()

    repeat(3) { assertEquals(RestartDecision.RESTART, policy.requestRestart()) }
    assertEquals(RestartDecision.BUDGET_EXHAUSTED, policy.requestRestart())
  }

  @Test
  fun restartBudgetRecoversAfterItsWindow() {
    val oneRestartPolicy = LspServerRestartPolicy(maxRestarts = 1, window = 1.seconds, timeSource = timeSource)
    assertEquals(RestartDecision.RESTART, oneRestartPolicy.requestRestart())
    timeSource += 1.seconds

    assertEquals(RestartDecision.RESTART, oneRestartPolicy.requestRestart())
  }
}
