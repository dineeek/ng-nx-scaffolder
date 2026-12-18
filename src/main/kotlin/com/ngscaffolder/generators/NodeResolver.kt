package com.ngscaffolder.generators

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.openapi.diagnostic.Logger
import java.io.File

internal object NodeResolver {

    private const val SHELL_TIMEOUT_MS = 10_000
    private val environmentName = Regex("[A-Za-z_][A-Za-z0-9_]*")
    private val log = Logger.getInstance(NodeResolver::class.java)

    private var cachedNodePath: String? = null
    private var cachedShellEnvironment: Map<String, String>? = null

    @Synchronized
    fun nodePath(): String? {
        val cached = cachedNodePath
        if (cached != null && File(cached).canExecute()) return cached

        return resolveNodePath().also { cachedNodePath = it }
    }

    @Synchronized
    fun shellEnvironment(): Map<String, String> {
        cachedShellEnvironment?.let { return it }

        val shell = shells().firstOrNull() ?: return System.getenv()
        val output = runInShell(shell, "env") ?: return System.getenv()

        return parseEnvironment(output).also { cachedShellEnvironment = it }
    }

    fun parseEnvironment(output: String): Map<String, String> {
        val env = mutableMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0 && environmentName.matches(line.substring(0, idx))) {
                env[line.substring(0, idx)] = line.substring(idx + 1)
            }
        }
        return env
    }

    private fun shells(): List<String> =
        listOfNotNull(System.getenv("SHELL"), "/bin/zsh", "/bin/bash", "/bin/sh")
            .distinct()
            .filter { File(it).canExecute() }

    private fun runInShell(shell: String, command: String): String? {
        return try {
            val commandLine = GeneralCommandLine(shell, "-i", "-l", "-c", command)
                .withParentEnvironmentType(GeneralCommandLine.ParentEnvironmentType.SYSTEM)
            val output = CapturingProcessHandler(commandLine).runProcess(SHELL_TIMEOUT_MS)

            if (output.isTimeout || output.exitCode != 0) null else output.stdout
        } catch (e: Exception) {
            log.info("NgNxScaffolder: $shell failed to run '$command': ${e.message}")
            null
        }
    }

    private fun resolveNodePath(): String? {
        // Prefer the user's interactive shell-resolved node (nvm/fnm/volta) over system installs,
        // which can break after brew upgrade (e.g. icu4c version mismatch).
        // IntelliJ launched from Dock has a minimal env. nvm init is in .zshrc (interactive),
        // so we must use zsh -i -l to load it.
        for (shell in shells()) {
            val path = runInShell(shell, "which node")?.lines()?.lastOrNull { it.isNotBlank() }?.trim()

            if (path != null && File(path).canExecute()) {
                log.info("NgNxScaffolder: resolved node via $shell -> $path")
                return path
            }
        }

        // Direct lookup for nvm/fnm/volta managed node
        val home = System.getProperty("user.home")
        val managerPaths = listOf(
            "$home/.nvm/current/bin/node",
            "$home/.local/share/fnm/aliases/default/bin/node",
            "$home/.volta/bin/node",
            "$home/.local/share/mise/shims/node",
        )
        managerPaths.firstOrNull { File(it).canExecute() }?.let {
            log.info("NgNxScaffolder: resolved node via manager path -> $it")
            return it
        }

        // Find latest nvm-installed node as last nvm fallback
        val nvmVersionsDir = File("$home/.nvm/versions/node")
        if (nvmVersionsDir.isDirectory) {
            val latest = nvmVersionsDir.listFiles()
                ?.filter { File(it, "bin/node").canExecute() }
                ?.maxByOrNull { it.name }
            if (latest != null) {
                val path = "${latest.path}/bin/node"
                log.info("NgNxScaffolder: resolved node via nvm versions scan -> $path")
                return path
            }
        }

        // System node as absolute last resort
        val systemPaths = listOf("/usr/local/bin/node", "/opt/homebrew/bin/node")
        return systemPaths.firstOrNull { File(it).canExecute() }?.also {
            log.info("NgNxScaffolder: resolved node via system path -> $it")
        }
    }
}
