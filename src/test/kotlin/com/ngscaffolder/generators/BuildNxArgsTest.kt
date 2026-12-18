package com.ngscaffolder.generators

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class BuildNxArgsTest {

    @Test
    fun `up to nx 19 the name is positional`() {
        listOf(16, 18, 19).forEach { nxMajorVersion ->
            val args = buildNxArgs(
                name = "my-feature",
                relativePath = "libs/sales/my-feature",
                tools = tools(nxMajorVersion = nxMajorVersion),
            )

            assertEquals(
                listOf("my-feature", "--directory=libs/sales/my-feature", "--standalone"),
                args.take(3),
                "nx $nxMajorVersion",
            )
        }
    }

    @Test
    fun `from nx 20 the name is a flag, and also when the nx version is unknown`() {
        listOf(20, 24, 0).forEach { nxMajorVersion ->
            val args = buildNxArgs(
                name = "my-feature",
                relativePath = "libs/sales/my-feature",
                tools = tools(nxMajorVersion = nxMajorVersion),
            )

            assertEquals(
                listOf("--name=my-feature", "--directory=libs/sales/my-feature", "--standalone"),
                args.take(3),
                "nx $nxMajorVersion",
            )
        }
    }

    @Test
    fun `js lib args follow the same name rule`() {
        val args = buildJsLibNxArgs(name = "my-model", relativePath = "libs/my-model", tools = tools(nxMajorVersion = 24))

        assertEquals(listOf("--name=my-model", "--directory=libs/my-model", "--unitTestRunner=jest"), args)
    }

    @Test
    fun `includes prefix when provided`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", prefix = "app", tools = tools())

        assertTrue(args.contains("--prefix=app"))
    }

    @Test
    fun `omits prefix when null`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", prefix = null, tools = tools())

        assertFalse(args.any { it.startsWith("--prefix=") })
    }

    @Test
    fun `includes style when not none`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", style = "scss", tools = tools())

        assertTrue(args.contains("--style=scss"))
    }

    @Test
    fun `omits style when none`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", style = "none", tools = tools())

        assertFalse(args.any { it.startsWith("--style=") })
    }

    @Test
    fun `adds linter none when eslint absent`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", tools = tools(hasEslint = false))

        assertTrue(args.contains("--linter=none"))
    }

    @Test
    fun `omits linter none when eslint present`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", tools = tools(hasEslint = true))

        assertFalse(args.contains("--linter=none"))
    }

    @Test
    fun `sets the detected test runner`() {
        TestRunner.entries.forEach { runner ->
            val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", tools = tools(testRunner = runner))

            assertTrue(args.contains("--unitTestRunner=${runner.cliValue}"), "runner $runner")
        }
    }

    @Test
    fun `leaves the test runner to nx when the angular generator has no plain vitest option`() {
        val args = buildNxArgs(
            name = "my-lib",
            relativePath = "libs/my-lib",
            tools = tools(testRunner = TestRunner.VITEST, angularTestRunner = null),
        )

        assertFalse(args.any { it.startsWith("--unitTestRunner=") })
    }

    @Test
    fun `js lib args keep the plain vitest runner`() {
        val args = buildJsLibNxArgs(
            name = "my-model",
            relativePath = "libs/my-model",
            tools = tools(testRunner = TestRunner.VITEST, angularTestRunner = null),
        )

        assertTrue(args.contains("--unitTestRunner=vitest"))
    }

    @Test
    fun `publishable adds the flag and the import path`() {
        val args = buildNxArgs(
            name = "my-lib",
            relativePath = "libs/my-lib",
            tools = tools(),
            publishable = true,
            importPath = "@org/my-lib",
        )

        assertTrue(args.containsAll(listOf("--publishable", "--importPath=@org/my-lib")))
    }

    @Test
    fun `not publishable leaves the import path out`() {
        val args = buildNxArgs(name = "my-lib", relativePath = "libs/my-lib", tools = tools(), importPath = "@org/my-lib")

        assertFalse(args.any { it.startsWith("--importPath=") || it == "--publishable" })
    }

    @Test
    fun `js lib args carry no standalone flag`() {
        val args = buildJsLibNxArgs(name = "my-model", relativePath = "libs/my-model", tools = tools())

        assertEquals(listOf("my-model", "--directory=libs/my-model", "--unitTestRunner=jest"), args)
    }

    @Test
    fun `js lib args turn the test runner off when tests are skipped`() {
        val args = buildJsLibNxArgs(name = "my-model", relativePath = "libs/my-model", tools = tools(), skipTests = true)

        assertTrue(args.contains("--unitTestRunner=none"))
    }

    private fun tools(
        hasEslint: Boolean = true,
        testRunner: TestRunner = TestRunner.JEST,
        nxMajorVersion: Int = 18,
        angularTestRunner: String? = testRunner.cliValue,
    ) = WorkspaceTools(
        hasEslint = hasEslint,
        hasStylelint = false,
        hasPrettier = false,
        testRunner = testRunner,
        nxMajorVersion = nxMajorVersion,
        angularTestRunner = angularTestRunner,
    )
}
