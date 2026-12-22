package com.github.oxc.project.oxcintellijplugin.backend.lsp

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/** Limits recovery requests for a tool to [maxRestarts] within [window]. Not thread-safe. */
class LspServerRestartPolicy(
  private val maxRestarts: Int = MAX_RESTARTS,
  private val window: Duration = WINDOW,
  private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {

  private val grantedRestarts = ArrayDeque<ComparableTimeMark>()

  /** Whether a restart is allowed now. If it is, it counts towards the limit. */
  fun requestRestart(): RestartDecision {
    val now = timeSource.markNow()
    while (grantedRestarts.isNotEmpty() && now - grantedRestarts.first() >= window) {
      grantedRestarts.removeFirst()
    }
    if (grantedRestarts.size >= maxRestarts) return RestartDecision.BUDGET_EXHAUSTED

    grantedRestarts.addLast(now)
    return RestartDecision.RESTART
  }

  /** Forgets the earlier restarts, so that the full limit is available again. */
  fun reset() = grantedRestarts.clear()

  companion object {
    const val MAX_RESTARTS = 3
    val WINDOW = 1.minutes
  }
}

enum class RestartDecision {
  /** A recovery request was allowed and charged to the budget. */
  RESTART,

  /** The rolling restart budget is exhausted. */
  BUDGET_EXHAUSTED,
}
