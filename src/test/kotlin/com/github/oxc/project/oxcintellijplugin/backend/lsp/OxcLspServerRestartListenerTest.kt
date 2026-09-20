package com.github.oxc.project.oxcintellijplugin.backend.lsp

import com.github.oxc.project.oxcintellijplugin.backend.tool.ToolLspClientDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

  @Test
  fun sharedToolDescriptorProvidesTheRestartListener() {
    assertNotNull(ToolLspClientDescriptor::class.java.getDeclaredMethod("getLspServerListener"))
  }
}
