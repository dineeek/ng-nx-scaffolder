package com.ngscaffolder.generators

import com.google.gson.JsonParser
import com.intellij.execution.CommandLineUtil
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.process.ProcessListener
import com.intellij.execution.process.ProcessOutput
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import java.io.File

data class NxResult(val success: Boolean, val output: String)

enum class TestRunner(val cliValue: String) {
    JEST("jest"),
    VITEST("vitest"),
    NONE("none"),
}

data class WorkspaceTools(
    val hasEslint: Boolean,
    val hasStylelint: Boolean,
    val hasPrettier: Boolean,
    val testRunner: TestRunner,
    val nxMajorVersion: Int,
    val angularTestRunner: String? = testRunner.cliValue,
)

open class NxCliRunner {

    private val log = Logger.getInstance(NxCliRunner::class.java)

    fun findWorkspaceRoot(startDir: VirtualFile): VirtualFile? {
        var dir: VirtualFile? = startDir
        while (dir != null) {
            if (dir.findChild("nx.json") != null) return dir
            dir = dir.parent
        }
        return null
    }

    fun detectWorkspaceTools(workspaceRoot: VirtualFile): WorkspaceTools {
        val testRunner = detectTestRunner(workspaceRoot)

        return WorkspaceTools(
            hasEslint = hasAnyFile(workspaceRoot,
                ".eslintrc.json", ".eslintrc.js", ".eslintrc.yaml", ".eslintrc.yml",
                "eslint.config.js", "eslint.config.mjs", "eslint.config.cjs"),
            hasStylelint = hasAnyFile(workspaceRoot,
                ".stylelintrc.json", ".stylelintrc.js", ".stylelintrc.yaml", ".stylelintrc.yml",
                "stylelint.config.js", "stylelint.config.mjs", "stylelint.config.cjs"),
            hasPrettier = hasAnyFile(workspaceRoot,
                ".prettierrc", ".prettierrc.json", ".prettierrc.js", ".prettierrc.yaml", ".prettierrc.yml",
                "prettier.config.js", "prettier.config.mjs", "prettier.config.cjs"),
            testRunner = testRunner,
            nxMajorVersion = detectNxMajorVersion(workspaceRoot),
            angularTestRunner = detectAngularTestRunner(workspaceRoot, testRunner),
        )
    }

    // Nx 24 replaced the Angular library's "vitest" runner with "vitest-angular" and "vitest-analog" and picks one itself.
    private fun detectAngularTestRunner(workspaceRoot: VirtualFile, testRunner: TestRunner): String? {
        if (testRunner != TestRunner.VITEST) return testRunner.cliValue

        val allowedRunners = readAngularLibraryTestRunners(workspaceRoot)
        val hasOnlyVitestVariants = "vitest" !in allowedRunners && allowedRunners.any { it.startsWith("vitest-") }

        return if (hasOnlyVitestVariants) null else testRunner.cliValue
    }

