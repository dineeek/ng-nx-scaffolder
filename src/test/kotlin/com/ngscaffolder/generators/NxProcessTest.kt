package com.ngscaffolder.generators

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory

class NxProcessTest : BasePlatformTestCase() {

    private val runner = NxCliRunner()
    private lateinit var workspace: File

    override fun setUp() {
        super.setUp()
        workspace = createTempDirectory("nx-process").toFile().canonicalFile
        File(workspace, "nx.json").writeText("{}\n")
    }

    override fun tearDown() {
        try {
            workspace.deleteRecursively()
        } finally {
            super.tearDown()
        }
    }

    fun `test runs the entry that nx declares in its package json`() {
        installNx(entry = "dist/bin/nx.js", script = PRINT_ARGS)
        val result = runner.runGenerate(workspaceRoot(), "@nx/angular:library", listOf("--name=orders-ui", "--dry-run"))

        assertTrue(result.output, result.success)
        assertEquals(
            "[\"generate\",\"@nx/angular:library\",\"--name=orders-ui\",\"--dry-run\"," +
                "\"--no-interactive\",\"--skip-format\",\"--skipPackageJson\"]",
            result.output.trim(),
        )
    }

    fun `test runs the entry that older nx versions ship`() {
        installNx(entry = "bin/nx.js", script = PRINT_ARGS)
        val result = runner.runGenerate(workspaceRoot(), "@nx/js:library", listOf("orders-model"))

        assertTrue(result.output, result.success)
        assertTrue(result.output, result.output.contains("\"orders-model\""))
    }

    fun `test passes arguments with quotes and spaces unchanged`() {
        installNx(entry = "dist/bin/nx.js", script = PRINT_ARGS)
        val result = runner.runGenerate(
            workspaceRoot(),
            "@nx/angular:library",
            listOf("--prefix=it's", "--directory=libs/o'brien shop/orders-ui"),
        )

        assertTrue(result.output, result.output.contains("\"--prefix=it's\",\"--directory=libs/o'brien shop/orders-ui\""))
    }

    fun `test turns nx colors off`() {
        installNx(entry = "dist/bin/nx.js", script = "console.log(process.env.NO_COLOR + '|' + process.env.FORCE_COLOR)")
        val result = runner.runGenerate(workspaceRoot(), "@nx/angular:library", emptyList())

        assertEquals("1|0", result.output.trim())
    }

    fun `test reports both output streams when nx fails`() {
        installNx(
            entry = "dist/bin/nx.js",
            script = "console.log('NX  Generating @nx/angular:library');" +
                "console.error('NX   Schema does not support positional arguments.');" +
                "process.exit(1)",
        )
        val result = runner.runGenerate(workspaceRoot(), "@nx/angular:library", emptyList())

        assertFalse(result.success)
        assertEquals(
            "NX   Schema does not support positional arguments.\n\nNX  Generating @nx/angular:library",
            result.output,
        )
    }

    fun `test cancelling stops nx`() {
        val started = File(workspace, "started")
        installNx(
            entry = "dist/bin/nx.js",
            script = "require('fs').writeFileSync(${quoted(started.path)}, '');setTimeout(() => {}, 60000)",
        )
        val workspaceRoot = workspaceRoot()
        val indicator = EmptyProgressIndicator()
        val run = ApplicationManager.getApplication().executeOnPooledThread<NxResult> {
            runner.runGenerate(workspaceRoot, "@nx/angular:library", emptyList(), indicator)
        }
        waitFor(started)
        indicator.cancel()
        val result = run.get(15, TimeUnit.SECONDS)

        assertFalse(result.success)
    }

    fun `test the npx fallback quotes every argument for the shell`() {
        val args = listOf("generate", "--prefix=it's", "--directory=libs/my shop", "a\$HOME", "semi;colon", "")
        val command = NxCliRunner.npxCommand(args)
        val process = ProcessBuilder("/bin/sh", "-c", "printf '%s\\n' " + command.removePrefix("npx nx ")).start()
        val printed = process.inputStream.bufferedReader().readText()

        assertEquals(args.joinToString("\n") + "\n", printed)
    }

    private fun installNx(entry: String, script: String) {
        val nxDir = File(workspace, "node_modules/nx")
        File(nxDir, entry).parentFile.mkdirs()
        File(nxDir, "package.json").writeText("{ \"name\": \"nx\", \"version\": \"24.1.0\", \"bin\": { \"nx\": \"./$entry\" } }\n")
        File(nxDir, entry).writeText(script)
    }

    private fun workspaceRoot(): VirtualFile = LocalFileSystem.getInstance().refreshAndFindFileByPath(workspace.path)!!

    private fun quoted(path: String): String = "'" + path.replace("\\", "\\\\").replace("'", "\\'") + "'"

    private fun waitFor(file: File) {
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(60)

        while (!file.exists()) {
            assertTrue("nx did not start within 60 seconds", System.currentTimeMillis() < deadline)
            Thread.sleep(100)
        }
    }

    private companion object {
        const val PRINT_ARGS = "console.log(JSON.stringify(process.argv.slice(2)))"
    }
}
