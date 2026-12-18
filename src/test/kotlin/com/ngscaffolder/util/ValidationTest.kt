package com.ngscaffolder.util

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ValidationTest {

    @Test
    fun `valid kebab-case names`() {
        listOf("my-feature", "users", "data-access", "a", "my-lib-123", "a1b2c3").forEach {
            assertTrue(NamingUtils.isKebabCase(it), "Expected '$it' to be valid")
        }
    }

    @Test
    fun `rejects empty string`() {
        assertFalse(NamingUtils.isKebabCase(""))
    }

    @Test
    fun `rejects uppercase`() {
        assertFalse(NamingUtils.isKebabCase("MyFeature"))
        assertFalse(NamingUtils.isKebabCase("myFeature"))
        assertFalse(NamingUtils.isKebabCase("MY-FEATURE"))
    }

    @Test
    fun `rejects spaces`() {
        assertFalse(NamingUtils.isKebabCase("my feature"))
    }

    @Test
    fun `rejects starting with number`() {
        assertFalse(NamingUtils.isKebabCase("1my-feature"))
    }

    @Test
    fun `rejects starting with hyphen`() {
        assertFalse(NamingUtils.isKebabCase("-my-feature"))
    }

    @Test
    fun `rejects a trailing hyphen`() {
        assertFalse(NamingUtils.isKebabCase("my-feature-"))
    }

    @Test
    fun `rejects doubled hyphens`() {
        assertFalse(NamingUtils.isKebabCase("my--feature"))
    }

    @Test
    fun `rejects underscores`() {
        assertFalse(NamingUtils.isKebabCase("my_feature"))
    }

    @Test
    fun `rejects special characters`() {
        assertFalse(NamingUtils.isKebabCase("my.feature"))
        assertFalse(NamingUtils.isKebabCase("my@feature"))
    }
}
