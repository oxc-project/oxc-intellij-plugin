package com.github.oxc.project.oxcintellijplugin.backend.tool

import com.github.oxc.project.oxcintellijplugin.backend.OxcBackendBundle
import com.github.oxc.project.oxcintellijplugin.shared.OxcIcons
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.AnActionWrapper
import com.intellij.openapi.components.service
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.lsWidget.LspClientWidgetItem

/**
 * The tool's item in the language services status bar widget.
 *
 * The platform's item opens a page by its class, and adds the settings button only when it has one, but the
 * page classes are in the frontend module, so the backend module can't access the class. This opens
 * the page by its id instead.
 *
 * The widget keeps the icon after the plugin's items are gone; [ToolWidgetUnloader] clears it before an unload.
 */
internal class ToolWidgetItem(
  lspClient: LspClient,
  currentFile: VirtualFile?,
  private val definition: ToolDefinition,
) : LspClientWidgetItem(lspClient, currentFile, OxcIcons.OxcRound) {

  override fun createWidgetMainAction(): AnAction =
    DumbAwareAction.create(widgetActionText, OxcIcons.OxcRound, ::openSettings)

  /**
   * The platform restarts the server itself, so nothing else tells the plugin that the user asked for it.
   * The button is Stop for some servers, and resetting the budget then does no harm.
   */
  override fun createStopOrRestartAction(): AnAction? = super.createStopOrRestartAction()?.let {
    object : AnActionWrapper(it) {
      override fun actionPerformed(e: AnActionEvent) {
        lspClient.project.service<ToolServerStarter>().resetRestartBudget(definition)
        super.actionPerformed(e)
      }
    }
  }

  /** After the platform's own buttons, where its settings button would be. */
  override fun createWidgetInlineActions(): List<AnAction> =
    super.createWidgetInlineActions() + DumbAwareAction.create(
      OxcBackendBundle.message("widget.open.settings.label"),
      AllIcons.General.Settings,
      ::openSettings,
    )

  private fun openSettings(event: AnActionEvent) {
    val project = event.project ?: return
    ShowSettingsUtil.getInstance().showSettingsDialog(
      project,
      { (it as? SearchableConfigurable)?.id == definition.configurableId },
      null,
    )
  }
}
