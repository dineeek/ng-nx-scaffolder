package com.ngscaffolder.generators

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.util.NamingUtils
import java.util.*

class ModelLibGenerator(private val project: Project) {

    fun generate(libRoot: VirtualFile, name: String): VirtualFile {
        val kebab = NamingUtils.toKebabCase(name)
        val className = NamingUtils.toPascalCase(name)

        val props = Properties().apply {
            setProperty("FILE_NAME", kebab)
            setProperty("CLASS_NAME", className)
        }

        val templateManager = FileTemplateManager.getInstance(project)

        val srcDir = libRoot.findChild("src")!!
        val libDir = srcDir.findChild("lib")!!
        val modelDir = libDir.createChildDirectory(this, kebab)

        val tpl = templateManager.getInternalTemplate("Model Interface")
        createFile(modelDir, "$kebab.model.ts", tpl.getText(props))

        overwriteFile(srcDir, "index.ts", "export { I$className } from './lib/$kebab/$kebab.model'\n")

        return modelDir.findChild("$kebab.model.ts")!!
    }
}

class ModelLibScaffold(
    private val name: String,
    override val libName: String,
    private val publishable: Boolean,
) : LibScaffold {

    override val typeLabel = "model"
    override val nxGenerator = "@nx/js:library"
    override val requiredBuildPackage: String? = null

    override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> =
        buildJsLibNxArgs(
            name = libName, relativePath = relativePath, tools = tools, skipTests = true,
            publishable = publishable, importPath = importPath,
        )

    override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> {
        val inputKebab = NamingUtils.toKebabCase(name)

        return listOf(
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$inputKebab.model.ts"),
            PreviewEntry("UPDATE", "$relativePath/src/index.ts"),
        )
    }

    override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
        ModelLibGenerator(project).generate(libRoot, name)
}
