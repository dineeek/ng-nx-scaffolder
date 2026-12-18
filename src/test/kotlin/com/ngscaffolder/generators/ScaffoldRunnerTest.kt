package com.ngscaffolder.generators

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.ngscaffolder.dialogs.PreviewEntry
import java.io.File
import kotlin.io.path.createTempDirectory

class ScaffoldRunnerTest : BasePlatformTestCase() {

    private lateinit var workspace: File
    private lateinit var ui: RecordingUi
    private lateinit var nx: FakeNx

    override fun setUp() {
        super.setUp()
        workspace = createTempDirectory("scaffold-runner").toFile().canonicalFile
        VfsRootAccess.allowRootAccess(testRootDisposable, workspace.path)
        File(workspace, "nx.json").writeText("{}\n")
        File(workspace, "package.json").writeText("{\n  \"name\": \"@org/source\"\n}\n")
        File(workspace, "package-lock.json").writeText("{ \"lockfileVersion\": 3 }\n")
        File(workspace, "tsconfig.base.json").writeText(EMPTY_TSCONFIG_BASE)
        File(workspace, ".prettierignore").writeText("/dist\n")
        File(workspace, "libs/shop").mkdirs()
        ui = RecordingUi()
        nx = FakeNx()
    }

    override fun tearDown() {
        try {
            workspace.deleteRecursively()
        } finally {
            super.tearDown()
        }
    }

    fun `test writes the custom files over the nx defaults`() {
        val file = scaffold()

        assertEquals("orders.component.ts", file?.name)
        assertTrue(File(workspace, "libs/shop/orders-ui/src/lib/orders/orders.component.spec.ts").exists())
        assertFalse(File(workspace, "libs/shop/orders-ui/src/lib/orders-ui").exists())
        assertEquals(
            "export { OrdersComponent } from './lib/orders/orders.component'\n",
            File(workspace, "libs/shop/orders-ui/src/index.ts").readText(),
        )
        assertEmpty(ui.errors)
    }

    fun `test follows nx when its default component has no type suffix`() {
        nx.hasTypeSuffix = false
        val file = scaffold()

        assertEquals("orders.ts", file?.name)
        assertEquals(
            listOf("orders.html", "orders.scss", "orders.spec.ts", "orders.ts"),
            File(workspace, "libs/shop/orders-ui/src/lib/orders").list()!!.sorted(),
        )
        assertEquals(
            "export { Orders } from './lib/orders/orders'\n",
            File(workspace, "libs/shop/orders-ui/src/index.ts").readText(),
        )
        assertContainsElements(ui.previewed.map { it.path }, "libs/shop/orders-ui/src/lib/orders/orders.ts")
    }

    fun `test previews the nx files without the defaults it replaces, plus the custom files`() {
        scaffold()

        val paths = ui.previewed.map { "${it.operation} ${it.path}" }
        assertContainsElements(
            paths,
            "CREATE libs/shop/orders-ui/project.json",
            "UPDATE tsconfig.base.json",
            "CREATE libs/shop/orders-ui/src/lib/orders/orders.component.ts",
            "CREATE libs/shop/orders-ui/src/index.ts",
        )
        assertDoesntContain(
            paths,
            "CREATE libs/shop/orders-ui/src/lib/orders-ui/orders-ui.component.ts",
            "CREATE libs/shop/orders-ui/src/lib/orders-ui/orders-ui.component.html",
            "UPDATE libs/shop/orders-ui/src/index.ts",
            "UPDATE nx.json",
        )
    }

    fun `test restores the root files nx changed and keeps the new tsconfig alias`() {
        scaffold()

        assertEquals("{}\n", File(workspace, "nx.json").readText())
        assertEquals("{\n  \"name\": \"@org/source\"\n}\n", File(workspace, "package.json").readText())
        assertEquals("{ \"lockfileVersion\": 3 }\n", File(workspace, "package-lock.json").readText())
        assertEquals("/dist\n", File(workspace, ".prettierignore").readText())
        assertTrue(File(workspace, "tsconfig.base.json").readText().contains("\"@org/orders-ui\""))
    }

