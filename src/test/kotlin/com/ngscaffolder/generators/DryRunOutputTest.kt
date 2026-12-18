package com.ngscaffolder.generators

import com.ngscaffolder.dialogs.PreviewEntry
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DryRunOutputTest {

    @Test
    fun `parses create and update lines and skips the rest`() {
        val output = """
            NX  Generating @nx/angular:library

            CREATE libs/shop/orders-ui/project.json
              UPDATE tsconfig.base.json
            DELETE libs/old/file.ts

            NOTE: The "dryRun" flag means no changes were made.
        """.trimIndent()

        assertEquals(
            listOf(
                PreviewEntry("CREATE", "libs/shop/orders-ui/project.json"),
                PreviewEntry("UPDATE", "tsconfig.base.json"),
            ),
            parseDryRunOutput(output),
        )
    }

    @Test
    fun `parses lines that nx printed with colors`() {
        val output = "\u001B[32mCREATE\u001B[39m libs/shop/orders-ui/project.json\n\u001B[33mUPDATE\u001B[39m nx.json"

        assertEquals(
            listOf(
                PreviewEntry("CREATE", "libs/shop/orders-ui/project.json"),
                PreviewEntry("UPDATE", "nx.json"),
            ),
            parseDryRunOutput(output),
        )
    }

    @Test
    fun `drops the nx default sources that the plugin replaces`() {
        val entries = listOf(
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.ts"),
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.spec.ts"),
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.html"),
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.ts"),
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.html"),
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.scss"),
            PreviewEntry("CREATE", "libs/orders-model/src/lib/orders-model.ts"),
            PreviewEntry("CREATE", "libs/orders-ui/src/index.ts"),
            PreviewEntry("CREATE", "libs/orders-ui/project.json"),
        )

        assertEquals(
            listOf(
                PreviewEntry("CREATE", "libs/orders-ui/src/index.ts"),
                PreviewEntry("CREATE", "libs/orders-ui/project.json"),
            ),
            filterCleanedFiles(entries),
        )
    }

    @Test
    fun `drops the root files the plugin restores and the nx publishing side effects`() {
        val entries = listOf(
            PreviewEntry("UPDATE", "nx.json"),
            PreviewEntry("UPDATE", "package.json"),
            PreviewEntry("UPDATE", ".prettierignore"),
            PreviewEntry("CREATE", "project.json"),
            PreviewEntry("CREATE", ".verdaccio/config.yml"),
            PreviewEntry("UPDATE", "tsconfig.base.json"),
            PreviewEntry("CREATE", "libs/orders-ui/package.json"),
        )

        assertEquals(
            listOf(
                PreviewEntry("UPDATE", "tsconfig.base.json"),
                PreviewEntry("CREATE", "libs/orders-ui/package.json"),
            ),
            filterCleanedFiles(entries),
        )
    }

    @Test
    fun `a file nx creates and the plugin rewrites is listed once, as created`() {
        val nxEntries = listOf(
            PreviewEntry("CREATE", "libs/orders-ui/src/index.ts"),
            PreviewEntry("UPDATE", "tsconfig.base.json"),
        )
        val customEntries = listOf(
            PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders/orders.component.ts"),
            PreviewEntry("UPDATE", "libs/orders-ui/src/index.ts"),
        )

        assertEquals(
            listOf(
                PreviewEntry("CREATE", "libs/orders-ui/src/index.ts"),
                PreviewEntry("UPDATE", "tsconfig.base.json"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders/orders.component.ts"),
            ),
            mergePreviewEntries(nxEntries, customEntries),
        )
    }

    @Test
    fun `an update to a file nx does not create stays in the preview`() {
        val customEntries = listOf(PreviewEntry("UPDATE", "libs/orders-ui/src/index.ts"))

        assertEquals(customEntries, mergePreviewEntries(emptyList(), customEntries))
    }

    @Test
    fun `reads the lib root from the first source file`() {
        val entries = listOf(
            PreviewEntry("UPDATE", "tsconfig.base.json"),
            PreviewEntry("CREATE", "libs/shop/orders-ui/orders-ui/src/index.ts"),
        )

        assertEquals("libs/shop/orders-ui/orders-ui", extractLibRoot(entries))
    }

    @Test
    fun `finds no lib root without a source file`() {
        assertNull(extractLibRoot(listOf(PreviewEntry("UPDATE", "tsconfig.base.json"))))
    }

    @Test
    fun `moves nested preview paths to the target folder`() {
        val entries = listOf(
            PreviewEntry("CREATE", "libs/shop/orders-ui/orders-ui/src/index.ts"),
            PreviewEntry("UPDATE", "tsconfig.base.json"),
        )

        assertEquals(
            listOf(
                PreviewEntry("CREATE", "libs/shop/orders-ui/src/index.ts"),
                PreviewEntry("UPDATE", "tsconfig.base.json"),
            ),
            flattenPreviewEntries(entries, "libs/shop/orders-ui/orders-ui", "libs/shop/orders-ui"),
        )
    }
}
