package com.ngscaffolder.actions

import com.intellij.openapi.project.Project
import com.ngscaffolder.dialogs.SimpleLibDialog
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.UiLibScaffold
import com.ngscaffolder.util.NamingUtils

class NewUiLibAction : NewLibAction() {

    override fun askForLib(project: Project): LibScaffold? {
        val dialog = SimpleLibDialog(
            "New UI Library",
            "e.g. button → button-ui/button.component.ts",
            showPrefix = true,
            typeSuffix = "ui",
        )
        if (!dialog.showAndGet()) return null

        val name = dialog.libName.trim()
        if (name.isEmpty()) return null

        return UiLibScaffold(
            name = name,
            libName = NamingUtils.toKebabCase(dialog.getEffectiveName()),
            prefix = dialog.prefix.trim(),
            publishable = dialog.publishable,
            nxGenerator = getConfiguredGenerator(),
        )
    }
}
