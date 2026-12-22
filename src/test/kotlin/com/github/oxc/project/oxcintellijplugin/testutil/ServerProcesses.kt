package com.github.oxc.project.oxcintellijplugin.testutil

import com.github.oxc.project.oxcintellijplugin.backend.tool.ToolLspClientDescriptor
import com.intellij.openapi.application.ApplicationManager
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.testFramework.PlatformTestUtil
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Ends the server's process without going through the platform, as killing it outside the IDE does. */
fun terminateServerProcess(server: LspClient) {
  PlatformTestUtil.waitForFuture(destroyServerProcess(server), 30_000)
}

/**
 * Ends the servers' processes at the same time, as `killall node` does. Blocks the UI thread until the
 * platform has seen all of them stop, so that recovery, which runs there, can't start before that.
 */
fun terminateServerProcessesTogether(servers: Collection<LspClient>) {
  servers.map(::destroyServerProcess).forEach { it.get(30, TimeUnit.SECONDS) }
  val deadline = TimeSource.Monotonic.markNow() + 30.seconds
  while (servers.any { it.state != LspServerState.ShutdownUnexpectedly }) {
    if (deadline.hasPassedNow()) throw AssertionError("Timed out waiting until the servers have stopped: $servers")
    Thread.sleep(10)
  }
}

/**
 * Forced, because `ProcessHandler.destroyProcess` only sends Ctrl+C on Windows at first, which a Node script can
 * survive.
 */
private fun destroyServerProcess(server: LspClient): Future<*> {
  val processHandler = (server.descriptor as ToolLspClientDescriptor).processHandlerForTest
                       ?: throw AssertionError("The language server process has not started")
  return ApplicationManager.getApplication().executeOnPooledThread { processHandler.process.destroyForcibly() }
}
