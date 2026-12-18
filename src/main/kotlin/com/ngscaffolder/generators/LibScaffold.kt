package com.ngscaffolder.generators

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.ngscaffolder.dialogs.PreviewEntry

internal const val NG_PACKAGR = "ng-packagr"

interface LibScaffold {
    val libName: String
    val typeLabel: String
    val nxGenerator: String
    val requiredBuildPackage: String?

    fun nxArgs(relativePath: String, importPath: String, tools: WorkspaceTools): List<String>

    fun customFiles(relativePath: String, naming: AngularNaming): List<PreviewEntry>

    fun generate(project: Project, libRoot: VirtualFile, naming: AngularNaming): VirtualFile
}

interface ScaffoldUi {
    fun confirmPreview(entries: List<PreviewEntry>): Boolean

    fun showError(title: String, message: String)
}
