package com.ngscaffolder.generators

import com.intellij.openapi.vfs.VirtualFile

internal fun createFile(dir: VirtualFile, fileName: String, content: String) {
    val file = dir.createChildData(null, fileName)
    file.setBinaryContent(content.toByteArray())
}

internal fun overwriteFile(dir: VirtualFile, fileName: String, content: String) {
    val existing = dir.findChild(fileName)
    if (existing != null) {
        existing.setBinaryContent(content.toByteArray())
    } else {
        createFile(dir, fileName, content)
    }
}

internal fun cleanNxDefaultFiles(libDir: VirtualFile) {
    val srcLib = libDir.findChild("src")?.findChild("lib") ?: return
    for (child in srcLib.children) {
        child.delete(null)
    }
}
