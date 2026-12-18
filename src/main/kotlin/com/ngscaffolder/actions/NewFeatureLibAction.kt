package com.ngscaffolder.actions

import com.intellij.openapi.project.Project
import com.ngscaffolder.dialogs.FeatureLibDialog
import com.ngscaffolder.generators.FeatureLibOptions
import com.ngscaffolder.generators.FeatureLibScaffold
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.util.NamingUtils

class NewFeatureLibAction : NewLibAction() {

    override fun askForLib(project: Project): LibScaffold? {
        val dialog = FeatureLibDialog()
        if (!dialog.showAndGet()) return null

        val name = dialog.libName.trim()
        if (name.isEmpty()) return null

        val options = FeatureLibOptions(
            name = name,
            prefix = dialog.prefix.trim(),
            hasStore = dialog.hasStore,
            hasFacade = dialog.hasFacade,
            hasForm = dialog.hasForm,
            hasRouting = dialog.hasRouting,
        )

        return FeatureLibScaffold(
            options = options,
            libName = NamingUtils.toKebabCase(dialog.getEffectiveName()),
            publishable = dialog.publishable,
            nxGenerator = getConfiguredGenerator(),
        )
    }
}
