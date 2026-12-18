package com.ngscaffolder.actions

import com.intellij.openapi.project.Project
import com.ngscaffolder.dialogs.SimpleLibDialog
import com.ngscaffolder.generators.DataAccessLibScaffold
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.util.NamingUtils

class NewDataAccessLibAction : NewLibAction() {

    override fun askForLib(project: Project): LibScaffold? {
        val dialog = SimpleLibDialog(
            "New Data Access Library",
            "e.g. user → user-data-access/user.service.ts",
            typeSuffix = "data-access",
        )
        if (!dialog.showAndGet()) return null

        val name = dialog.libName.trim()
        if (name.isEmpty()) return null

        return DataAccessLibScaffold(
            name = name,
            libName = NamingUtils.toKebabCase(dialog.getEffectiveName()),
            publishable = dialog.publishable,
            nxGenerator = getConfiguredGenerator(),
        )
    }
}
