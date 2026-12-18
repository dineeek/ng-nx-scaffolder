package com.ngscaffolder.actions

import com.intellij.notification.Notification
import com.intellij.notification.Notifications
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.generators.AngularNaming
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.ScaffoldUi
import com.ngscaffolder.generators.UiLibScaffold
import com.ngscaffolder.generators.WorkspaceTools
import java.io.File
import kotlin.io.path.createTempDirectory

class NewLibActionTest : BasePlatformTestCase() {

    private lateinit var workspace: File
    private lateinit var ui: RecordingUi
    private lateinit var action: AskCountingAction

    override fun setUp() {
        super.setUp()
        workspace = createTempDirectory("new-lib-action").toFile().canonicalFile
        VfsRootAccess.allowRootAccess(testRootDisposable, workspace.path)
        File(workspace, "nx.json").writeText("{}\n")
        ui = RecordingUi()
        action = AskCountingAction(ui)
    }

    override fun tearDown() {
        try {
            val editors = FileEditorManager.getInstance(project)
            editors.openFiles.forEach { editors.closeFile(it) }
            workspace.deleteRecursively()
        } finally {
            super.tearDown()
        }
    }

    fun `test asks for the library inside libs`() {
        perform("libs/shop")

        assertEmpty(ui.errors)
        assertEquals(1, action.askCount)
    }

    fun `test asks for the library inside packages`() {
        perform("packages/shop")

        assertEmpty(ui.errors)
        assertEquals(1, action.askCount)
    }

    fun `test asks for the library inside the libs dir set in nx json`() {
        File(workspace, "nx.json").writeText("{ \"workspaceLayout\": { \"libsDir\": \"modules\" } }\n")
        perform("modules/shop")

        assertEmpty(ui.errors)
        assertEquals(1, action.askCount)
    }

    fun `test refuses a folder outside the library folders`() {
        perform("apps/shop")

        assertEquals(
            listOf("Invalid Location" to "Libraries must be created inside the 'libs' or 'packages' folder."),
            ui.errors,
        )
        assertEquals(0, action.askCount)
    }

    fun `test refuses a folder that only starts with libs`() {
        perform("libs-old/shop")

        assertEquals("Invalid Location", ui.errors.single().first)
        assertEquals(0, action.askCount)
    }

    fun `test refuses a folder that already is a library`() {
        File(workspace, "libs/shop/orders-ui").mkdirs()
        File(workspace, "libs/shop/orders-ui/project.json").writeText("{}\n")
        perform("libs/shop/orders-ui")

        assertEquals(listOf("Invalid Location" to "This folder already contains a library."), ui.errors)
        assertEquals(0, action.askCount)
    }

    fun `test refuses a folder outside any nx workspace`() {
        File(workspace, "nx.json").delete()
        perform("libs/shop")

        assertEquals("Nx Workspace Not Found", ui.errors.single().first)
        assertEquals(0, action.askCount)
    }

    fun `test refuses a library name that already exists in the folder`() {
        File(workspace, "libs/shop/orders-ui").mkdirs()
        action.lib = NamedLib("orders-ui")
        perform("libs/shop")

        assertEquals(
            listOf("Duplicate Library" to "Library 'orders-ui' already exists in this directory."),
            ui.errors,
        )
    }

    fun `test a library folder deleted outside the ide is no duplicate`() {
        val deletedLib = File(workspace, "libs/shop/orders-ui").apply { mkdirs() }
        LocalFileSystem.getInstance().refreshAndFindFileByPath(deletedLib.path)
        deletedLib.deleteRecursively()
        action.lib = NamedLib("orders-ui")
        val failure = runCatching { perform("libs/shop") }.exceptionOrNull()

        assertEmpty(ui.errors)
        assertEquals("nx arguments requested", failure?.message)
    }

