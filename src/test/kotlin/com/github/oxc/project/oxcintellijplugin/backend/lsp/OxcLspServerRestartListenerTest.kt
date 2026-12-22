package com.github.oxc.project.oxcintellijplugin.backend.lsp

import org.junit.Assert.assertEquals
import org.junit.Test

class OxcLspServerRestartListenerTest {

  private var restartRequests = 0

  @Test
  fun unexpectedStop_requestsRecovery() {
    val listener = OxcLspServerRestartListener { restartRequests++ }

    listener.serverStopped(false)

    assertEquals(1, restartRequests)
  }

  @Test
  fun requestedShutdown_requestsNothing() {
    val listener = OxcLspServerRestartListener { restartRequests++ }

    listener.serverStopped(true)

    assertEquals(0, restartRequests)
  }
}
