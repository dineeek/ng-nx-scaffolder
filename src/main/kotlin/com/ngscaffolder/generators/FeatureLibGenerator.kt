package com.ngscaffolder.generators

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry
import com.ngscaffolder.util.NamingUtils
import java.util.*

data class FeatureLibOptions(
    val name: String,
    val prefix: String,
    val hasStore: Boolean,
    val hasFacade: Boolean,
    val hasForm: Boolean,
    val hasRouting: Boolean,
)

private class FeatureLibNames(options: FeatureLibOptions, naming: AngularNaming) {
    val kebab = NamingUtils.toKebabCase(options.name)
    private val className = NamingUtils.toPascalCase(options.name)

    val componentName = "$kebab-container"
    val componentFile = naming.componentFile(componentName)
    val componentClass = naming.componentClass("${className}Container")

    val storeClass = "${className}Store"
    val storeStateName = "I${className}State"

    val facadeFile = naming.serviceFile("$kebab-facade")
    val facadeClass = naming.serviceClass("${className}Facade")

    val formName = "$kebab-form"
    val formFile = naming.serviceFile(formName)
    val formInterface = "I${className}Form"
    val formClass = naming.serviceClass("${className}Form")

    val mapperClass = "${className}Mapper"
    val routesConst = "${NamingUtils.toConstantCase(options.name)}_ROUTES"
}

class FeatureLibGenerator(private val project: Project) {

    fun generate(
        libRoot: VirtualFile,
        options: FeatureLibOptions,
        naming: AngularNaming = AngularNaming(hasTypeSuffix = true),
    ): VirtualFile {
        val names = FeatureLibNames(options, naming)

        val props = Properties().apply {
            setProperty("PREFIX", options.prefix)
            setProperty("COMPONENT_NAME", names.componentName)
            setProperty("COMPONENT_FILE", names.componentFile)
            setProperty("COMPONENT_CLASS", names.componentClass)
            setProperty("STORE_NAME", names.kebab)
            setProperty("STORE_CLASS", names.storeClass)
            setProperty("STORE_STATE_NAME", names.storeStateName)
            setProperty("FACADE_FILE", names.facadeFile)
            setProperty("FACADE_CLASS", names.facadeClass)
            setProperty("FORM_NAME", names.formName)
            setProperty("FORM_FILE", names.formFile)
            setProperty("FORM_INTERFACE", names.formInterface)
            setProperty("FORM_CLASS", names.formClass)
            setProperty("MAPPER_NAME", names.kebab)
            setProperty("MAPPER_CLASS", names.mapperClass)
            setProperty("ROUTES_CONST", names.routesConst)
            setProperty("HAS_STORE", options.hasStore.toString())
            setProperty("HAS_FACADE", options.hasFacade.toString())
            setProperty("HAS_FORM", options.hasForm.toString())
        }

        val templateManager = FileTemplateManager.getInstance(project)

        val srcDir = libRoot.findChild("src")!!
        val libDir = srcDir.findChild("lib")!!

        // Container
        val containerDir = libDir.createChildDirectory(this, "container")
        val tpl = templateManager.getInternalTemplate("Feature Container Component")
        createFile(containerDir, "${names.componentFile}.ts", tpl.getText(props))
        val htmlTpl = templateManager.getInternalTemplate("Feature Container Component HTML")
        createFile(containerDir, "${names.componentFile}.html", htmlTpl.getText(props))
        createFile(containerDir, "${names.componentFile}.scss", "")
        val specTpl = templateManager.getInternalTemplate("Feature Container Component Spec")
        createFile(containerDir, "${names.componentFile}.spec.ts", specTpl.getText(props))

        // Store (conditional)
        if (options.hasStore) {
            val storeDir = libDir.createChildDirectory(this, "store")
            val storeTpl = templateManager.getInternalTemplate("Feature Store")
            createFile(storeDir, "${names.kebab}.store.ts", storeTpl.getText(props))
            val stateTpl = templateManager.getInternalTemplate("Feature Store State")
            createFile(storeDir, "${names.kebab}.state.ts", stateTpl.getText(props))
            val storeSpecTpl = templateManager.getInternalTemplate("Feature Store Spec")
            createFile(storeDir, "${names.kebab}.store.spec.ts", storeSpecTpl.getText(props))
        }

        // Facade (conditional)
        if (options.hasFacade) {
            val facadeDir = libDir.createChildDirectory(this, "facade")
            val facadeTpl = templateManager.getInternalTemplate("Feature Facade")
            createFile(facadeDir, "${names.facadeFile}.ts", facadeTpl.getText(props))
            val facadeSpecTpl = templateManager.getInternalTemplate("Feature Facade Spec")
            createFile(facadeDir, "${names.facadeFile}.spec.ts", facadeSpecTpl.getText(props))
        }

        // Form (conditional)
        if (options.hasForm) {
            val formDir = libDir.createChildDirectory(this, "form")
            val formTpl = templateManager.getInternalTemplate("Feature Form Service")
            createFile(formDir, "${names.formFile}.ts", formTpl.getText(props))
            val formModelTpl = templateManager.getInternalTemplate("Feature Form Model")
            createFile(formDir, "${names.formName}.model.ts", formModelTpl.getText(props))
            val formSpecTpl = templateManager.getInternalTemplate("Feature Form Spec")
            createFile(formDir, "${names.formFile}.spec.ts", formSpecTpl.getText(props))
        }

        // Mapper (always)
        val mapperDir = libDir.createChildDirectory(this, "mapper")
        val mapperTpl = templateManager.getInternalTemplate("Feature Mapper")
        createFile(mapperDir, "${names.kebab}.mapper.ts", mapperTpl.getText(props))
        val mapperSpecTpl = templateManager.getInternalTemplate("Feature Mapper Spec")
        createFile(mapperDir, "${names.kebab}.mapper.spec.ts", mapperSpecTpl.getText(props))

        // Models
        val modelsDir = libDir.createChildDirectory(this, "models")
        val exampleModelTpl = templateManager.getInternalTemplate("Feature Example Model")
        createFile(modelsDir, "example.model.ts", exampleModelTpl.getText(props))

        // Routing (conditional)
        if (options.hasRouting) {
            val routesTpl = templateManager.getInternalTemplate("Feature Routes")
            createFile(libDir, "${names.kebab}.routes.ts", routesTpl.getText(props))
        }

        // Barrel export (overwrite nx default)
        val barrelLines = mutableListOf("export * from './lib/container/${names.componentFile}'")
        if (options.hasRouting) {
            barrelLines.add("export * from './lib/${names.kebab}.routes'")
        }
        overwriteFile(srcDir, "index.ts", barrelLines.joinToString("\n") + "\n")

        return containerDir.findChild("${names.componentFile}.ts")!!
    }
}

