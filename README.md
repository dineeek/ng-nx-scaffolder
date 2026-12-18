<p align="center">
  <img src="assets/screenshots/logo/ng-nx-scaffolder.png" alt="ng-nx-scaffolder" width="120" />
</p>

# ng-nx-scaffolder

![Build](https://github.com/dineeek/ng-nx-scaffolder/actions/workflows/ci.yml/badge.svg)
[![Marketplace](https://img.shields.io/jetbrains/plugin/v/31141?label=Marketplace)](https://plugins.jetbrains.com/plugin/31141-angular-nx-scaffolder)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/31141)](https://plugins.jetbrains.com/plugin/31141-angular-nx-scaffolder)
![Release](https://img.shields.io/github/v/release/dineeek/ng-nx-scaffolder)
![License](https://img.shields.io/badge/license-MIT-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-blue)
![IntelliJ](https://img.shields.io/badge/IntelliJ-2024.1+-purple)

IntelliJ / WebStorm plugin for scaffolding Angular and Nx libraries. Uses `nx generate` under the hood to create the library structure, then adds Angular architectural patterns on top.

## Requirements

- IntelliJ IDEA Ultimate 2024.1+ or WebStorm 2024.1+
- macOS or Linux. Windows is not supported yet.
- **Angular 17 to 22**: generated code uses standalone components, `inject()`, and `@ngrx/signals` signalStore
- **Nx 18 to 24** workspace with `@nx/angular` installed. Tested on Nx 18, 19, 20 and 24 with Angular 17, 18, 19 and 22
- Node.js available in your login shell

## How It Works

1. You select a lib type and fill in the dialog (name, prefix, options)
2. Plugin auto-detects workspace tools (ESLint, Jest/Vitest, Stylelint, Prettier)
3. **Dry-run preview** shows which files Nx will create, and you confirm before proceeding
4. Plugin runs `nx generate @nx/angular:library` to create the lib scaffold (all config files)
5. Plugin replaces the default component with the architectural pattern you selected
6. Success notification with the lib name

All config files (tsconfig, jest/vitest, eslint, project.json, etc.) come directly from Nx, with no hardcoded templates. If you cancel, or nx fails, the plugin puts the workspace back the way it was.

## Features

### Nx Library Generators

Access via **Right-click > New > ng-nx-scaffolder** or **File > New > ng-nx-scaffolder**.

![Menu Actions](assets/screenshots/menu/menu-actions.png)

---

#### Feature Library

Generates a full feature lib with a container component and optional architectural layers:

| Option | Default | What it generates |
|-|-|-|
| Store | on | `store/{name}.store.ts`, `{name}.state.ts`, `{name}.store.spec.ts`, NgRx SignalStore |
| Facade | off | `facade/{name}-facade.service.ts` + spec, abstraction layer over store |
| Form | off | `form/{name}-form.service.ts`, `{name}-form.model.ts` + spec, typed reactive form |
| Routing | off | `{name}.routes.ts`, Angular route config |

Always generates: container component (`.ts`, `.html`, `.scss`, `.spec.ts`), mapper, models folder, barrel `index.ts`.

<details>
<summary>Screenshots</summary>

| Create | Preview | Generated |
|-|-|-|
| ![Create](assets/screenshots/marketplace/feature-dialog.png) | ![Preview](assets/screenshots/marketplace/preview.png) | ![Generated](assets/screenshots/marketplace/generated.png) |

</details>

---

#### Data Access Library

Generates an Angular service with `HttpClient` injection + spec.

<details>
<summary>Screenshots</summary>

| Create | Preview | Generated |
|-|-|-|
| ![Create](assets/screenshots/data-access/create.png) | ![Preview](assets/screenshots/data-access/preview.png) | ![Generated](assets/screenshots/data-access/generated.png) |

</details>

---

#### Model Library

Generates a TypeScript interface file with barrel export.

<details>
<summary>Screenshots</summary>

| Create | Preview | Generated |
|-|-|-|
| ![Create](assets/screenshots/model/create.png) | ![Preview](assets/screenshots/model/preview.png) | ![Generated](assets/screenshots/model/generated.png) |

</details>

---

#### UI Library

Generates a standalone Angular component (OnPush) with barrel export.

<details>
<summary>Screenshots</summary>

| Create | Preview | Generated |
|-|-|-|
| ![Create](assets/screenshots/ui/create.png) | ![Preview](assets/screenshots/ui/preview.png) | ![Generated](assets/screenshots/ui/generated.png) |

</details>

---

#### Util Library

Generates a utility file with spec and barrel export.

<details>
<summary>Screenshots</summary>

| Create | Preview | Generated |
|-|-|-|
| ![Create](assets/screenshots/util/create.png) | ![Preview](assets/screenshots/util/preview.png) | ![Generated](assets/screenshots/util/generated.png) |

</details>

---

### Live Templates

Type the abbreviation in any `.ts` file and press Tab:

| Abbreviation | Expansion |
|-|-|
| `rxm` | `rxMethod<T>(pipe(switchMap(...)))`, NgRx SignalStore rxMethod |
| `inj` | `private readonly name = inject(Service)`, auto-derives name from service |

## Workspace Auto-Detection

The plugin automatically detects your workspace configuration:

| Tool | Detection method | Effect |
|-|-|-|
| ESLint | `.eslintrc.*` or `eslint.config.*` at workspace root | `--linter=none` if absent |
| Jest | `jest.config.*` or `jest.preset.*` at workspace root | `--unitTestRunner=jest` |
| Vitest | `vitest.config.*` or `vitest.workspace.*` at workspace root | `--unitTestRunner=vitest`. On Nx 24, Nx picks the Vitest setup for Angular libraries itself |
| Stylelint | `.stylelintrc.*` at workspace root | Detected for reference |
| Prettier | `.prettierrc*` at workspace root | Detected for reference |
| Nx version | `node_modules/nx/package.json` | The name is passed as `--name` from Nx 20, and positionally before |
| File naming | The default component in the Nx dry run | See [File naming](#file-naming) |

### File naming

Nx 24 with Angular 22 creates file and class names without the type suffix, where older versions create `orders-ui.component.ts`. The plugin reads the style from the component Nx would create and uses the same one for its own files.

| Nx creates | Component | Service |
|-|-|-|
| `orders-ui.component.ts` | `orders.component.ts`, `OrdersComponent` | `orders.service.ts`, `OrdersService` |
| `orders-ui.ts` | `orders.ts`, `Orders` | `orders.ts`, `Orders` |

Store, mapper, model, route and util files keep their names in both styles.

![The same feature library previewed on Nx 20 and on Nx 24](assets/screenshots/marketplace/naming.png)

## Settings

**Settings > Tools > Angular/Nx Scaffolder**

| Setting | Default | Description |
|-|-|-|
| Selector prefix | `app` | Component selector prefix |
| Nx generator | `@nx/angular:library` | Generator command (override for custom workspace generators) |

## Development

Building needs JDK 17.

### Build

```bash
./gradlew build
```

### Run in sandbox IDE

```bash
./gradlew runIde
```

### Run tests

```bash
./gradlew test
```

### Run end-to-end tests

```bash
scripts/create-e2e-workspace.sh 24 /tmp/nx-workspace
scripts/e2e.sh /tmp/nx-workspace
```

The first script creates an Nx workspace of the given major version. The second generates every library type through the plugin, then runs the workspace's own test, build, lint and type-check on the result. CI runs both against Nx 18, 19, 20 and 24.

### Build distributable

```bash
./gradlew buildPlugin
```

Produces `build/distributions/ng-nx-scaffolder-{version}.zip`.

### Release

1. Set `version` in `build.gradle.kts` and add the change notes
2. Merge to `main`
3. Push a tag `v{version}`

The Release workflow runs the checks, publishes to JetBrains Marketplace with the `PUBLISH_TOKEN` repository secret and creates the GitHub release.

## Installation

### From JetBrains Marketplace

**Settings > Plugins > Marketplace**, search for `Angular/Nx Scaffolder`.

### From disk

1. `./gradlew buildPlugin`
2. **Settings > Plugins > Gear icon > Install Plugin from Disk**
3. Select `build/distributions/ng-nx-scaffolder-{version}.zip`
4. Restart the IDE

## License

MIT