    fun `test a publishable library without ng-packagr raises a notice next to the success message`() {
        installNx()
        action.lib = UiLibScaffold("badge", "badge-ui", "app", publishable = true, nxGenerator = "@nx/angular:library")
        val titles = collectNotificationTitles()
        perform("libs/shop")

        assertEmpty(ui.errors)
        assertTrue(File(workspace, "libs/shop/badge-ui/src/lib/badge/badge.component.ts").exists())
        assertEquals(listOf("Library created", "ng-packagr is not installed"), titles)
    }

    fun `test a publishable library with ng-packagr installed raises only the success message`() {
        installNx()
        File(workspace, "node_modules/ng-packagr").mkdirs()
        File(workspace, "node_modules/ng-packagr/package.json").writeText("{ \"name\": \"ng-packagr\" }\n")
        action.lib = UiLibScaffold("badge", "badge-ui", "app", publishable = true, nxGenerator = "@nx/angular:library")
        val titles = collectNotificationTitles()
        perform("libs/shop")

        assertEmpty(ui.errors)
        assertEquals(listOf("Library created"), titles)
    }

    private fun installNx() {
        val nxDir = File(workspace, "node_modules/nx")
        File(nxDir, "dist/bin").mkdirs()
        File(nxDir, "package.json").writeText("{ \"name\": \"nx\", \"version\": \"24.1.0\", \"bin\": { \"nx\": \"./dist/bin/nx.js\" } }\n")
        File(nxDir, "dist/bin/nx.js").writeText(
            """
            const fs = require('fs');
            const path = require('path');
            const args = process.argv.slice(2);
            const directory = args.find(arg => arg.startsWith('--directory=')).slice('--directory='.length);
            const name = args.find(arg => arg.startsWith('--name=')).slice('--name='.length);
            const component = path.join(directory, 'src/lib', name, name + '.component');

            if (args.includes('--dry-run')) {
              console.log('CREATE ' + directory + '/project.json');
              console.log('CREATE ' + directory + '/src/index.ts');
              console.log('CREATE ' + component + '.ts');
              console.log('CREATE ' + component + '.html');
            } else {
              fs.mkdirSync(path.dirname(component), { recursive: true });
              fs.writeFileSync(path.join(directory, 'project.json'), '{}');
              fs.writeFileSync(path.join(directory, 'src/index.ts'), '');
              fs.writeFileSync(component + '.ts', '');
              fs.writeFileSync(component + '.html', '');
            }
            """.trimIndent(),
        )
    }

    private fun collectNotificationTitles(): List<String> {
        val titles = mutableListOf<String>()
        project.messageBus.connect(testRootDisposable).subscribe(
            Notifications.TOPIC,
            object : Notifications {
                override fun notify(notification: Notification) {
                    titles.add(notification.title)
                }
            },
        )

        return titles
    }

    private fun perform(relativePath: String) {
        File(workspace, relativePath).mkdirs()
        val directory = LocalFileSystem.getInstance().refreshAndFindFileByPath("${workspace.path}/$relativePath")!!
        val dataContext = SimpleDataContext.builder()
            .add(CommonDataKeys.PROJECT, project)
            .add(CommonDataKeys.VIRTUAL_FILE, directory)
            .build()
        action.actionPerformed(TestActionEvent.createTestEvent(action, dataContext))
    }

    private class AskCountingAction(private val ui: ScaffoldUi) : NewLibAction() {
        var askCount = 0
        var lib: LibScaffold? = null

        override fun askForLib(project: Project): LibScaffold? {
            askCount++
            return lib
        }

        override fun createUi(project: Project): ScaffoldUi = ui
    }

    private class NamedLib(override val libName: String) : LibScaffold {
        override val typeLabel = "UI"
        override val nxGenerator = "@nx/angular:library"
        override val requiredBuildPackage: String? = null

        override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> =
            error("nx arguments requested")

        override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> =
            error("preview requested")

        override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
            error("generation requested")
    }

    private class RecordingUi : ScaffoldUi {
        val errors = mutableListOf<Pair<String, String>>()

        override fun confirmPreview(entries: List<PreviewEntry>): Boolean = true

        override fun showError(title: String, message: String) {
            errors.add(title to message)
        }
    }
}
