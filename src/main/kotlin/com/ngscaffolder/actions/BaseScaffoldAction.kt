package com.ngscaffolder.actions

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile

abstract class BaseScaffoldAction : AnAction() {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        if (project == null) {
            e.presentation.isEnabledAndVisible = false
            return
        }

        val hasFile = e.getData(CommonDataKeys.VIRTUAL_FILE) != null
        val hasIdeView = e.getData(LangDataKeys.IDE_VIEW)?.directories?.isNotEmpty() == true
        e.presentation.isEnabledAndVisible = hasFile || hasIdeView
    }

    protected fun getTargetDirectory(e: AnActionEvent): VirtualFile? {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        if (file != null) {
            return if (file.isDirectory) file else file.parent
        }
        val ideView = e.getData(LangDataKeys.IDE_VIEW)
        return ideView?.orChooseDirectory?.virtualFile
    }

    protected fun openFileInEditor(e: AnActionEvent, file: VirtualFile) {
        val project = e.project ?: return
        OpenFileDescriptor(project, file).navigate(true)
    }

    protected fun runWriteAction(action: () -> VirtualFile?): VirtualFile? {
        var result: VirtualFile? = null
        WriteAction.runAndWait<Throwable> {
            result = action()
        }
        return result
    }

    protected fun showSuccessNotification(project: Project, libName: String, libType: String) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("NgNxScaffolder.Notifications")
            .createNotification(
                "Library created",
                "\"$libName\" $libType library generated successfully",
                NotificationType.INFORMATION,
            )
            .notify(project)
    }
}
