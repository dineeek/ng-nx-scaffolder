package com.ngscaffolder.e2e

import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.ngscaffolder.actions.NewLibAction
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.generators.DataAccessLibScaffold
import com.ngscaffolder.generators.FeatureLibOptions
import com.ngscaffolder.generators.FeatureLibScaffold
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.ModelLibScaffold
import com.ngscaffolder.generators.ScaffoldUi
import com.ngscaffolder.generators.UiLibScaffold
import com.ngscaffolder.generators.UtilLibScaffold
import java.io.File

class ScaffoldE2ETest : BasePlatformTestCase() {

    private lateinit var workspace: File
    private lateinit var libsDir: String
    private lateinit var scope: String
    private lateinit var ui: RecordingUi

    override fun setUp() {
        super.setUp()
        workspace = File(System.getProperty("nx.e2e.workspace")).canonicalFile
        libsDir = System.getProperty("nx.e2e.libsDir")
        scope = Regex("\"name\"\\s*:\\s*\"(@[^/]+)/").find(File(workspace, "package.json").readText())!!.groupValues[1]
        VfsRootAccess.allowRootAccess(testRootDisposable, workspace.path)
        File(workspace, "$libsDir/e2e").mkdirs()
        ui = RecordingUi()
    }

    fun `test feature lib with store, facade, form and routing`() {
        val options = FeatureLibOptions(
            name = "orders",
            prefix = "app",
            hasStore = true,
            hasFacade = true,
            hasForm = true,
            hasRouting = true,
        )
        scaffold(FeatureLibScaffold(options, "orders-feature", publishable = false, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("orders-feature")
    }

    fun `test feature lib with no optional layer`() {
        val options = FeatureLibOptions(
            name = "user-profile",
            prefix = "app",
            hasStore = false,
            hasFacade = false,
            hasForm = false,
            hasRouting = false,
        )
        scaffold(FeatureLibScaffold(options, "user-profile-feature", publishable = false, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("user-profile-feature")
    }

    fun `test data access lib`() {
        scaffold(DataAccessLibScaffold("orders", "orders-data-access", publishable = false, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("orders-data-access")
    }

    fun `test model lib`() {
        scaffold(ModelLibScaffold("orders", "orders-model", publishable = false))

        assertLibOnDisk("orders-model")
    }

    fun `test ui lib`() {
        scaffold(UiLibScaffold("order-card", "order-card-ui", "app", publishable = false, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("order-card-ui")
    }

    fun `test util lib`() {
        scaffold(UtilLibScaffold("date-helpers", "date-helpers-util", publishable = false, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("date-helpers-util")
    }

    fun `test publishable ui lib leaves no publishing side effects in the workspace root`() {
        val hadVerdaccio = File(workspace, ".verdaccio").exists()
        val hadRootProjectJson = File(workspace, "project.json").exists()
        scaffold(UiLibScaffold("badge", "badge-ui", "app", publishable = true, nxGenerator = ANGULAR_LIBRARY))

        assertLibOnDisk("badge-ui")
        assertEquals(hadVerdaccio, File(workspace, ".verdaccio").exists())
        assertEquals(hadRootProjectJson, File(workspace, "project.json").exists())
    }

    private fun scaffold(lib: LibScaffold) {
        val rootFilesBefore = RESTORED_ROOT_FILES.associateWith { readOrNull(it) }
        val directory = LocalFileSystem.getInstance().refreshAndFindFileByPath("${workspace.path}/$libsDir/e2e")!!
        val dataContext = SimpleDataContext.builder()
            .add(CommonDataKeys.PROJECT, project)
            .add(CommonDataKeys.VIRTUAL_FILE, directory)
            .build()
        val action = FixedLibAction(lib, ui)
        action.actionPerformed(TestActionEvent.createTestEvent(action, dataContext))

        assertEquals("errors shown to the user", emptyList<Pair<String, String>>(), ui.errors)
        assertEquals("root files nx must not change", rootFilesBefore, RESTORED_ROOT_FILES.associateWith { readOrNull(it) })
    }

    private fun assertLibOnDisk(libName: String) {
        val libPath = "$libsDir/e2e/$libName"
        val missing = ui.previewed.map { it.path }.filterNot { File(workspace, it).exists() }
        val sourcesOnDisk = File(workspace, "$libPath/src/lib").walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(workspace).invariantSeparatorsPath }
            .toSortedSet()
        val sourcesInPreview = ui.previewed.map { it.path }.filter { it.startsWith("$libPath/src/lib/") }.toSortedSet()

        assertEquals("previewed files missing on disk", emptyList<String>(), missing)
        assertEquals("sources on disk differ from the preview", sourcesInPreview, sourcesOnDisk)
        assertFalse("nested nx output left behind", File(workspace, "$libPath/$libName").exists())
        val tsconfigBase = File(workspace, "tsconfig.base.json").readText()
        assertTrue(
            "tsconfig.base.json has no $scope alias for $libPath:\n$tsconfigBase",
            Regex("\"$scope/[^\"]+\"\\s*:\\s*\\[\\s*\"(\\./)?$libPath/src/index\\.ts\"").containsMatchIn(tsconfigBase),
        )
        val projectJson = File(workspace, "$libPath/project.json")

        if (projectJson.exists()) {
            assertTrue("project.json sourceRoot is not $libPath/src", "\"$libPath/src\"" in projectJson.readText())
        }
    }

    private fun readOrNull(rootFile: String): String? = File(workspace, rootFile).takeIf { it.exists() }?.readText()

    private class FixedLibAction(private val lib: LibScaffold, private val ui: ScaffoldUi) : NewLibAction() {
        override fun askForLib(project: Project): LibScaffold = lib

        override fun createUi(project: Project): ScaffoldUi = ui
    }

    private class RecordingUi : ScaffoldUi {
        var previewed: List<PreviewEntry> = emptyList()
        val errors = mutableListOf<Pair<String, String>>()

        override fun confirmPreview(entries: List<PreviewEntry>): Boolean {
            previewed = entries
            return true
        }

        override fun showError(title: String, message: String) {
            errors.add(title to message)
        }
    }

    private companion object {
        const val ANGULAR_LIBRARY = "@nx/angular:library"
        val RESTORED_ROOT_FILES = listOf("nx.json", "package.json", "package-lock.json", ".prettierignore")
    }
}
