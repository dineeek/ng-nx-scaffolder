package com.ngscaffolder.generators

import com.intellij.openapi.vfs.VirtualFile

class WorkspaceSnapshot(
    val preservedFiles: Map<String, ByteArray>,
    val tsconfigBase: ByteArray?,
    val hadVerdaccio: Boolean,
)

class WorkspaceFiles(private val workspaceRoot: VirtualFile) {

    fun detectNpmScope(): String? {
        val packageJson = java.io.File(workspaceRoot.path, "package.json")
        if (!packageJson.exists()) return null
        val match = Regex("\"name\"\\s*:\\s*\"(@[^/]+)/").find(packageJson.readText())
        return match?.groupValues?.get(1)
    }

    fun detectLibsDir(): String? {
        val nxJson = java.io.File(workspaceRoot.path, "nx.json")
        if (!nxJson.exists()) return null

        return Regex("\"libsDir\"\\s*:\\s*\"([^\"]+)\"").find(nxJson.readText())?.groupValues?.get(1)
    }

    fun isInstalled(packageName: String): Boolean =
        java.io.File(workspaceRoot.path, "node_modules/$packageName/package.json").isFile

    fun snapshot(): WorkspaceSnapshot {
        val filesToPreserve = listOf(
            ".prettierignore", "nx.json", "package.json", "project.json",
            "package-lock.json", "yarn.lock", "pnpm-lock.yaml", "bun.lock", "bun.lockb",
        )
        val snapshot = mutableMapOf<String, ByteArray>()
        for (name in filesToPreserve) {
            val diskFile = java.io.File(workspaceRoot.path, name)
            if (diskFile.exists()) snapshot[name] = diskFile.readBytes()
        }

        val tsconfigBase = java.io.File(workspaceRoot.path, TSCONFIG_BASE)

        return WorkspaceSnapshot(
            preservedFiles = snapshot,
            tsconfigBase = if (tsconfigBase.exists()) tsconfigBase.readBytes() else null,
            hadVerdaccio = java.io.File(workspaceRoot.path, VERDACCIO).exists(),
        )
    }

    fun restore(snapshot: WorkspaceSnapshot) {
        for ((name, content) in snapshot.preservedFiles) {
            java.io.File(workspaceRoot.path, name).writeBytes(content)
            workspaceRoot.findChild(name)?.refresh(false, false)
        }
        cleanupNxSideEffects(snapshot)
    }

    fun rollback(snapshot: WorkspaceSnapshot, libRoots: List<String>) {
        restore(snapshot)

        if (snapshot.tsconfigBase != null) {
            java.io.File(workspaceRoot.path, TSCONFIG_BASE).writeBytes(snapshot.tsconfigBase)
            workspaceRoot.findChild(TSCONFIG_BASE)?.refresh(false, false)
        }

        for (libRoot in libRoots) {
            findByPath(libRoot)?.delete(this)
        }
    }

    private fun cleanupNxSideEffects(snapshot: WorkspaceSnapshot) {
        val verdaccio = workspaceRoot.findChild(VERDACCIO)
        if (verdaccio != null && !snapshot.hadVerdaccio) verdaccio.delete(this)
        // Remove root project.json if it was created by Nx (not present before generation)
        if ("project.json" !in snapshot.preservedFiles) {
            val rootProject = workspaceRoot.findChild("project.json")
            if (rootProject != null) rootProject.delete(this)
        }
    }

    fun flattenNestedLib(nxLibRoot: String, targetPath: String) {
        if (nxLibRoot == targetPath) return
        val nestedDir = findByPath(nxLibRoot) ?: return
        val targetDir = findByPath(targetPath) ?: return
        for (child in nestedDir.children) {
            child.move(this, targetDir)
        }
        nestedDir.delete(this)
        fixFlattenedPaths(targetDir, nxLibRoot, targetPath)
        fixWorkspaceRootPaths(nxLibRoot, targetPath)
    }

    private fun fixFlattenedPaths(libDir: VirtualFile, nxLibRoot: String, targetPath: String) {
        // Nx generated paths for the nested location, fix them to the flattened one
        val nxDepth = nxLibRoot.count { it == '/' } + 1  // e.g. libs/user/user = 3
        val targetDepth = targetPath.count { it == '/' } + 1  // e.g. libs/user = 2
        val extraLevels = nxDepth - targetDepth
        if (extraLevels <= 0) return

        val oldRelative = "../".repeat(nxDepth)      // e.g. ../../../
        val newRelative = "../".repeat(targetDepth)    // e.g. ../../

        for (file in libDir.children) {
            if (file.isDirectory) continue

            val original = String(file.contentsToByteArray())
            var content = original
            content = content.replace(oldRelative, newRelative)
            content = content.replace(nxLibRoot, targetPath)
            // Fix doubled project name (e.g. "random-random" → "random", "random/random" → "random")
            val nxName = nxLibRoot.substringAfterLast("/")
            val targetName = targetPath.substringAfterLast("/")
            content = content.replace("$targetName-$nxName", targetName)
            content = content.replace("$targetName/$nxName", targetName)
            if (content != original) file.setBinaryContent(content.toByteArray())
        }
    }

    private fun fixWorkspaceRootPaths(nxLibRoot: String, targetPath: String) {
        // Fix tsconfig.base.json path alias (e.g. "button/button" → "button", path libs/button/button/... → libs/button/...)
        val tsconfigFile = java.io.File(workspaceRoot.path, TSCONFIG_BASE)
        if (!tsconfigFile.exists()) return
        var content = tsconfigFile.readText()
        content = content.replace(nxLibRoot, targetPath)
        // Fix doubled alias key (e.g. "@scope/button/button" → "@scope/button")
        val nxName = nxLibRoot.substringAfterLast("/")
        val targetName = targetPath.substringAfterLast("/")
        val doubledName = "$targetName/$nxName"
        content = content.replace(doubledName, targetName)
        tsconfigFile.writeText(content)
        workspaceRoot.findChild(TSCONFIG_BASE)?.refresh(false, false)
    }

    fun findByPath(relativePath: String): VirtualFile? {
        var dir: VirtualFile? = workspaceRoot
        for (segment in relativePath.split("/")) {
            dir = dir?.findChild(segment) ?: return null
        }
        return dir
    }

    companion object {
        const val TSCONFIG_BASE = "tsconfig.base.json"
        private const val VERDACCIO = ".verdaccio"
    }
}
