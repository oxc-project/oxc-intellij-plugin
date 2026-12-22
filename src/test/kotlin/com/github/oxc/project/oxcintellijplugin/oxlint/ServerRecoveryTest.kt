package com.github.oxc.project.oxcintellijplugin.oxlint

import com.github.oxc.project.oxcintellijplugin.backend.oxlint.lsp.OxlintLspIntegrationProvider
import com.github.oxc.project.oxcintellijplugin.backend.oxlint.settings.OxlintSettings
import com.github.oxc.project.oxcintellijplugin.shared.ConfigurationMode
import com.github.oxc.project.oxcintellijplugin.testutil.OxcFixtureTestCase
import com.github.oxc.project.oxcintellijplugin.testutil.terminateServerProcess
import com.github.oxc.project.oxcintellijplugin.testutil.waitUntil
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.testFramework.PlatformTestUtil
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** Uses a server with scripted answers. Needs Node on PATH. */
class ServerRecoveryTest : OxcFixtureTestCase() {

  fun testUnexpectedStopOfOneServerLeavesEveryRootWithARunningServer() {
    for (folder in listOf("a", "b")) {
      addPackageWithOwnServer(folder)
      myFixture.configureFromTempProjectFile("$folder/index.js")
    }
    waitUntil("both servers are running") { runningRoots() == listOf("a", "b") }
    val firstServers = servers().toSet()

    terminateServerProcess(firstServers.single { rootName(it) == "a" })

    waitUntil("both roots have a new server") {
      runningRoots() == listOf("a", "b") && servers().none { it in firstServers }
    }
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
    // Gives a restart the time to happen, so that its absence means something.
    repeat(20) {
      PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
      Thread.sleep(100)
    }

    assertSame(failedServer, servers().single())
    val requests = Files.readAllLines(Path.of(failedServer.descriptor.roots.single().path, "requests.log"))
    assertSize(1, requests.filter { "\"method\":\"initialize\"" in it })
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

  private fun rootName(server: LspClient): String = server.descriptor.roots.single().name

  private fun servers(): Collection<LspClient> =
    LspClientManager.getInstance(project).getClients(OxlintLspIntegrationProvider::class.java)

  private companion object {
    val FAKE_SERVER = File("src/test/testData/oxlint/fix-all/fake-server.js")
  }
}
