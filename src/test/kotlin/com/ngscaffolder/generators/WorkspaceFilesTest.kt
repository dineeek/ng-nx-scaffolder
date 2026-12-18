package com.ngscaffolder.generators

import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File
import kotlin.io.path.createTempDirectory

class WorkspaceFilesTest : BasePlatformTestCase() {

    private lateinit var workspace: File

    override fun setUp() {
        super.setUp()
        workspace = createTempDirectory("workspace-files").toFile().canonicalFile
        File(workspace, "nx.json").writeText("{}\n")
    }

    override fun tearDown() {
        try {
            workspace.deleteRecursively()
        } finally {
            super.tearDown()
        }
    }

    fun `test reads the npm scope from the root package json`() {
        File(workspace, "package.json").writeText("{\n  \"name\": \"@acme/source\",\n  \"version\": \"0.0.0\"\n}\n")

        assertEquals("@acme", workspaceFiles().detectNpmScope())
    }

    fun `test finds no npm scope in an unscoped package name`() {
        File(workspace, "package.json").writeText("{ \"name\": \"source\" }\n")

        assertNull(workspaceFiles().detectNpmScope())
    }

    fun `test reads the libs dir from nx json`() {
        File(workspace, "nx.json").writeText("{ \"workspaceLayout\": { \"appsDir\": \"apps\", \"libsDir\": \"modules\" } }\n")

        assertEquals("modules", workspaceFiles().detectLibsDir())
    }

    fun `test finds no libs dir when nx json sets none`() {
        assertNull(workspaceFiles().detectLibsDir())
    }

    fun `test a package with a package json in node modules is installed`() {
        File(workspace, "node_modules/ng-packagr").mkdirs()
        File(workspace, "node_modules/ng-packagr/package.json").writeText("{ \"name\": \"ng-packagr\" }\n")

        assertTrue(workspaceFiles().isInstalled("ng-packagr"))
    }

    fun `test a package missing from node modules is not installed`() {
        assertFalse(workspaceFiles().isInstalled("ng-packagr"))
    }

    private fun workspaceFiles() =
        WorkspaceFiles(LocalFileSystem.getInstance().refreshAndFindFileByPath(workspace.path)!!)
}