    fun `test removes the verdaccio folder and root project json that nx created`() {
        nx.createsPublishingFiles = true
        scaffold()

        assertFalse(File(workspace, ".verdaccio").exists())
        assertFalse(File(workspace, "project.json").exists())
    }

    fun `test keeps a verdaccio folder that existed before`() {
        File(workspace, ".verdaccio").mkdirs()
        File(workspace, ".verdaccio/config.yml").writeText("storage: ../tmp/local-registry/storage\n")
        nx.createsPublishingFiles = true
        scaffold()

        assertEquals(
            "storage: ../tmp/local-registry/storage\n",
            File(workspace, ".verdaccio/config.yml").readText(),
        )
    }

    fun `test keeps a root project json that existed before`() {
        File(workspace, "project.json").writeText("{ \"name\": \"source\" }\n")
        nx.createsPublishingFiles = true
        scaffold()

        assertEquals("{ \"name\": \"source\" }\n", File(workspace, "project.json").readText())
    }

    fun `test flattens nested nx output and fixes its paths`() {
        nx.nestsOutput = true
        scaffold()

        assertTrue(File(workspace, "libs/shop/orders-ui/src/lib/orders/orders.component.ts").exists())
        assertFalse(File(workspace, "libs/shop/orders-ui/orders-ui").exists())
        assertEquals(
            "{ \"extends\": \"../../../tsconfig.base.json\" }\n",
            File(workspace, "libs/shop/orders-ui/tsconfig.json").readText(),
        )
        assertEquals(
            "{ \"extends\": [\"../../../.eslintrc.json\"] }\n",
            File(workspace, "libs/shop/orders-ui/.eslintrc.json").readText(),
        )
        assertEquals(
            "const baseConfig = require('../../../eslint.config.js');\n",
            File(workspace, "libs/shop/orders-ui/eslint.config.js").readText(),
        )
        val tsconfigBase = File(workspace, "tsconfig.base.json").readText()
        assertTrue(tsconfigBase, tsconfigBase.contains("\"@org/orders-ui\": [\"libs/shop/orders-ui/src/index.ts\"]"))
    }

    fun `test keeps the test setup file nx generated`() {
        scaffold()

        assertEquals(
            "import '@analogjs/vitest-angular/setup-zone';\n",
            File(workspace, "libs/shop/orders-ui/src/test-setup.ts").readText(),
        )
    }

    fun `test shows the nx output when the dry run fails`() {
        nx.dryRun = { NxResult(success = false, output = "Cannot find generator '@nx/angular:library'") }
        val file = scaffold()

        assertNull(file)
        assertEquals(listOf("Nx Generate Failed" to "Cannot find generator '@nx/angular:library'"), ui.errors)
        assertEquals(1, nx.runs.size)
    }

    fun `test cancelling the dry run shows no error`() {
        nx.dryRun = { throw ProcessCanceledException() }
        val file = scaffold()

        assertNull(file)
        assertEmpty(ui.errors)
    }

    fun `test declining the preview runs no generate`() {
        ui.confirmsPreview = false
        val file = scaffold()

        assertNull(file)
        assertEquals(1, nx.runs.size)
        assertFalse(File(workspace, "libs/shop/orders-ui").exists())
    }

    fun `test reports a library folder that is missing after generate`() {
        nx.generate = { _, _ -> NxResult(success = true, output = "") }
        val file = scaffold()

        assertNull(file)
        assertEquals(1, ui.errors.size)
        assertEquals("Generation Failed", ui.errors.single().first)
    }

