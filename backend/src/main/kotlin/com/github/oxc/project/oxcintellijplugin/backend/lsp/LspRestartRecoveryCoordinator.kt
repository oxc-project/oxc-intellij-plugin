package com.github.oxc.project.oxcintellijplugin.backend.lsp

/** Coalesces recovery signals while ensuring signals during a scan trigger another scan. */
class LspRestartRecoveryCoordinator(
  private val scheduleDrain: (() -> Unit) -> Unit,
  private val reconcile: () -> Unit,
) {

  private val lock = Any()

  private var dirty = false

  private var drainScheduled = false

  fun request() {
    val shouldSchedule = synchronized(lock) {
      dirty = true
      if (drainScheduled) {
        false
      }
      else {
        drainScheduled = true
        true
      }
    }
    if (shouldSchedule) scheduleDrain(::drain)
  }

  private fun drain() {
    while (true) {
      synchronized(lock) { dirty = false }
      reconcile()

      val rescan = synchronized(lock) {
        if (dirty) {
          true
        }
        else {
          drainScheduled = false
          false
        }
      }
      if (!rescan) return
    }
  }
}
