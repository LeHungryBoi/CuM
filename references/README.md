# CuM Source Reference Index

This directory contains pinned source repositories for the framework and APIs CuM actually uses. Start here before changing module entry points, hooks, system scopes, service binding, RemotePreferences, input interception, or module metadata.

## Correct terminology

- **libxposed API 102** is the modern Xposed module-development API targeted by CuM. Its module entry extends \`io.github.libxposed.api.XposedModule\`.
- **libxposed service API** is the companion app-to-framework communication API (\`io.github.libxposed.service\`), including service binding, dynamic scope requests, RemotePreferences, and remote files.
- **Vector** is the framework host/runtime that loads modules and implements the framework side of libxposed. It is not a separate "Vector module API".
- Vector also supports legacy Xposed modules. CuM uses only modern libxposed.

## Pinned source repositories

| Local path | Upstream | Pinned revision | Use |
|---|---|---|---|
| \`references/libxposed-api/\` | [libxposed/api](https://github.com/libxposed/api) | \`39cac0845771547c9c67a3e3ce255af110a54a0e\` | API 102 module lifecycle, hook chain, invokers, exception modes, hot reload |
| \`references/libxposed-service/\` | [libxposed/service](https://github.com/libxposed/service) | \`3318940876192e29cf6ab07637e899e22a87ebf0\` | Service binding, dynamic scope, RemotePreferences, remote files, service hot reload |
| \`references/libxposed-example/\` | [libxposed/example](https://github.com/libxposed/example) | \`b94ee7e5f53d7039d38446b61605d6fa2a393c8f\` | Official API 102 example module |
| \`references/libxposed-helper/\` | [libxposed/helper](https://github.com/libxposed/helper) | \`d2fb47f6caf7150f58fd049476308415375c1162\` | Optional historical helper only; it compiles against API 100 and is not CuM's API 102 baseline |
| \`references/Vector/framework/\` | [JingMatrix/Vector](https://github.com/JingMatrix/Vector) | \`6f6b976e3315c158d501f743c3c609e80cae7ec8\` | Framework host source, releases, and exact libxposed submodule revisions |
| \`references/XGesture/\` | [qpst4/XGesture](https://github.com/qpst4/XGesture) | \`d5781e60b5c53982e34cf4469021f170e8148fb7\` | Advanced API 102 input-filter and gesture takeover implementation |
| \`references/EdgeX/\` | [fcmfcm1999/EdgeX](https://github.com/fcmfcm1999/EdgeX) | \`a48ec9b15fdcda75bb9c34e218eaaa69bcb42a31\` | Legacy reference for Android framework hook targets and input algorithms only |

The API and service commits above match the two gitlinks in the pinned Vector framework commit's \`xposed/libxposed\` and \`services/libxposed\` paths. This lets agents inspect the exact API/service source revisions associated with that framework snapshot rather than guessing from separately moving branch heads.

## Read in this order

### 1. libxposed module API

Source: \`references/libxposed-api/\`

Start with:

- \`README.md\` — module dependency, R8/ProGuard requirements, guide/Javadoc links.
- \`api/src/main/java/io/github/libxposed/api/XposedModule.java\` — required module entry base class.
- \`api/src/main/java/io/github/libxposed/api/XposedModuleInterface.java\` — process/package/system_server lifecycle callbacks and API-102 hot-reload callbacks.
- \`api/src/main/java/io/github/libxposed/api/XposedInterface.java\` — hook chain, invokers, exception modes, framework properties, API constants.
- \`api/src/main/java/io/github/libxposed/api/package-info.java\` — entry registration and module metadata documentation.

Official Javadocs:

- API 102 overview: https://libxposed.github.io/api/
- Package \`io.github.libxposed.api\`: https://libxposed.github.io/api/io/github/libxposed/api/package-summary.html
- \`XposedInterface\`: https://libxposed.github.io/api/io/github/libxposed/api/XposedInterface.html

### 2. libxposed service API

Source: \`references/libxposed-service/\`

Start with:

- \`README.md\` — dependency coordinate and Direct Boot requirements.
- \`service/src/main/java/io/github/libxposed/service/XposedServiceHelper.java\` — service listener registration and binder delivery.
- \`service/src/main/java/io/github/libxposed/service/XposedService.java\` — framework identity, capabilities, scopes, RemotePreferences, remote files, API-102 running-target and hot-reload methods.
- \`service/src/main/java/io/github/libxposed/service/RemotePreferences.java\` — remote SharedPreferences implementation.
- \`service/src/main/java/io/github/libxposed/service/XposedProvider.java\` — Direct-Boot-aware provider used to deliver the service.

Official Javadoc: https://libxposed.github.io/service/

### 3. Official API 102 example module

Source: \`references/libxposed-example/\`

Start with:

- \`app/src/main/java/io/github/libxposed/example/ModuleMainKt.kt\`
- \`app/src/main/java/io/github/libxposed/example/ModuleMain.java\`
- \`app/src/main/resources/META-INF/xposed/java_init.list\`
- \`app/src/main/resources/META-INF/xposed/module.prop\`
- \`app/src/main/resources/META-INF/xposed/scope.list\`
- \`app/proguard-rules.pro\`
- \`gradle/libs.versions.toml\`

Use this as the standard module skeleton and API-102 coding example. It demonstrates lifecycle callbacks, interceptor chains, invokers, service APIs, metadata, ProGuard rules, and API-102 hot-reload lifecycle.

### 4. Vector framework host

Source: \`references/Vector/framework/\`

Start with:

- \`README.md\` — framework purpose, compatibility, and developer resources.
- \`.gitmodules\` — exact upstream libxposed API and service repository remotes.
- Gitlink revisions \`xposed/libxposed\` and \`services/libxposed\` — versions actually bundled by this framework snapshot.

Use Vector source/releases for host compatibility and framework behavior, not as a substitute for the libxposed API contract. CuM intentionally does not initialize Vector's nested native dependencies.

### 5. Advanced gesture references

- XGesture uses modern libxposed API 102. For input interception, trace the full path from \`SlideIndexLibXposedModule.kt\` to \`SystemInputFilterHook.kt\`, \`SystemGestureTakeoverController.kt\`, \`TakeoverSessionPolicy.kt\`, the app-side bridge, and cleanup/recovery.
- EdgeX uses legacy Xposed APIs. Use it only to understand Android framework hook targets and input algorithms. Do not copy its legacy imports, entry registration, or hook API into CuM.

## CuM libxposed API 102 rules

1. Module dependency: \`compileOnly("io.github.libxposed:api:102.0.0")\`.
2. Service dependency: \`implementation("io.github.libxposed:service:102.0.0")\`.
3. \`META-INF/xposed/module.prop\` must keep \`minApiVersion=102\` and \`targetApiVersion=102\`.
4. The Java module entry must be registered in \`META-INF/xposed/java_init.list\` and extend \`io.github.libxposed.api.XposedModule\`.
5. Never use \`de.robv.android.xposed\`, \`XposedBridge\`, \`XposedHelpers\`, legacy \`assets/xposed_init\`, or legacy hook interfaces.
6. Use \`system\` as the special virtual scope name for system_server. \`android\` is a different package scope and is not a substitute. CuM's scope list is \`system\`, \`com.android.systemui\`, and \`com.aistudio.cumlauncher.vkmqrx\`.
7. API 102 forbids legacy Xposed API use by modules targeting 102 or higher. It adds hot reload; set \`autoHotReload=true\` only when CuM implements and validates both callbacks and old-hook cleanup.
8. Keep app-process, system_server, and SystemUI state separate. A successful service binder is not proof that hooks have loaded in either system process.

## Keeping references current

- Do not move submodule pins automatically. Review the Vector framework revision and its two libxposed gitlinks before updating API/service source pins.
- Vector has its own native and nested submodules. CuM's bootstrap script intentionally initializes only direct references; do not change it to \`--recursive\`.
- When upgrading the API baseline, update dependencies, module.prop, ProGuard rules, app entry/metadata, documentation, and tests together.
- Treat online Javadocs and pinned source as the API contract. The LSPosed modern-API guide is useful orientation, but defer to API 102 Javadocs and pinned source for version-specific behavior:
  https://github.com/LSPosed/LSPosed/wiki/Develop-Xposed-Modules-Using-Modern-Xposed-API.
