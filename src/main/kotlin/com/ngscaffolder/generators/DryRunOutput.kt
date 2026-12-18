package com.ngscaffolder.generators

import com.ngscaffolder.dialogs.PreviewEntry

private val ansiColor = Regex("\u001B\\[[0-9;]*m")

fun parseDryRunOutput(output: String): List<PreviewEntry> {
    val regex = Regex("^(CREATE|UPDATE)\\s+(.+)$")
    return output.lines()
        .mapNotNull { regex.matchEntire(it.replace(ansiColor, "").trim()) }
        .map { PreviewEntry(it.groupValues[1], it.groupValues[2]) }
}

fun filterCleanedFiles(entries: List<PreviewEntry>): List<PreviewEntry> {
    val cleanedPattern = Regex(".*/src/lib/.+")
    // Workspace root files we restore or that are Nx side effects
    val ignoredUpdates = setOf(".prettierignore", "nx.json", "package.json")
    val ignoredRootCreates = setOf("project.json")
    return entries.filter { entry ->
        val fileName = entry.path.substringAfterLast("/")
        !entry.path.startsWith(".verdaccio")
            && !(entry.operation == "CREATE" && cleanedPattern.matches(entry.path))
            && !(entry.operation == "UPDATE" && fileName in ignoredUpdates)
            && !(entry.operation == "CREATE" && !entry.path.contains("/") && fileName in ignoredRootCreates)
    }
}

fun mergePreviewEntries(nxEntries: List<PreviewEntry>, customEntries: List<PreviewEntry>): List<PreviewEntry> {
    val createdByNx = nxEntries.filter { it.operation == "CREATE" }.map { it.path }.toSet()

    return nxEntries + customEntries.filterNot { it.operation == "UPDATE" && it.path in createdByNx }
}

fun extractLibRoot(entries: List<PreviewEntry>): String? {
    return entries.firstOrNull { it.path.contains("/src/") }
        ?.path?.substringBefore("/src/")
}

fun flattenPreviewEntries(entries: List<PreviewEntry>, nxLibRoot: String, targetPath: String): List<PreviewEntry> {
    if (nxLibRoot == targetPath) return entries
    return entries.map { entry ->
        if (entry.path.startsWith(nxLibRoot)) {
            entry.copy(path = targetPath + entry.path.removePrefix(nxLibRoot))
        } else {
            entry
        }
    }
}
