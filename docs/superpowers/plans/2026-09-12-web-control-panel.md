# Verina Web Control Panel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an opt-in LAN Web control panel that is bundled into Verina and can create, inspect, edit, enable, disable, and delete rules.

**Architecture:** A dedicated Android foreground service owns a small socket HTTP server and publishes its runtime state. A narrow rule-store interface connects REST handlers to the existing Room repository, while generated Android assets serve a React SPA. Gradle builds the SPA before Android packaging.

**Tech Stack:** Kotlin, Android foreground services, Room, DataStore, Gson, JUnit 4, React, TypeScript, Rsbuild, Tailwind CSS, shadcn/ui, TanStack React Router, Vitest, Testing Library.

---

## File map

- `app/src/main/java/lv/aki/verina/web/http/*`: request/response primitives, parser, port binding, socket server, static asset routing.
- `app/src/main/java/lv/aki/verina/web/api/*`: API DTOs, validation, JSON mapping, REST routing, and the rule-store boundary.
- `app/src/main/java/lv/aki/verina/web/service/*`: preferences, runtime status, network URL discovery, and foreground service lifecycle.
- `app/src/test/java/lv/aki/verina/web/*`: pure JVM tests for every isolated server/API behavior.
- `web/src/lib/*`: shared Web API client and rule types.
- `web/src/components/ui/*`: shadcn/ui primitives checked into source.
- `web/src/components/*`: app shell, rule list, action editor, and reusable feedback components.
- `web/src/routes/*`: TanStack Router route tree and pages.
- `web/src/**/*.test.tsx`: Web behavior tests.
- `app/build.gradle.kts`: npm build tasks and generated-assets registration.

### Task 1: Scaffold and verify the Web toolchain

**Files:**
- Create: `web/package.json`, `web/package-lock.json`, `web/tsconfig.json`, `web/rsbuild.config.ts`, `web/postcss.config.mjs`, `web/components.json`, `web/index.html`, `web/src/index.css`, `web/src/main.tsx`, `web/src/test/setup.ts`
- Modify: `.gitignore`

- [ ] Create the package manifest with scripts `dev`, `build`, `test`, and `test:run`; dependencies for React, TanStack React Router, Radix Slot/Switch/Dialog/Select, class-variance-authority, clsx, lucide-react, tailwind-merge; and dev dependencies for Rsbuild React, TypeScript, Tailwind/PostCSS, Vitest, jsdom, and Testing Library.
- [ ] Run `cd web && npm install`; expect a lockfile and exit 0.
- [ ] Add a smoke test that renders a placeholder root and asserts `Verina` is visible.
- [ ] Run `cd web && npm run test:run`; expect RED because the root is absent.
- [ ] Add the minimal React root, global Tailwind layers, and Rsbuild/Vitest configuration.
- [ ] Re-run `cd web && npm run test:run`; expect the smoke test to pass.

### Task 2: Add HTTP primitives and safe static routing

**Files:**
- Create: `app/src/main/java/lv/aki/verina/web/http/HttpRequest.kt`, `HttpResponse.kt`, `HttpRequestParser.kt`, `StaticAssetHandler.kt`
- Test: `app/src/test/java/lv/aki/verina/web/http/HttpRequestParserTest.kt`, `StaticAssetHandlerTest.kt`

- [ ] Write parser tests for a GET request, a JSON request body read by exact content length, an oversized body, and malformed request lines; run `./gradlew testDebugUnitTest --tests '*HttpRequestParserTest'` and expect RED because the classes do not exist.
- [ ] Implement `HttpRequest(method, path, headers, body)` and `HttpResponse(status, contentType, body, extraHeaders)` plus a parser capped at 16 KiB headers and 1 MiB bodies.
- [ ] Re-run the parser tests and expect all pass.
- [ ] Write static routing tests proving `/` maps to `index.html`, `/rules/12` falls back to `index.html`, `/assets/app.js` stays an asset path, and encoded/decoded traversal is rejected; run and expect RED.
- [ ] Implement `StaticAssetHandler` behind `AssetSource.open(path)` with MIME mapping and SPA fallback; run the static routing tests and expect all pass.

### Task 3: Select the first available port and serve requests

**Files:**
- Create: `app/src/main/java/lv/aki/verina/web/http/PortSelector.kt`, `WebControlServer.kt`
- Test: `app/src/test/java/lv/aki/verina/web/http/PortSelectorTest.kt`, `WebControlServerTest.kt`

