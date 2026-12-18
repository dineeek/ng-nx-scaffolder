package com.ngscaffolder.generators

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.util.NamingUtils
import java.util.*

class DataAccessLibGenerator(private val project: Project) {

    fun generate(
        libRoot: VirtualFile,
        name: String,
        naming: AngularNaming = AngularNaming(hasTypeSuffix = true),
    ): VirtualFile {
        val kebab = NamingUtils.toKebabCase(name)
        val serviceFile = naming.serviceFile(kebab)
        val serviceClass = naming.serviceClass(NamingUtils.toPascalCase(name))

        val props = Properties().apply {
            setProperty("SERVICE_FILE", serviceFile)
            setProperty("SERVICE_CLASS", serviceClass)
        }

        val templateManager = FileTemplateManager.getInstance(project)

        val srcDir = libRoot.findChild("src")!!
        val libDir = srcDir.findChild("lib")!!
        val serviceDir = libDir.createChildDirectory(this, kebab)

        val serviceTpl = templateManager.getInternalTemplate("Data Access Service")
        createFile(serviceDir, "$serviceFile.ts", serviceTpl.getText(props))

        val specTpl = templateManager.getInternalTemplate("Data Access Service Spec")
        createFile(serviceDir, "$serviceFile.spec.ts", specTpl.getText(props))

        overwriteFile(srcDir, "index.ts", "export { $serviceClass } from './lib/$kebab/$serviceFile'\n")

        return serviceDir.findChild("$serviceFile.ts")!!
    }
}

class DataAccessLibScaffold(
    private val name: String,
    override val libName: String,
    private val publishable: Boolean,
    override val nxGenerator: String,
) : LibScaffold {

    override val typeLabel = "data-access"
    override val requiredBuildPackage = if (publishable) NG_PACKAGR else null

    override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> = buildNxArgs(
        name = libName, relativePath = relativePath, tools = tools,
        publishable = publishable, importPath = importPath,
    )

    override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> {
        val inputKebab = NamingUtils.toKebabCase(name)
        val serviceFile = naming.serviceFile(inputKebab)

        return listOf(
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$serviceFile.ts"),
            PreviewEntry("CREATE", "$relativePath/src/lib/$inputKebab/$serviceFile.spec.ts"),
            PreviewEntry("UPDATE", "$relativePath/src/index.ts"),
        )
    }

    override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
        DataAccessLibGenerator(project).generate(libRoot, name, naming)
}
