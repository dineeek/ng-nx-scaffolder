package com.ngscaffolder.generators

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LibScaffoldTest {

    private val options = FeatureLibOptions("orders", "app", hasStore = true, hasFacade = false, hasForm = false, hasRouting = false)

    @Test
    fun `publishable angular libraries need ng-packagr to build`() {
        val publishableLibs = listOf(
            FeatureLibScaffold(options, "orders-feature", publishable = true, nxGenerator = ANGULAR_LIBRARY),
            UiLibScaffold("badge", "badge-ui", "app", publishable = true, nxGenerator = ANGULAR_LIBRARY),
            DataAccessLibScaffold("orders", "orders-data-access", publishable = true, nxGenerator = ANGULAR_LIBRARY),
            UtilLibScaffold("date-helpers", "date-helpers-util", publishable = true, nxGenerator = ANGULAR_LIBRARY),
        )

        publishableLibs.forEach { assertEquals("ng-packagr", it.requiredBuildPackage, it.libName) }
    }

    @Test
    fun `libraries that are not publishable need no build package`() {
        val libs = listOf(
            FeatureLibScaffold(options, "orders-feature", publishable = false, nxGenerator = ANGULAR_LIBRARY),
            UiLibScaffold("badge", "badge-ui", "app", publishable = false, nxGenerator = ANGULAR_LIBRARY),
        )

        libs.forEach { assertNull(it.requiredBuildPackage, it.libName) }
    }

    @Test
    fun `a publishable model library builds with tsc and needs no build package`() {
        assertNull(ModelLibScaffold("orders", "orders-model", publishable = true).requiredBuildPackage)
    }

    private companion object {
        const val ANGULAR_LIBRARY = "@nx/angular:library"
    }
}
