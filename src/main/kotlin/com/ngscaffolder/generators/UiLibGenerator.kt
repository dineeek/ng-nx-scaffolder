package com.ngscaffolder.generators

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.util.NamingUtils
import java.util.*

class UiLibGenerator(private val project: Project) {

    fun generate(
        libRoot: VirtualFile,
        name: String,
        prefix: String,
        naming: AngularNaming = AngularNaming(hasTypeSuffix = true),
    ): VirtualFile {
        val kebab = NamingUtils.toKebabCase(name)
        val componentFile = naming.componentFile(kebab)
        val componentClass = naming.componentClass(NamingUtils.toPascalCase(name))

        val props = Properties().apply {
            setProperty("PREFIX", prefix)
            setProperty("FILE_NAME", kebab)
            setProperty("COMPONENT_FILE", componentFile)
            setProperty("COMPONENT_CLASS", componentClass)
        }

        val templateManager = FileTemplateManager.getInstance(project)

        val srcDir = libRoot.findChild("src")!!
        val libDir = srcDir.findChild("lib")!!
        val componentDir = libDir.createChildDirectory(this, kebab)

        val componentTpl = templateManager.getInternalTemplate("Ui Example Component")
        createFile(componentDir, "$componentFile.ts", componentTpl.getText(props))

        val htmlTpl = templateManager.getInternalTemplate("Ui Example Component HTML")
        createFile(componentDir, "$componentFile.html", htmlTpl.getText(props))
        createFile(componentDir, "$componentFile.scss", "")

        val specTpl = templateManager.getInternalTemplate("Ui Example Component Spec")
        createFile(componentDir, "$componentFile.spec.ts", specTpl.getText(props))

        overwriteFile(srcDir, "index.ts", "export { $componentClass } from './lib/$kebab/$componentFile'\n")

        return componentDir.findChild("$componentFile.ts")!!
    }
}

class UiLibScaffold(
    private val name: String,
    override val libName: String,
    private val prefix: String,
    private val publishable: Boolean,
    override val nxGenerator: String,
) : LibScaffold {

    override val typeLabel = "UI"
    override val requiredBuildPackage = if (publishable) NG_PACKAGR else null

    override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> = buildNxArgs(
        name = libName,
        relativePath = relativePath,
        prefix = prefix,
        style = "scss",
        tools = tools,
        publishable = publishable,
        importPath = importPath,
    )

    override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> {
        val inputKebab = NamingUtils.toKebabCase(name)
        val componentFile = naming.componentFile(inputKebab)

        return listOf(
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$componentFile.ts"),
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$componentFile.html"),
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$componentFile.scss"),
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$componentFile.spec.ts"),
            PreviewEntry("UPDATE", "$relativePath/src/index.ts"),
        )
    }

    override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
        UiLibGenerator(project).generate(libRoot, name, prefix, naming)
}