    private fun readAngularLibraryTestRunners(workspaceRoot: VirtualFile): List<String> {
        val angularPlugin = File(workspaceRoot.path, "node_modules/@nx/angular")
        val schema = listOf("src/generators/library/schema.json", "dist/src/generators/library/schema.json")
            .map { File(angularPlugin, it) }
            .firstOrNull { it.isFile } ?: return emptyList()

        return try {
            JsonParser.parseString(schema.readText()).asJsonObject
                .getAsJsonObject("properties")
                ?.getAsJsonObject("unitTestRunner")
                ?.getAsJsonArray("enum")
                ?.map { it.asString }
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun detectTestRunner(workspaceRoot: VirtualFile): TestRunner {
        val hasVitest = hasAnyFile(workspaceRoot,
            "vitest.config.ts", "vitest.config.js", "vitest.config.mts",
            "vitest.workspace.ts", "vitest.workspace.js")
        val hasJest = hasAnyFile(workspaceRoot,
            "jest.config.ts", "jest.config.js", "jest.preset.js", "jest.preset.ts")

        return when {
            hasVitest && !hasJest -> TestRunner.VITEST
            hasJest && !hasVitest -> TestRunner.JEST
            hasVitest && hasJest -> TestRunner.JEST
            else -> TestRunner.NONE
        }
    }

    private fun detectNxMajorVersion(workspaceRoot: VirtualFile): Int {
        val content = readNxPackageJson(workspaceRoot) ?: return 0
        val versionMatch = Regex("\"version\"\\s*:\\s*\"(\\d+)").find(content)
        return versionMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    open fun runGenerate(
        workspaceRoot: VirtualFile,
        generator: String,
        args: List<String>,
        indicator: ProgressIndicator? = null,
    ): NxResult {
        val allArgs = mutableListOf("generate", generator)
        allArgs.addAll(args)
        allArgs.add("--no-interactive")
        allArgs.add("--skip-format")
        allArgs.add("--skipPackageJson")

        val nxJs = findNxJsEntry(workspaceRoot)
        val nodePath = if (nxJs != null) NodeResolver.nodePath() else null
        log.info("NgNxScaffolder: nxJs=$nxJs, nodePath=$nodePath")
        val commandLine = if (nxJs != null && nodePath != null) {
            GeneralCommandLine(nodePath)
                .withParameters(listOf(nxJs) + allArgs)
        } else {
            GeneralCommandLine("/bin/sh")
                .withParameters(listOf("-l", "-c", npxCommand(allArgs)))
        }
        commandLine
            .withWorkDirectory(workspaceRoot.path)
            .withCharset(Charsets.UTF_8)
        commandLine.environment.putAll(NodeResolver.shellEnvironment())
        commandLine.environment["NO_COLOR"] = "1"
        commandLine.environment["FORCE_COLOR"] = "0"
        log.info("NgNxScaffolder: command=${commandLine.commandLineString}")

        return try {
            val handler = CapturingProcessHandler(commandLine)
            if (indicator != null) {
                handler.addProcessListener(object : ProcessListener {
                    override fun onTextAvailable(event: ProcessEvent, outputType: Key<*>) {
                        val text = event.text.trim()
                        if (text.isNotEmpty()) {
                            indicator.text2 = text
                        }
                    }
                })
            }
            val result = if (indicator != null) {
                handler.runProcessWithProgressIndicator(indicator, NX_TIMEOUT_MS)
            } else {
                handler.runProcess(NX_TIMEOUT_MS)
            }

            toNxResult(result)
        } catch (e: Exception) {
            NxResult(success = false, output = e.message ?: "Failed to run nx command")
        }
    }

    private fun toNxResult(result: ProcessOutput): NxResult {
        if (result.isCancelled) return NxResult(success = false, output = "nx generate was cancelled.")

        if (result.isTimeout) {
            return NxResult(success = false, output = "nx did not finish within ${NX_TIMEOUT_MS / 1000} seconds and was stopped.")
        }

        val combinedOutput = result.stdout + result.stderr
        val isDeprecationWarning = result.exitCode == 1
            && combinedOutput.contains("In Nx 19, generating projects will no longer derive")
        val success = result.exitCode == 0 || isDeprecationWarning
        val output = if (success) {
            result.stdout
        } else {
            listOf(result.stderr.trim(), result.stdout.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
        }
        log.info("NgNxScaffolder: exitCode=${result.exitCode}, success=$success, output=${output.take(500)}")
        return NxResult(success = success, output = output)
    }

    private fun readNxPackageJson(workspaceRoot: VirtualFile): String? {
        val packageJson = File(workspaceRoot.path, "node_modules/nx/package.json")

        return try {
            if (packageJson.isFile) packageJson.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    // Nx 24 moved its entry to dist/bin/nx.js. Older versions ship bin/nx.js.
    private fun findNxJsEntry(workspaceRoot: VirtualFile): String? {
        val nxDir = File(workspaceRoot.path, "node_modules/nx")
        val declaredEntry = readNxPackageJson(workspaceRoot)
            ?.let { Regex("\"bin\"\\s*:\\s*\\{[^}]*\"nx\"\\s*:\\s*\"([^\"]+)\"").find(it) }
            ?.groupValues?.get(1)

        return listOfNotNull(declaredEntry, "bin/nx.js")
            .map { nxDir.resolve(it).normalize() }
            .firstOrNull { it.isFile }
            ?.path
    }

    private fun hasAnyFile(dir: VirtualFile, vararg names: String): Boolean {
        return names.any { dir.findChild(it) != null }
    }

    companion object {
        private const val NX_TIMEOUT_MS = 120_000

        internal fun npxCommand(args: List<String>): String =
            "npx nx " + args.joinToString(" ") { CommandLineUtil.posixQuote(it) }
    }
}
