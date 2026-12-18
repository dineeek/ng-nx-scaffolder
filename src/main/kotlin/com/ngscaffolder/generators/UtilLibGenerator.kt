package com.ngscaffolder.generators

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.util.NamingUtils
import java.util.*

class UtilLibGenerator(private val project: Project) {

    fun generate(libRoot: VirtualFile, name: String): VirtualFile {
        val kebab = NamingUtils.toKebabCase(name)

        val props = Properties().apply {
            setProperty("FILE_NAME", kebab)
        }

        val templateManager = FileTemplateManager.getInstance(project)

        val srcDir = libRoot.findChild("src")!!
        val libDir = srcDir.findChild("lib")!!
        val utilDir = libDir.createChildDirectory(this, kebab)

        val utilTpl = templateManager.getInternalTemplate("Util File")
        createFile(utilDir, "$kebab.util.ts", utilTpl.getText(props))

        val specTpl = templateManager.getInternalTemplate("Util Spec")
        createFile(utilDir, "$kebab.util.spec.ts", specTpl.getText(props))

        overwriteFile(srcDir, "index.ts", "export {} from './lib/$kebab/$kebab.util'\n")

        return utilDir.findChild("$kebab.util.ts")!!
    }
}

class UtilLibScaffold(
    private val name: String,
    override val libName: String,
    private val publishable: Boolean,
    override val nxGenerator: String,
) : LibScaffold {

    override val typeLabel = "util"
    override val requiredBuildPackage = if (publishable) NG_PACKAGR else null

    override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> = buildNxArgs(
        name = libName, relativePath = relativePath, tools = tools,
        publishable = publishable, importPath = importPath,
    )

    override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> {
        val inputKebab = NamingUtils.toKebabCase(name)

        return listOf(
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$inputKebab.util.ts"),
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$inputKebab.util.spec.ts"),
            PreviewEntry("UPDATE", "$relativePath/src/index.ts"),
        )
    }

    override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
        UtilLibGenerator(project).generate(libRoot, name)
}