    fun `test failed nx generate leaves the workspace as it was`() {
        nx.generate = { workspace, libRoot ->
            nx.writeLib(workspace, libRoot)
            NxResult(success = false, output = "NX   Something went wrong")
        }
        scaffold()

        assertFalse(File(workspace, "libs/shop/orders-ui").exists())
        assertEquals(EMPTY_TSCONFIG_BASE, File(workspace, "tsconfig.base.json").readText())
        assertEquals("{}\n", File(workspace, "nx.json").readText())
        assertEquals(listOf("Nx Generate Failed" to "NX   Something went wrong"), ui.errors)
    }

    fun `test cancelling nx generate leaves the workspace as it was and shows no error`() {
        nx.generate = { workspace, libRoot ->
            nx.writeLib(workspace, libRoot)
            throw ProcessCanceledException()
        }
        scaffold()

        assertFalse(File(workspace, "libs/shop/orders-ui").exists())
        assertEquals(EMPTY_TSCONFIG_BASE, File(workspace, "tsconfig.base.json").readText())
        assertEmpty(ui.errors)
    }

    fun `test failed custom files remove the library and its tsconfig alias`() {
        val file = scaffold(BrokenScaffold())

        assertNull(file)
        assertFalse(File(workspace, "libs/shop/orders-ui").exists())
        assertEquals(EMPTY_TSCONFIG_BASE, File(workspace, "tsconfig.base.json").readText())
        assertEquals("Generation Failed", ui.errors.single().first)
    }

    fun `test nx sees unsaved editor changes to workspace files`() {
        val tsconfigBase = LocalFileSystem.getInstance().refreshAndFindFileByPath("${workspace.path}/tsconfig.base.json")!!
        val document = FileDocumentManager.getInstance().getDocument(tsconfigBase)!!
        WriteCommandAction.runWriteCommandAction(project) { document.insertString(0, "// unsaved\n") }
        var tsconfigSeenByNx = ""
        nx.dryRun = { libRoot ->
            tsconfigSeenByNx = File(workspace, "tsconfig.base.json").readText()
            nx.dryRunOutput(libRoot)
        }
        scaffold()

        assertTrue(tsconfigSeenByNx, tsconfigSeenByNx.startsWith("// unsaved\n"))
    }

    private fun scaffold(lib: LibScaffold = uiLib()): VirtualFile? {
        val workspaceRoot = LocalFileSystem.getInstance().refreshAndFindFileByPath(workspace.path)!!
        val directory = LocalFileSystem.getInstance().refreshAndFindFileByPath("${workspace.path}/libs/shop")!!

        return ScaffoldRunner(project, ui, nx).run(workspaceRoot, directory, lib)
    }

    private fun uiLib() = UiLibScaffold(
        name = "orders",
        libName = "orders-ui",
        prefix = "app",
        publishable = false,
        nxGenerator = "@nx/angular:library",
    )

    private class RecordingUi : ScaffoldUi {
        var confirmsPreview = true
        var previewed: List<PreviewEntry> = emptyList()
        val errors = mutableListOf<Pair<String, String>>()

        override fun confirmPreview(entries: List<PreviewEntry>): Boolean {
            previewed = entries
            return confirmsPreview
        }

        override fun showError(title: String, message: String) {
            errors.add(title to message)
        }
    }

    private class BrokenScaffold : LibScaffold {
        override val libName = "orders-ui"
        override val typeLabel = "UI"
        override val nxGenerator = "@nx/angular:library"
        override val requiredBuildPackage: String? = null

        override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> =
            buildNxArgs(name = libName, relativePath = relativePath, tools = tools)

        override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> =
            listOf(PreviewEntry("UPDATE", "$relativePath/src/index.ts"))

        override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
            error("template missing")
    }

    private class FakeNx : NxCliRunner() {
        var nestsOutput = false
        var hasTypeSuffix = true
        var createsPublishingFiles = false
        val runs = mutableListOf<List<String>>()
        var dryRun: (libRoot: String) -> NxResult = { dryRunOutput(it) }
        var generate: (workspace: File, libRoot: String) -> NxResult = { workspace, libRoot ->
            writeLib(workspace, libRoot)
            NxResult(success = true, output = "")
        }