- [ ] Write a fake-binder test proving occupied 3189 and 3190 select 3191, and non-address-in-use failures are surfaced; run the focused tests and expect RED.
- [ ] Implement `PortSelector(startPort = 3189, endPort = 3289, bind)` so only `BindException` advances and exhaustion throws a descriptive exception; re-run and expect pass.
- [ ] Write a loopback integration test that starts `WebControlServer` on a test range, sends `GET /health`, and verifies a complete HTTP response and shutdown; run and expect RED.
- [ ] Implement the accept loop with `0.0.0.0` binding, a bounded worker pool, one request per connection, `Connection: close`, handler timeout, and idempotent `stop()`; re-run and expect pass.

### Task 4: Define and validate the rule JSON contract

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Create: `app/src/main/java/lv/aki/verina/web/api/RuleDtos.kt`, `RuleJsonCodec.kt`, `RuleValidator.kt`
- Test: `app/src/test/java/lv/aki/verina/web/api/RuleJsonCodecTest.kt`, `RuleValidatorTest.kt`

- [ ] Add Gson to the version catalog and app dependencies.
- [ ] Write tests that round-trip all rule/action fields and reject blank names, invalid events, empty actions, invalid action types/methods, blank URLs, and non-object JSON config fields; run and expect RED.
- [ ] Implement DTOs whose property names match the Web TypeScript types exactly, a Gson codec, and field-addressed validation errors.
- [ ] Re-run the focused codec/validator tests and expect pass.

### Task 5: Add the REST rule API through a deep store interface

**Files:**
- Modify: `app/src/main/java/lv/aki/verina/data/db/RuleDao.kt`, `app/src/main/java/lv/aki/verina/data/repository/RuleRepository.kt`
- Create: `app/src/main/java/lv/aki/verina/web/api/RuleStore.kt`, `RepositoryRuleStore.kt`, `RuleApiHandler.kt`, `WebRequestRouter.kt`
- Test: `app/src/test/java/lv/aki/verina/web/api/RuleApiHandlerTest.kt`

- [ ] Write handler tests using an in-memory `RuleStore` for list, detail, create, update, enable toggle, delete, 404, 400, and 405 responses; run and expect RED.
- [ ] Add a one-shot Room query `suspend fun getAllRulesWithActionsOnce()` and repository forwarding method.
- [ ] Implement `RuleStore` with `list/get/save/setEnabled/delete`, plus the repository adapter preserving `createdAt` and correctly rebinding action `ruleId` values.
- [ ] Implement `RuleApiHandler` and `WebRequestRouter`: route exact API paths, validate mutation bodies, return JSON errors, delegate non-API requests to static assets, and expose `/api/health`.
- [ ] Re-run all API tests and expect pass.

### Task 6: Implement service state, preferences, and foreground lifecycle

**Files:**
- Create: `app/src/main/java/lv/aki/verina/web/service/WebControlPreferences.kt`, `WebControlStatusStore.kt`, `NetworkAddressProvider.kt`, `WebControlService.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/java/lv/aki/verina/VerinaApplication.kt`
- Test: `app/src/test/java/lv/aki/verina/web/service/NetworkAddressProviderTest.kt`

- [ ] Write tests that ignore loopback/link-local IPv4 addresses and format valid HTTP URLs; run and expect RED.
- [ ] Implement pure address selection/formatting and Android interface enumeration; run the test and expect pass.
- [ ] Implement DataStore-backed `enabled: Flow<Boolean>` and `setEnabled(Boolean)`.
- [ ] Implement status states `Stopped`, `Starting`, `Running(port)`, `Error(message)` in a process singleton.
- [ ] Implement `WebControlService`: immediately start foreground, construct repository/API/assets/server, publish the selected port, close resources on destroy, and honor persisted disabled state on sticky restart.
- [ ] Register the unexported service with `foregroundServiceType="specialUse"` and its subtype property.

### Task 7: Add the Android settings entry

**Files:**
- Modify: `app/src/main/java/lv/aki/verina/ui/screen/settings/SettingsViewModel.kt`, `SettingsScreen.kt`
- Test: `app/src/test/java/lv/aki/verina/ui/screen/settings/WebControlPresentationTest.kt`

