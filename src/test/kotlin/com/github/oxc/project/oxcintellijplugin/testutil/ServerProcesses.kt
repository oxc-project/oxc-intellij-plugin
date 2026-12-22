package com.github.oxc.project.oxcintellijplugin.testutil

import com.github.oxc.project.oxcintellijplugin.backend.tool.ToolLspClientDescriptor
import com.intellij.openapi.application.ApplicationManager
import com.intellij.platform.lsp.api.LspClient
import com.intellij.testFramework.PlatformTestUtil

/** Ends the server's process without going through the platform, as killing it outside the IDE does. */
fun terminateServerProcess(server: LspClient) {
  val processHandler = (server.descriptor as ToolLspClientDescriptor).processHandlerForTest
                       ?: throw AssertionError("The language server process has not started")
  val destroy = ApplicationManager.getApplication().executeOnPooledThread { processHandler.destroyProcess() }
  PlatformTestUtil.waitForFuture(destroy, 30_000)
}
