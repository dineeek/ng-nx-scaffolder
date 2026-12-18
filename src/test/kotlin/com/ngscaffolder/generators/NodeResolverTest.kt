package com.ngscaffolder.generators

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NodeResolverTest {

    @Test
    fun `reads name and value pairs`() {
        val env = NodeResolver.parseEnvironment("PATH=/usr/local/bin:/usr/bin\nNVM_DIR=/Users/dev/.nvm\n")

        assertEquals(mapOf("PATH" to "/usr/local/bin:/usr/bin", "NVM_DIR" to "/Users/dev/.nvm"), env)
    }

    @Test
    fun `keeps everything after the first equals sign`() {
        val env = NodeResolver.parseEnvironment("NODE_OPTIONS=--max-old-space-size=4096")

        assertEquals(mapOf("NODE_OPTIONS" to "--max-old-space-size=4096"), env)
    }

    @Test
    fun `skips shell banner lines and lines without a valid name`() {
        val output = """
            Welcome back, last login: today = fine
            PATH=/usr/bin
              indented=continuation of a multi-line value
            =missing name
            no equals sign here
        """.trimIndent()

        assertEquals(mapOf("PATH" to "/usr/bin"), NodeResolver.parseEnvironment(output))
    }
}
