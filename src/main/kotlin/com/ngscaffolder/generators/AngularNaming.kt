package com.ngscaffolder.generators

import com.ngscaffolder.dialogs.PreviewEntry

class AngularNaming(val hasTypeSuffix: Boolean) {

    fun componentFile(name: String): String = if (hasTypeSuffix) "$name.component" else name

    fun componentClass(className: String): String = if (hasTypeSuffix) "${className}Component" else className

    fun serviceFile(name: String): String = if (hasTypeSuffix) "$name.service" else name

    fun serviceClass(className: String): String = if (hasTypeSuffix) "${className}Service" else className

    companion object {
        private val componentTemplateOrStyle = Regex(".*/src/lib/.+\\.(html|css|scss|sass|less)$")

        fun fromDryRun(entries: List<PreviewEntry>): AngularNaming {
            val nxComponentFiles = entries
                .filter { it.operation == "CREATE" && componentTemplateOrStyle.matches(it.path) }
                .map { it.path.substringAfterLast("/") }
            val hasTypeSuffix = nxComponentFiles.isEmpty() || nxComponentFiles.any { ".component." in it }

            return AngularNaming(hasTypeSuffix)
        }
    }
}
