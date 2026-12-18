package com.ngscaffolder.generators

private const val FIRST_NX_WITHOUT_POSITIONAL_NAME = 20

fun buildNxArgs(
    name: String,
    relativePath: String,
    prefix: String? = null,
    style: String = "none",
    tools: WorkspaceTools,
    publishable: Boolean = false,
    importPath: String? = null,
): List<String> {
    val args = nameAndDirectory(name, relativePath, tools).toMutableList()
    args.add("--standalone")
    if (prefix != null) args.add("--prefix=$prefix")
    if (style != "none") args.add("--style=$style")
    if (!tools.hasEslint) args.add("--linter=none")
    tools.angularTestRunner?.let { args.add("--unitTestRunner=$it") }
    if (publishable) {
        args.add("--publishable")
        args.add("--importPath=${importPath ?: name}")
    }
    return args
}

fun buildJsLibNxArgs(
    name: String,
    relativePath: String,
    tools: WorkspaceTools,
    skipTests: Boolean = false,
    publishable: Boolean = false,
    importPath: String? = null,
): List<String> {
    val args = nameAndDirectory(name, relativePath, tools).toMutableList()
    if (!tools.hasEslint) args.add("--linter=none")
    args.add("--unitTestRunner=${if (skipTests) "none" else tools.testRunner.cliValue}")
    if (publishable) {
        args.add("--publishable")
        args.add("--importPath=${importPath ?: name}")
    }
    return args
}

// Nx 20 and newer exit with "Schema does not support positional arguments" when the name is positional.
private fun nameAndDirectory(name: String, relativePath: String, tools: WorkspaceTools): List<String> {
    val hasPositionalName = tools.nxMajorVersion in 1 until FIRST_NX_WITHOUT_POSITIONAL_NAME

    return if (hasPositionalName) {
        listOf(name, "--directory=$relativePath")
    } else {
        listOf("--name=$name", "--directory=$relativePath")
    }
}
