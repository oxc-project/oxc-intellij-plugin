package com.github.oxc.project.oxcintellijplugin.backend.lsp

import com.intellij.platform.lsp.api.LspServerListener

/** Requests a recovery when a server stops without the plugin, the platform or the user stopping it. */
class OxcLspServerRestartListener(private val requestRecovery: () -> Unit) : LspServerListener {

  override fun serverStopped(shutdownNormally: Boolean) {
    if (!shutdownNormally) requestRecovery()
  }
}
