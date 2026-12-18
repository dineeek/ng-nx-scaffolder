import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.0.21"
    id("org.jetbrains.intellij.platform") version "2.11.0"
    id("io.gitlab.arturbosch.detekt") version "1.23.7"
}

group = "com.ngscaffolder"
version = "1.1.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2024.1.7")
        pluginVerifier()
        testFramework(TestFrameworkType.Platform)
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.10.2")
}

kotlin {
    jvmToolchain(17)

    compilerOptions {
        // The plugin runs on the IDE's Kotlin stdlib, and 2024.1 bundles 1.9. A newer API level breaks it there.
        apiVersion.set(KotlinVersion.KOTLIN_1_9)
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "com.ngscaffolder.ng-nx-scaffolder"
        name = "Angular/Nx Scaffolder"
        version = project.version.toString()
        description = """
            <p>
                <b>Scaffold Angular and Nx libraries.</b> Stop burning AI tokens on boilerplate.
                Right-click a folder, name the library, check the file tree and click Generate.
                The plugin creates one of five library types: feature, data access, UI, model or util.
                Nx writes the config files (tsconfig, test setup, ESLint, project.json), so they match your Nx version.
            </p>
            <p><img src="https://raw.githubusercontent.com/dineeek/ng-nx-scaffolder/main/assets/screenshots/marketplace/preview.png" alt="File tree preview before a feature library is generated" width="640"/></p>

            <h3>What you get</h3>
            <ul>
                <li><b>Feature library</b>. Every feature library gets:
                    <ul>
                        <li>a container component, the entry component of the feature</li>
                        <li>a mapper class that turns API models into state</li>
                    </ul>
                    In the dialog you tick what else you need:
                    <ul>
                        <li>a signalStore for the feature state</li>
                        <li>a facade service between the component and the store</li>
                        <li>a form service with a typed reactive form</li>
                        <li>routes</li>
                    </ul>
                </li>
                <li><b>Data access library</b>: an HttpClient service with a spec</li>
                <li><b>UI library</b>: a standalone OnPush component with a spec, HTML and SCSS</li>
                <li><b>Model library</b>: a TypeScript interface</li>
                <li><b>Util library</b>: a utility file with a spec</li>
                <li>Tick <b>Publishable</b> on any of them and Nx adds <code>ng-package.json</code> and <code>package.json</code></li>
            </ul>
            <p><img src="https://raw.githubusercontent.com/dineeek/ng-nx-scaffolder/main/assets/screenshots/marketplace/feature-dialog.png" alt="New Feature Library dialog" width="640"/></p>

            <h3>It follows your workspace</h3>
            <ul>
                <li>File and class names follow what Nx itself generates in your workspace. Newer workspaces get
                    <code>orders.ts</code> with class <code>Orders</code>. Workspaces that keep the type suffix get
                    <code>orders.component.ts</code> with class <code>OrdersComponent</code>.</li>
                <li>The plugin detects Jest or Vitest, and sets up ESLint only when the workspace uses it.</li>
                <li>Libraries can go in <code>libs/</code>, in <code>packages/</code>, or in the folder that
                    <code>workspaceLayout.libsDir</code> names in <code>nx.json</code>.</li>
                <li>Tested on four setups: Nx 18 with Angular 17, Nx 19 with Angular 18, Nx 20 with Angular 19
                    and Nx 24 with Angular 22. On each one the generated code compiles and its specs pass.
                    All four use npm. Yarn, pnpm and Bun are untested.</li>
            </ul>
            <p><img src="https://raw.githubusercontent.com/dineeek/ng-nx-scaffolder/main/assets/screenshots/marketplace/naming.png" alt="The same library previewed with and without the type suffix" width="640"/></p>

            <h3>It leaves the workspace clean</h3>
            <ul>
                <li>You see every file in a tree before the plugin writes anything.</li>
                <li>Nx also edits <code>nx.json</code>, <code>package.json</code>, the lockfile and <code>.prettierignore</code>
                    when it generates a library. The plugin undoes the edits to those four files,
                    because the generated library works without them.</li>
                <li>If you cancel, or nx fails, the plugin puts the workspace back the way it was.</li>
            </ul>

            <h3>How to use</h3>
            <ol>
                <li>Right-click a folder inside <code>libs/</code> or <code>packages/</code></li>
                <li>Select <b>New → ng-nx-scaffolder → [Library Type]</b></li>
                <li>Enter the library name in kebab-case</li>
                <li>Review the file preview and click <b>Generate</b></li>
            </ol>

            <h3>Requirements</h3>
            <ul>
                <li>Angular 17 to 22. The generated code uses standalone components and <code>inject()</code>.</li>
                <li>Nx 18 to 24 with <code>@nx/angular</code> installed</li>
                <li><code>@ngrx/signals</code> installed, if you tick the store</li>
                <li>Node.js, in a version your Nx supports</li>
                <li>macOS or Linux. Windows is not supported yet.</li>
                <li>IntelliJ IDEA or WebStorm 2024.1 or newer</li>
            </ul>
            <p>
                Two defaults are in <b>Settings → Tools → Angular/Nx Scaffolder</b>. One is the selector prefix of new components.
                The other is the Nx generator that creates the library. Its default is <code>@nx/angular:library</code>.
            </p>
        """.trimIndent()
        changeNotes = """
            <h3>1.1.0</h3>
            <ul>
                <li>Works with Nx 20 and Nx 24. Version 1.0.0 failed there with "Schema does not support positional arguments".</li>
                <li>File and class names follow the workspace. Where Nx creates <code>orders.ts</code> and <code>Orders</code>,
                    the plugin does too. Workspaces that keep <code>.component.ts</code> and <code>.service.ts</code> get those names.</li>
                <li>Libraries can live in <code>packages/</code> or in the folder set as <code>workspaceLayout.libsDir</code>,
                    as well as in <code>libs/</code>.</li>
                <li>Vitest workspaces on Nx 24 get the test setup that Nx picks for them.</li>
                <li>The test setup file that Nx generates stays as it is. Version 1.0.0 replaced it with a Jest import
                    that newer <code>jest-preset-angular</code> versions no longer ship.</li>
                <li>On Nx 18 and 19, the ESLint config of a generated library points at the right root config.</li>
                <li>Cancel stops nx and puts the workspace back the way it was. A failed generation does the same.</li>
                <li>A <code>.verdaccio</code> folder that existed before generation is kept, and the lockfile is restored
                    together with <code>package.json</code>.</li>
                <li>The generated form service compiles in strict mode, and generated code passes the default Nx lint rules.</li>
                <li>The preview lists <code>index.ts</code> once, and no longer shows Nx files that the plugin replaces.</li>
                <li>After it generates a publishable library, the plugin tells you when <code>ng-packagr</code> is not installed.</li>
                <li>The selector prefix is validated, and a library name can no longer end with a hyphen.</li>
                <li>No deprecated IntelliJ API calls on 2026.3.</li>
                <li>The plugin no longer bundles its own Kotlin runtime, so the download is much smaller.</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = "241"
            untilBuild = provider { null }
        }
        vendor {
            name = "dineeek"
            url = "https://github.com/dineeek/ng-nx-scaffolder"
        }
    }
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
    pluginVerification {
        failureLevel = listOf(
            VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS,
            VerifyPluginTask.FailureLevel.INVALID_PLUGIN,
            VerifyPluginTask.FailureLevel.DEPRECATED_API_USAGES,
        )
        ides {
            create(IntelliJPlatformType.IntellijIdeaCommunity, "2024.1.7")
            create(IntelliJPlatformType.IntellijIdea, "2026.3.1")
        }
    }
}

detekt {
    config.setFrom(files("detekt.yml"))
    buildUponDefaultConfig = true
}

tasks {
    test {
        useJUnitPlatform()

        val nxWorkspace = providers.gradleProperty("nxWorkspace")

        if (nxWorkspace.isPresent) {
            systemProperty("nx.e2e.workspace", nxWorkspace.get())
            systemProperty("nx.e2e.libsDir", providers.gradleProperty("nxLibsDir").getOrElse("libs"))
        } else {
            exclude("**/e2e/**")
        }
    }
}
