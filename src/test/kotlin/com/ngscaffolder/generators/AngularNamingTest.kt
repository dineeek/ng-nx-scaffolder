package com.ngscaffolder.generators

import com.ngscaffolder.dialogs.PreviewEntry
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AngularNamingTest {

    @Test
    fun `nx default component with a type suffix keeps the suffix`() {
        val naming = AngularNaming.fromDryRun(
            listOf(
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.ts"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.html"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.scss"),
            ),
        )

        assertTrue(naming.hasTypeSuffix)
        assertEquals("orders.component", naming.componentFile("orders"))
        assertEquals("OrdersComponent", naming.componentClass("Orders"))
        assertEquals("orders.service", naming.serviceFile("orders"))
        assertEquals("OrdersService", naming.serviceClass("Orders"))
    }

    @Test
    fun `nx default component without a type suffix drops the suffix`() {
        val naming = AngularNaming.fromDryRun(
            listOf(
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.ts"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.html"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.scss"),
            ),
        )

        assertFalse(naming.hasTypeSuffix)
        assertEquals("orders", naming.componentFile("orders"))
        assertEquals("Orders", naming.componentClass("Orders"))
        assertEquals("orders-facade", naming.serviceFile("orders-facade"))
        assertEquals("OrdersFacade", naming.serviceClass("OrdersFacade"))
    }

    @Test
    fun `a dry run with no component keeps the suffix`() {
        val naming = AngularNaming.fromDryRun(
            listOf(
                PreviewEntry("CREATE", "libs/orders-model/src/lib/orders-model.ts"),
                PreviewEntry("CREATE", "libs/orders-model/README.md"),
                PreviewEntry("UPDATE", "tsconfig.base.json"),
            ),
        )

        assertTrue(naming.hasTypeSuffix)
    }

    @Test
    fun `files outside the lib sources do not decide the style`() {
        val naming = AngularNaming.fromDryRun(
            listOf(
                PreviewEntry("CREATE", "libs/orders-ui/src/styles.scss"),
                PreviewEntry("CREATE", "libs/orders-ui/src/lib/orders-ui/orders-ui.component.html"),
            ),
        )

        assertTrue(naming.hasTypeSuffix)
    }
}