class FeatureLibScaffold(
    private val options: FeatureLibOptions,
    override val libName: String,
    private val publishable: Boolean,
    override val nxGenerator: String,
) : LibScaffold {

    override val typeLabel = "feature"
    override val requiredBuildPackage = if (publishable) NG_PACKAGR else null

    override fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String> = buildNxArgs(
        name = libName,
        relativePath = relativePath,
        prefix = options.prefix,
        style = "scss",
        tools = tools,
        publishable = publishable,
        importPath = importPath,
    )

    override fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry> {
        val names = FeatureLibNames(options, naming)
        val lib = "$relativePath/src/lib"
        val customEntries = mutableListOf(
            PreviewEntry("CREATE", "$lib/container/${names.componentFile}.ts"),
            PreviewEntry("CREATE", "$lib/container/${names.componentFile}.html"),
            PreviewEntry("CREATE", "$lib/container/${names.componentFile}.scss"),
            PreviewEntry("CREATE", "$lib/container/${names.componentFile}.spec.ts"),
            PreviewEntry("CREATE", "$lib/mapper/${names.kebab}.mapper.ts"),
            PreviewEntry("CREATE", "$lib/mapper/${names.kebab}.mapper.spec.ts"),
            PreviewEntry("CREATE", "$lib/models/example.model.ts"),
            PreviewEntry("UPDATE", "$relativePath/src/index.ts"),
        )
        if (options.hasStore) {
            customEntries.add(PreviewEntry("CREATE", "$lib/store/${names.kebab}.store.ts"))
            customEntries.add(PreviewEntry("CREATE", "$lib/store/${names.kebab}.state.ts"))
            customEntries.add(PreviewEntry("CREATE", "$lib/store/${names.kebab}.store.spec.ts"))
        }
        if (options.hasFacade) {
            customEntries.add(PreviewEntry("CREATE", "$lib/facade/${names.facadeFile}.ts"))
            customEntries.add(PreviewEntry("CREATE", "$lib/facade/${names.facadeFile}.spec.ts"))
        }
        if (options.hasForm) {
            customEntries.add(PreviewEntry("CREATE", "$lib/form/${names.formFile}.ts"))
            customEntries.add(PreviewEntry("CREATE", "$lib/form/${names.formName}.model.ts"))
            customEntries.add(PreviewEntry("CREATE", "$lib/form/${names.formFile}.spec.ts"))
        }
        if (options.hasRouting) {
            customEntries.add(PreviewEntry("CREATE", "$lib/${names.kebab}.routes.ts"))
        }
        return customEntries
    }

    override fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile =
        FeatureLibGenerator(project).generate(libRoot, options, naming)
}
