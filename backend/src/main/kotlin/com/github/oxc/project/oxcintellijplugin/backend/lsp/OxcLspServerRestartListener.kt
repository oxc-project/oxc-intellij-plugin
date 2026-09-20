package com.github.oxc.project.oxcintellijplugin.backend.lsp

import com.intellij.platform.lsp.api.LspServerListener

/** Uses a stop callback to trigger a reconciliation of the tool's current clients. */
class OxcLspServerRestartListener(private val requestRecovery: () -> Unit) : LspServerListener {

  override fun serverStopped(shutdownNormally: Boolean) {
    if (!shutdownNormally) requestRecovery()
  }
}
