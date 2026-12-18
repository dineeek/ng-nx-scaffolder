package com.ngscaffolder.actions

import com.intellij.openapi.project.Project
import com.ngscaffolder.dialogs.SimpleLibDialog
import com.ngscaffolder.generators.LibScaffold
import com.ngscaffolder.generators.UtilLibScaffold
import com.ngscaffolder.util.NamingUtils

class NewUtilLibAction : NewLibAction() {

    override fun askForLib(project: Project): LibScaffold? {
        val dialog = SimpleLibDialog(
            "New Util Library",
            "e.g. date-helpers → date-helpers-util/date-helpers.util.ts",
            typeSuffix = "util",
        )
        if (!dialog.showAndGet()) return null

        val name = dialog.libName.trim()
        if (name.isEmpty()) return null

        return UtilLibScaffold(
            name = name,
            libName = NamingUtils.toKebabCase(dialog.getEffectiveName()),
            publishable = dialog.publishable,
            nxGenerator = getConfiguredGenerator(),
        )
    }
}