- [ ] Extract a pure presentation mapper and write tests for stopped, starting, running at 3189, fallback-port running, missing network address, and error states; run and expect RED.
- [ ] Implement the mapper and extend `SettingsUiState` with preference, runtime status, URL text, and warning/error copy; run focused tests and expect pass.
- [ ] Combine preferences/status in the ViewModel and add `toggleWebControl(context, enabled)` which persists state before starting/stopping the dedicated service.
- [ ] Add the “Web 控制面板” settings card with switch, status, actual URL, fallback-port note, retry action, and LAN trust warning.

### Task 8: Implement the Web rule API client and list page

**Files:**
- Create: `web/src/lib/types.ts`, `web/src/lib/api.ts`, `web/src/lib/api.test.ts`, `web/src/components/ui/button.tsx`, `card.tsx`, `switch.tsx`, `badge.tsx`, `separator.tsx`, `web/src/components/AppShell.tsx`, `RuleList.tsx`, `web/src/routes/router.tsx`, `RulesPage.tsx`, `web/src/routes/RulesPage.test.tsx`

- [ ] Write fetch-client tests for list and structured errors; run `cd web && npm run test:run` and expect RED.
- [ ] Implement typed same-origin methods `listRules`, `getRule`, `createRule`, `updateRule`, `setRuleEnabled`, and `deleteRule`; run client tests and expect pass.
- [ ] Write list-page tests for loaded rules, empty state, and switch rollback on API error; run and expect RED.
- [ ] Implement the responsive app shell with sidebar navigation and bottom Verina branding, then the rules page with status switch, summaries, loading/empty/error states, and add/edit navigation.
- [ ] Re-run Web tests and expect pass.

### Task 9: Implement single-rule creation and editing

**Files:**
- Create: `web/src/lib/rule-form.ts`, `web/src/lib/rule-form.test.ts`, `web/src/components/ui/input.tsx`, `textarea.tsx`, `label.tsx`, `select.tsx`, `dialog.tsx`, `web/src/components/RuleEditor.tsx`, `web/src/routes/RuleEditorPage.tsx`, `web/src/routes/RuleEditorPage.test.tsx`
- Modify: `web/src/routes/router.tsx`

- [ ] Write form tests for initial values, required name/action URL, event config object JSON, headers object JSON, adding/removing actions, and API payload conversion; run and expect RED.
- [ ] Implement form types, client validation, and exact DTO conversion; run form tests and expect pass.
- [ ] Write UI tests for loading an existing rule, creating a rule, updating one rule, and confirmed deletion; run and expect RED.
- [ ] Implement `/rules/new` and `/rules/$ruleId` editor routes with rule metadata, event config, ordered Webhook action forms, inline errors, dirty-navigation/browser warning, save, and delete confirmation.
- [ ] Re-run all Web tests and expect pass.

### Task 10: Bundle the SPA into Android assets

**Files:**
- Modify: `app/build.gradle.kts`, `.gitignore`

- [ ] Run `cd web && npm run build`; expect `web/dist/index.html` and hashed assets.
- [ ] Add incremental Gradle `npmInstall`, `buildWeb`, and `syncWebAssets` tasks. Register `app/build/generated/webAssets` as a main assets source directory and make `preBuild` depend on `syncWebAssets`.
- [ ] Run `./gradlew :app:mergeDebugAssets`; expect generated `web/index.html` and hashed JS/CSS beneath `app/build/intermediates/merged_assets/debug/mergeDebugAssets/out/web/`.
- [ ] Inspect the merged assets and fail the task if `web/index.html` is absent.

### Task 11: Full verification and documentation

**Files:**
- Modify: `README.md`

- [ ] Document enabling the Web entry, dynamic port fallback, URL display, LAN trust warning, and Node/npm build prerequisite.
- [ ] Run `cd web && npm run test:run`; expect zero failed tests.
- [ ] Run `cd web && npm run build`; expect exit 0.
- [ ] Run `./gradlew testDebugUnitTest`; expect exit 0 and zero failures.
- [ ] Run `./gradlew assembleDebug`; expect `BUILD SUCCESSFUL` and an APK under `app/build/outputs/apk/debug/`.
- [ ] Run `git diff --check`; expect no whitespace errors.
- [ ] Audit every user requirement against settings source, socket tests, Web routes/components, generated merged assets, and the successful APK build before marking the goal complete.
