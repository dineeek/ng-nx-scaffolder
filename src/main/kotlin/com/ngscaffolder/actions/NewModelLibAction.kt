package com.ngscaffolder.actions

import com.intellij.openapi.project.Project
import com.ngscaffolder.dialogs.SimpleLibDialog
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.ModelLibScaffold
import com.ngscaffolder.util.NamingUtils

class NewModelLibAction : NewLibAction() {

    override fun askForLib(project: Project): LibScaffold? {
        val dialog = SimpleLibDialog(
            "New Model Library",
            "e.g. order → order-model/order.model.ts",
            typeSuffix = "model",
        )
        if (!dialog.showAndGet()) return null

        val name = dialog.libName.trim()
        if (name.isEmpty()) return null

        return ModelLibScaffold(
            name = name,
            libName = NamingUtils.toKebabCase(dialog.getEffectiveName()),
            publishable = dialog.publishable,
        )
    }
}
