package com.ngscaffolder.generators

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile

class ScaffoldRunner(
    private val project: Project,
    private val ui: ScaffoldUi,
    private val nx: NxCliRunner = NxCliRunner(),
) {

    private val log = Logger.getInstance(ScaffoldRunner::class.java)

    @Suppress("ReturnCount")
    fun run(workspaceRoot: VirtualFile, directory: VirtualFile, lib: LibScaffold): VirtualFile? {
        val workspaceFiles = WorkspaceFiles(workspaceRoot)
        val scope = workspaceFiles.detectNpmScope()
        val importPath = scope?.let { "$it/${lib.libName}" } ?: lib.libName
        val tools = nx.detectWorkspaceTools(workspaceRoot)
        val relativePath = (VfsUtil.getRelativePath(directory, workspaceRoot) ?: directory.name) + "/${lib.libName}"
        val nxArgs = lib.nxArgs(relativePath, importPath, tools)

        FileDocumentManager.getInstance().saveAllDocuments()
        val preview = runNx(workspaceRoot, lib.nxGenerator, nxArgs + "--dry-run", "Previewing changes...") ?: return null

        if (!preview.success) {
            showNxError(preview)
            return null
        }

        val parsed = parseDryRunOutput(preview.output)
        val nxLibRoot = extractLibRoot(parsed) ?: relativePath
        val naming = AngularNaming.fromDryRun(parsed)
        val flatEntries = mergePreviewEntries(
            flattenPreviewEntries(filterCleanedFiles(parsed), nxLibRoot, relativePath),
            lib.customFiles(relativePath, naming),
        )
        if (!ui.confirmPreview(flatEntries)) return null

        FileDocumentManager.getInstance().saveAllDocuments()
        val snapshot = workspaceFiles.snapshot()
        val libRoots = listOf(nxLibRoot, relativePath).distinct()
        val result = runNx(workspaceRoot, lib.nxGenerator, nxArgs, "Running nx generate...")
        refreshAfterNx(workspaceRoot, directory, nxLibRoot)

        if (result == null || !result.success) {
            rollback(workspaceFiles, snapshot, libRoots)
            if (result != null) showNxError(result)
            return null
        }

        WriteAction.runAndWait<Throwable> {
            workspaceFiles.flattenNestedLib(nxLibRoot, relativePath)
            workspaceFiles.restore(snapshot)
        }
        val libRoot = workspaceFiles.findByPath(relativePath)

        if (libRoot == null) {
            rollback(workspaceFiles, snapshot, libRoots)
            ui.showError("Generation Failed", "nx generate finished, but no library was created at $relativePath.")
            return null
        }

        return generateCustomFiles(libRoot, lib, naming) { rollback(workspaceFiles, snapshot, libRoots) }
    }

    private fun runNx(workspaceRoot: VirtualFile, generator: String, args: List<String>, title: String): NxResult? {
        var nxResult: NxResult? = null
        val completed = ProgressManager.getInstance().runProcessWithProgressSynchronously(
            {
                val indicator = ProgressManager.getInstance().progressIndicator
                indicator?.isIndeterminate = true
                indicator?.text = title
                nxResult = nx.runGenerate(workspaceRoot, generator, args, indicator)
            },
            title,
            true,
            project,
        )
        return if (completed) nxResult else null
    }

    private fun refreshAfterNx(workspaceRoot: VirtualFile, directory: VirtualFile, nxLibRoot: String) {
        workspaceRoot.refresh(false, false)
        workspaceRoot.findChild(WorkspaceFiles.TSCONFIG_BASE)?.refresh(false, false)
        VfsUtil.markDirtyAndRefresh(false, true, true, directory)
        val nxOutput = LocalFileSystem.getInstance().refreshAndFindFileByPath("${workspaceRoot.path}/$nxLibRoot")

        if (nxOutput != null && !VfsUtil.isAncestor(directory, nxOutput, false)) {
            VfsUtil.markDirtyAndRefresh(false, true, true, nxOutput)
        }
    }

    private fun rollback(workspaceFiles: WorkspaceFiles, snapshot: WorkspaceSnapshot, libRoots: List<String>) {
        try {
            WriteAction.runAndWait<Throwable> { workspaceFiles.rollback(snapshot, libRoots) }
        } catch (e: Exception) {
            log.warn("Failed to roll the workspace back: ${e.message}", e)
        }
    }

    private fun generateCustomFiles(
        libRoot: VirtualFile,
        lib: LibScaffold,
        naming: AngularNaming,
        rollback: () -> Unit,
    ): VirtualFile? {
        return try {
            var file: VirtualFile? = null
            WriteAction.runAndWait<Throwable> {
                cleanNxDefaultFiles(libRoot)
                file = lib.generate(project, libRoot, naming)
            }
            file
        } catch (e: Exception) {
            log.warn("Custom file generation failed, cleaning up: ${e.message}", e)
            rollback()
            ui.showError(
                "Generation Failed",
                "Failed to generate custom files: ${e.message}\nThe library directory has been removed.",
            )
            null
        }
    }

    private fun showNxError(result: NxResult) {
        val hint = detectErrorHint(result.output)
        val fullMessage = if (hint != null) "${result.output}\n\nHint: $hint" else result.output
        ui.showError("Nx Generate Failed", fullMessage)
    }

    private fun detectErrorHint(output: String): String? = when {
        "ERR_INVALID_THIS" in output -> "This is an npm/npx cache error. Try running: npx clear-npx-cache"
        "ENOENT" in output && "nx" in output.lowercase() -> "Nx binary not found. Ensure node_modules is installed."
        "ERR_MODULE_NOT_FOUND" in output -> "A required module is missing. Try running: npm install"
        else -> null
    }
}
