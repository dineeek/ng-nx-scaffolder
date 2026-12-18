package com.ngscaffolder.dialogs

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.ngscaffolder.generators.ScaffoldUi

class DialogScaffoldUi(private val project: Project) : ScaffoldUi {

    override fun confirmPreview(entries: List<PreviewEntry>): Boolean {
        if (entries.isEmpty()) return false
        return DryRunPreviewDialog(project, entries).showAndGet()
    }

    override fun showError(title: String, message: String) {
        Messages.showErrorDialog(project, message, title)
    }
}
