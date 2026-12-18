package com.ngscaffolder.actions

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.DialogScaffoldUi
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.NxCliRunner
import com.ngscaffolder.generators.ScaffoldRunner
import com.ngscaffolder.generators.ScaffoldUi
import com.ngscaffolder.generators.WorkspaceFiles
import com.ngscaffolder.settings.PluginSettings

abstract class NewLibAction : BaseScaffoldAction() {

    protected abstract fun askForLib(project: Project): LibScaffold?

    protected open fun createUi(project: Project): ScaffoldUi = DialogScaffoldUi(project)

    @Suppress("ReturnCount")
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val directory = getTargetDirectory(e) ?: return
        val ui = createUi(project)

        if (SystemInfo.isWindows) {
            ui.showError(
                "Windows Is Not Supported",
                "Angular/Nx Scaffolder runs nx through a POSIX shell, so it works on macOS and Linux only.",
            )
            return
        }

        val workspaceRoot = NxCliRunner().findWorkspaceRoot(directory)

        if (workspaceRoot == null) {
            ui.showError(
                "Nx Workspace Not Found",
                "Could not find nx.json in any parent directory.\nMake sure you are inside an Nx workspace.",
            )
            return
        }

        VfsUtil.markDirtyAndRefresh(false, false, true, directory)
        if (!validateTargetDirectory(ui, workspaceRoot, directory)) return

        val lib = askForLib(project) ?: return
        if (libAlreadyExists(ui, directory, lib.libName)) return

        val file = ScaffoldRunner(project, ui).run(workspaceRoot, directory, lib) ?: return
        openFileInEditor(e, file)
        showSuccessNotification(project, lib.libName, lib.typeLabel)

        val buildPackage = lib.requiredBuildPackage

        if (buildPackage != null && !WorkspaceFiles(workspaceRoot).isInstalled(buildPackage)) {
            showMissingPackageNotification(project, lib.libName, buildPackage)
        }
    }

    private fun showMissingPackageNotification(project: Project, libName: String, packageName: String) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("NgNxScaffolder.Notifications")
            .createNotification(
                "$packageName is not installed",
                "\"$libName\" is publishable and builds with $packageName. Install it before you build the library.",
                NotificationType.WARNING,
            )
            .notify(project)
    }

    protected fun getConfiguredGenerator(): String {
        return PluginSettings.getInstance().state.nxGenerator
    }

    private fun validateTargetDirectory(ui: ScaffoldUi, workspaceRoot: VirtualFile, directory: VirtualFile): Boolean {
        val relativePath = VfsUtil.getRelativePath(directory, workspaceRoot) ?: ""
        val libFolders = listOfNotNull("libs", "packages", WorkspaceFiles(workspaceRoot).detectLibsDir()).distinct()
        val isInsideLibFolder = libFolders.any { relativePath == it || relativePath.startsWith("$it/") }

        if (!isInsideLibFolder) {
            val folders = libFolders.joinToString(" or ") { "'$it'" }
            ui.showError("Invalid Location", "Libraries must be created inside the $folders folder.")
            return false
        }

        if (directory.findChild("src") != null || directory.findChild("project.json") != null) {
            ui.showError("Invalid Location", "This folder already contains a library.")
            return false
        }
        return true
    }

    private fun libAlreadyExists(ui: ScaffoldUi, directory: VirtualFile, kebab: String): Boolean {
        if (directory.findChild(kebab) != null) {
            ui.showError("Duplicate Library", "Library '$kebab' already exists in this directory.")
            return true
        }
        return false
    }
}
