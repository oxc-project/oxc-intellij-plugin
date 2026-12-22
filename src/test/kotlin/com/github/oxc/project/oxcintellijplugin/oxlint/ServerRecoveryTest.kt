package com.github.oxc.project.oxcintellijplugin.oxlint

import com.github.oxc.project.oxcintellijplugin.backend.lsp.LspServerRestartPolicy
import com.github.oxc.project.oxcintellijplugin.backend.oxlint.lsp.OxlintLspIntegrationProvider
import com.github.oxc.project.oxcintellijplugin.backend.oxlint.settings.OxlintSettings
import com.github.oxc.project.oxcintellijplugin.shared.ConfigurationMode
import com.github.oxc.project.oxcintellijplugin.shared.OxcTool
import com.github.oxc.project.oxcintellijplugin.shared.OxcToolApi
import com.github.oxc.project.oxcintellijplugin.testutil.OxcFixtureTestCase
import com.github.oxc.project.oxcintellijplugin.testutil.terminateServerProcess
import com.github.oxc.project.oxcintellijplugin.testutil.terminateServerProcessesTogether
import com.github.oxc.project.oxcintellijplugin.testutil.waitUntil
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.platform.project.projectId
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestActionEvent
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking

/** Uses a server with scripted answers. Needs Node on PATH. */
class ServerRecoveryTest : OxcFixtureTestCase() {

  fun testUnexpectedStopOfOneServerLeavesEveryRootWithARunningServer() {
    startServersInTwoRoots()

    terminateServerInAAndWaitForNewServers()
  }

  /** If each of the two stops used up a restart, the limit would be reached before the last round. */
  fun testServersKilledTogetherShareOneRestart() {
    startServersInTwoRoots()

    repeat(LspServerRestartPolicy.MAX_RESTARTS) {
      waitForNewServersAfter { terminateServerProcessesTogether(servers()) }
    }
  }

  fun testServerThatStopsAfterTheLastAllowedRestartStaysStoppedAndTheOtherKeepsRunning() {
    startServersInTwoRoots()
    repeat(LspServerRestartPolicy.MAX_RESTARTS) { terminateServerInAAndWaitForNewServers() }
    val lastServers = servers().toSet()
    val stoppedServer = serverIn("a")

    terminateServerProcess(stoppedServer)
    waitUntil("the server has stopped") { stoppedServer.state == LspServerState.ShutdownUnexpectedly }
    waitForAnyRestart()

    assertEquals(lastServers, servers().toSet())
    assertEquals(listOf("b"), runningRoots())
  }

  fun testRestartActionResetsTheRestartLimit() {
    startServersInTwoRoots()
    repeat(LspServerRestartPolicy.MAX_RESTARTS) { terminateServerInAAndWaitForNewServers() }

    waitForNewServersAfter {
      val projectId = project.projectId()
      val restart = ApplicationManager.getApplication().executeOnPooledThread {
        runBlocking { OxcToolApi.getInstance().restart(projectId, OxcTool.OXLINT) }
      }
      PlatformTestUtil.waitForFuture(restart, 30_000)
    }

    terminateServerInAAndWaitForNewServers()
  }

  fun testWidgetRestartButtonResetsTheRestartLimit() {
    startServersInTwoRoots()
    repeat(LspServerRestartPolicy.MAX_RESTARTS) { terminateServerInAAndWaitForNewServers() }
    val restartedServer = serverIn("a")

    clickWidgetRestartButton(restartedServer)
    waitUntil("the restarted root has a new server") {
      runningRoots() == listOf("a", "b") && serverIn("a") !== restartedServer
    }

    terminateServerInAAndWaitForNewServers()
  }

  fun testServerThatFailsToInitializeIsNotRestarted() {
    val settings = OxlintSettings.getInstance(project)
    settings.state.configurationMode = ConfigurationMode.MANUAL
    settings.state.binaryPath = FAKE_SERVER.absolutePath
    myFixture.addFileToProject("fake-server.json", """{ "failInitialize": true }""")
    myFixture.addFileToProject("index.js", "")

    myFixture.configureFromTempProjectFile("index.js")
    waitUntil("the server has failed") { servers().singleOrNull()?.state == LspServerState.ShutdownUnexpectedly }
    val failedServer = servers().single()
    waitForAnyRestart()

    assertSame(failedServer, servers().single())
    val requests = Files.readAllLines(Path.of(failedServer.descriptor.roots.single().path, "requests.log"))
    assertSize(1, requests.filter { "\"method\":\"initialize\"" in it })
  }

  private fun startServersInTwoRoots() {
    for (folder in listOf("a", "b")) {
      addPackageWithOwnServer(folder)
      myFixture.configureFromTempProjectFile("$folder/index.js")
    }
    waitUntil("both servers are running") { runningRoots() == listOf("a", "b") }
  }

  /** The platform can only stop all of a tool's servers, so the healthy one is replaced too. */
  private fun terminateServerInAAndWaitForNewServers() =
    waitForNewServersAfter { terminateServerProcess(serverIn("a")) }

  private fun waitForNewServersAfter(action: () -> Unit) {
    val earlier = servers().toSet()
    action()
    waitUntil("both roots have a new server") {
      runningRoots() == listOf("a", "b") && servers().none { it in earlier }
    }
  }

  /** The new UI puts the buttons on the item's action, and the old UI makes the item a group of them. */
  private fun clickWidgetRestartButton(server: LspClient) {
    val file = myFixture.findFileInTempDir("${rootName(server)}/index.js")
    val item = OxlintLspIntegrationProvider().createWidgetItem(server, file).createWidgetAction()
    val buttons = item.templatePresentation.getClientProperty(ActionUtil.INLINE_ACTIONS)
                  ?: (item as DefaultActionGroup).getChildren(ActionManager.getInstance()).toList()
    val restart = buttons.single { it.templatePresentation.icon === AllIcons.Actions.StopAndRestart }
    restart.actionPerformed(TestActionEvent.createTestEvent(restart))
  }

  /** Gives a restart the time to happen, so that its absence means something. */
  private fun waitForAnyRestart() {
    repeat(20) {
      PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
      Thread.sleep(100)
    }
  }

  /** The `package.json` beside `node_modules` is what makes the package lookup find the folder's own copy. */
  private fun addPackageWithOwnServer(folder: String) {
    myFixture.addFileToProject("$folder/package.json", """{ "name": "$folder", "devDependencies": { "oxlint": "1.0.0" } }""")
    myFixture.addFileToProject("$folder/node_modules/oxlint/package.json",
      """{ "name": "oxlint", "version": "1.0.0", "bin": "bin/oxlint" }""")
    myFixture.addFileToProject("$folder/node_modules/oxlint/bin/oxlint", FAKE_SERVER.readText())
    myFixture.addFileToProject("$folder/index.js", "")
  }

  private fun runningRoots(): List<String> =
    servers().filter { it.state == LspServerState.Running }.map(::rootName).sorted()

  private fun serverIn(root: String): LspClient = servers().single { rootName(it) == root }

  private fun rootName(server: LspClient): String = server.descriptor.roots.single().name

  private fun servers(): Collection<LspClient> =
    LspClientManager.getInstance(project).getClients(OxlintLspIntegrationProvider::class.java)

  private companion object {
    val FAKE_SERVER = File("src/test/testData/oxlint/fix-all/fake-server.js")
  }
}
