package com.ngscaffolder.generators

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class GeneratedCodeTest : BasePlatformTestCase() {

    private val suffixed = AngularNaming(hasTypeSuffix = true)
    private val plain = AngularNaming(hasTypeSuffix = false)

    fun `test every scaffold previews exactly the sources it writes`() {
        for (naming in listOf(suffixed, plain)) {
            for (lib in scaffolds()) {
                val libRoot = generate(lib, naming)
                val written = sources(libRoot)
                val previewed = lib.customFiles("lib-root", naming)
                    .filter { it.operation == "CREATE" }
                    .map { it.path.removePrefix("lib-root/src/lib/") }
                    .toSortedSet()

                assertEquals("${lib.libName}, type suffix ${naming.hasTypeSuffix}", previewed, written)
            }
        }
    }

    fun `test form service builds a non-nullable control`() {
        val libRoot = generate(feature(hasForm = true), suffixed)

        assertEquals(
            """
            import { Injectable } from '@angular/core'
            import { FormControl, FormGroup } from '@angular/forms'
            import { type IOrdersForm } from './orders-form.model'

            @Injectable()
            export class OrdersFormService {
              private readonly form = new FormGroup<IOrdersForm>({
                myControl: new FormControl<string>('', { nonNullable: true })
              })

              get formGroup (): FormGroup<IOrdersForm> {
                return this.form
              }
            }

            """.trimIndent(),
            read(libRoot, "form/orders-form.service.ts"),
        )
    }

    fun `test container with no layer imports only what it uses`() {
        val libRoot = generate(feature(), suffixed)

        assertEquals(
            """
            import { ChangeDetectionStrategy, Component } from '@angular/core'

            @Component({
              selector: 'app-orders-container',
              standalone: true,
              imports: [],
              templateUrl: './orders-container.component.html',
              styleUrls: ['./orders-container.component.scss'],
              providers: [],
              changeDetection: ChangeDetectionStrategy.OnPush
            })
            export class OrdersContainerComponent {
            }

            """.trimIndent(),
            read(libRoot, "container/orders-container.component.ts"),
        )
    }

    fun `test container with every layer injects the facade and the form`() {
        val libRoot = generate(feature(hasStore = true, hasFacade = true, hasForm = true), suffixed)

        assertEquals(
            """
            import { ChangeDetectionStrategy, Component, inject } from '@angular/core'
            import { OrdersStore } from '../store/orders.store'
            import { OrdersFacadeService } from '../facade/orders-facade.service'
            import { OrdersFormService } from '../form/orders-form.service'

            @Component({
              selector: 'app-orders-container',
              standalone: true,
              imports: [],
              templateUrl: './orders-container.component.html',
              styleUrls: ['./orders-container.component.scss'],
              providers: [OrdersStore, OrdersFacadeService, OrdersFormService],
              changeDetection: ChangeDetectionStrategy.OnPush
            })
            export class OrdersContainerComponent {
              protected readonly facade = inject(OrdersFacadeService)
              protected readonly formService = inject(OrdersFormService)
            }

            """.trimIndent(),
            read(libRoot, "container/orders-container.component.ts"),
        )
    }

    fun `test container spec has no unused import`() {
        val libRoot = generate(feature(), suffixed)

        val spec = read(libRoot, "container/orders-container.component.spec.ts")
        assertTrue(spec, spec.contains("import { NO_ERRORS_SCHEMA } from '@angular/core'\n"))
        assertTrue(spec, spec.contains("import { OrdersContainerComponent } from './orders-container.component'\n"))
    }

    fun `test mapper without a store is an empty class with no import`() {
        val libRoot = generate(feature(), suffixed)

        assertEquals("export class OrdersMapper {\n}\n", read(libRoot, "mapper/orders.mapper.ts"))
    }

    fun `test mapper with a store maps the example model to the state`() {
        val libRoot = generate(feature(hasStore = true), suffixed)

        assertEquals(
            """
            import { type IExample } from '../models/example.model'
            import { type IOrdersState } from '../store/orders.state'

            export class OrdersMapper {
              static fromExampleToStoreModel (example: IExample[]): IOrdersState {
                return {} as IOrdersState
              }
            }

            """.trimIndent(),
            read(libRoot, "mapper/orders.mapper.ts"),
        )
    }

    fun `test routes constant keeps the word boundary`() {
        val libRoot = generate(feature(name = "user-profile", hasRouting = true), suffixed)

        val routes = read(libRoot, "user-profile.routes.ts")
        assertTrue(routes, routes.contains("export const USER_PROFILE_ROUTES: Route[] = ["))
        assertTrue(routes, routes.contains("from './container/user-profile-container.component'"))
    }

    fun `test data access spec uses the http testing providers`() {
        val libRoot = generate(DataAccessLibScaffold("orders", "orders-data-access", false, ANGULAR_LIBRARY), suffixed)

        val spec = read(libRoot, "orders/orders.service.spec.ts")
        assertTrue(spec, spec.contains("providers: [provideHttpClient(), provideHttpClientTesting()]"))
        assertFalse(spec, spec.contains("HttpClientTestingModule"))
    }

    fun `test feature without a type suffix names classes, files and imports alike`() {
        val lib = feature(hasStore = true, hasFacade = true, hasForm = true, hasRouting = true)
        val libRoot = generate(lib, plain)

        val container = read(libRoot, "container/orders-container.ts")
        assertTrue(container, container.contains("import { OrdersFacade } from '../facade/orders-facade'\n"))
        assertTrue(container, container.contains("import { OrdersForm } from '../form/orders-form'\n"))
        assertTrue(container, container.contains("templateUrl: './orders-container.html'"))
        assertTrue(container, container.contains("providers: [OrdersStore, OrdersFacade, OrdersForm]"))
        assertTrue(container, container.contains("export class OrdersContainer {"))
        assertTrue(read(libRoot, "container/orders-container.spec.ts").contains("from './orders-container'\n"))
        assertTrue(read(libRoot, "facade/orders-facade.ts").contains("export class OrdersFacade {"))
        assertTrue(read(libRoot, "facade/orders-facade.spec.ts").contains("from './orders-facade'\n"))
        assertTrue(read(libRoot, "form/orders-form.ts").contains("export class OrdersForm {"))
        assertTrue(read(libRoot, "form/orders-form.spec.ts").contains("from './orders-form'\n"))
        assertTrue(read(libRoot, "orders.routes.ts").contains("from './container/orders-container'\n"))
        assertEquals(
            "export * from './lib/container/orders-container'\nexport * from './lib/orders.routes'\n",
            VfsUtil.loadText(libRoot.findFileByRelativePath("src/index.ts")!!),
        )
    }

    fun `test ui and data access without a type suffix`() {
        val uiRoot = generate(UiLibScaffold("order-card", "order-card-ui", "app", false, ANGULAR_LIBRARY), plain)
        val dataAccessRoot = generate(DataAccessLibScaffold("orders", "orders-data-access", false, ANGULAR_LIBRARY), plain)

        val component = read(uiRoot, "order-card/order-card.ts")
        assertTrue(component, component.contains("selector: 'app-order-card'"))
        assertTrue(component, component.contains("templateUrl: './order-card.html'"))
        assertTrue(component, component.contains("export class OrderCard {}"))
        assertEquals(
            "export { OrderCard } from './lib/order-card/order-card'\n",
            VfsUtil.loadText(uiRoot.findFileByRelativePath("src/index.ts")!!),
        )
        assertTrue(read(dataAccessRoot, "orders/orders.ts").contains("export class Orders {"))
        assertTrue(read(dataAccessRoot, "orders/orders.spec.ts").contains("import { Orders } from './orders'\n"))
        assertEquals(
            "export { Orders } from './lib/orders/orders'\n",
            VfsUtil.loadText(dataAccessRoot.findFileByRelativePath("src/index.ts")!!),
        )
    }

    private fun scaffolds(): List<LibScaffold> = listOf(
        feature(hasStore = true, hasFacade = true, hasForm = true, hasRouting = true),
        feature(),
        DataAccessLibScaffold("orders", "orders-data-access", false, ANGULAR_LIBRARY),
        ModelLibScaffold("orders", "orders-model", false),
        UiLibScaffold("order-card", "order-card-ui", "app", false, ANGULAR_LIBRARY),
        UtilLibScaffold("date-helpers", "date-helpers-util", false, ANGULAR_LIBRARY),
    )

    private fun feature(
        name: String = "orders",
        hasStore: Boolean = false,
        hasFacade: Boolean = false,
        hasForm: Boolean = false,
        hasRouting: Boolean = false,
    ) = FeatureLibScaffold(
        FeatureLibOptions(name, "app", hasStore, hasFacade, hasForm, hasRouting),
        libName = "$name-feature",
        publishable = false,
        nxGenerator = ANGULAR_LIBRARY,
    )

    private var libCount = 0

    private fun generate(lib: LibScaffold, naming: AngularNaming): VirtualFile {
        val root = myFixture.tempDirFixture.findOrCreateDir("lib-${libCount++}")

        return WriteAction.computeAndWait<VirtualFile, Throwable> {
            val src = root.createChildDirectory(this, "src")
            src.createChildData(this, "index.ts")
            src.createChildDirectory(this, "lib")
            lib.generate(project, root, naming)
            root
        }
    }

    private fun read(libRoot: VirtualFile, sourcePath: String): String =
        VfsUtil.loadText(libRoot.findFileByRelativePath("src/lib/$sourcePath")!!)

    private fun sources(libRoot: VirtualFile): Set<String> {
        val lib = libRoot.findFileByRelativePath("src/lib")!!
        val files = sortedSetOf<String>()
        VfsUtil.iterateChildrenRecursively(lib, null) { file ->
            if (!file.isDirectory) files.add(VfsUtil.getRelativePath(file, lib)!!)
            true
        }

        return files
    }

    private companion object {
        const val ANGULAR_LIBRARY = "@nx/angular:library"
    }
}