        override fun runGenerate(
            workspaceRoot: VirtualFile,
            generator: String,
            args: List<String>,
            indicator: ProgressIndicator?,
        ): NxResult {
            runs.add(args)
            val directory = args.first { it.startsWith("--directory=") }.removePrefix("--directory=")
            val name = args.first { it.startsWith("--name=") }.removePrefix("--name=")
            val libRoot = if (nestsOutput) "$directory/$name" else directory

            return if ("--dry-run" in args) dryRun(libRoot) else generate(File(workspaceRoot.path), libRoot)
        }

        fun dryRunOutput(libRoot: String): NxResult {
            val component = defaultComponent(libRoot)

            return NxResult(
                success = true,
                output = """
                    NX  Generating @nx/angular:library

                    CREATE $libRoot/project.json
                    CREATE $libRoot/tsconfig.json
                    CREATE $libRoot/src/index.ts
                    CREATE $libRoot/src/test-setup.ts
                    CREATE $component.ts
                    CREATE $component.html
                    UPDATE tsconfig.base.json
                    UPDATE nx.json

                    NOTE: The "dryRun" flag means no changes were made.
                """.trimIndent(),
            )
        }

        fun writeLib(workspace: File, libRoot: String) {
            val name = libRoot.substringAfterLast("/")
            val alias = if (nestsOutput) "$name/$name" else name
            val pathToRoot = "../".repeat(libRoot.count { it == '/' } + 1)
            write(workspace, "$libRoot/project.json", "{ \"name\": \"$name\", \"sourceRoot\": \"$libRoot/src\" }\n")
            write(workspace, "$libRoot/tsconfig.json", "{ \"extends\": \"${pathToRoot}tsconfig.base.json\" }\n")
            write(workspace, "$libRoot/.eslintrc.json", "{ \"extends\": [\"${pathToRoot}.eslintrc.json\"] }\n")
            write(workspace, "$libRoot/eslint.config.js", "const baseConfig = require('${pathToRoot}eslint.config.js');\n")
            write(workspace, "$libRoot/src/index.ts", "export * from './lib/$name/$name';\n")
            write(workspace, "$libRoot/src/test-setup.ts", "import '@analogjs/vitest-angular/setup-zone';\n")
            write(workspace, "${defaultComponent(libRoot)}.ts", "export class Default {}\n")
            write(workspace, "${defaultComponent(libRoot)}.html", "<p>works</p>\n")
            write(
                workspace,
                "tsconfig.base.json",
                "{\n  \"compilerOptions\": {\n    \"paths\": {\n" +
                    "      \"@org/$alias\": [\"$libRoot/src/index.ts\"]\n    }\n  }\n}\n",
            )
            write(workspace, "nx.json", "{ \"release\": {} }\n")
            write(workspace, "package.json", "{\n  \"name\": \"@org/source\",\n  \"devDependencies\": {}\n}\n")
            write(workspace, "package-lock.json", "{ \"lockfileVersion\": 3, \"packages\": {} }\n")
            write(workspace, ".prettierignore", "/dist\n/coverage\n")

            if (createsPublishingFiles) {
                write(workspace, ".verdaccio/config.yml", "storage: ../tmp/local-registry/storage\n")
                write(workspace, "project.json", "{ \"name\": \"source\", \"targets\": { \"local-registry\": {} } }\n")
            }
        }

        private fun defaultComponent(libRoot: String): String {
            val name = libRoot.substringAfterLast("/")

            return if (hasTypeSuffix) "$libRoot/src/lib/$name/$name.component" else "$libRoot/src/lib/$name/$name"
        }

        private fun write(workspace: File, relativePath: String, content: String) {
            val file = File(workspace, relativePath)
            file.parentFile.mkdirs()
            file.writeText(content)
        }
    }

    private companion object {
        const val EMPTY_TSCONFIG_BASE = "{\n  \"compilerOptions\": {\n    \"paths\": {}\n  }\n}\n"
    }
}
