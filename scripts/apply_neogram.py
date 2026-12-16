#!/usr/bin/env python3
"""
Neogram precision source patcher for exteraGram 13.2.2.
Every patch verifies its match and prints clear diagnostics.
"""
import json
import os
import re
import sys

REPO = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else os.getcwd()
TMSG = os.path.join(REPO, "TMessagesProj")
JAVA = os.path.join(TMSG, "src", "main", "java")


def read_text(path: str) -> str:
    with open(path, "r", encoding="utf-8") as f:
        return f.read()


def write_text(path: str, content: str) -> None:
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(content)


def patch_once(rel_path: str, target: str, replacement: str, required: bool = True, label: str = "") -> bool:
    full = os.path.join(REPO, rel_path)
    if not os.path.exists(full):
        if required:
            raise RuntimeError(f"[FAIL] Missing file: {rel_path}")
        print(f"[SKIP] Missing optional file: {rel_path}")
        return False
    text = read_text(full)
    if replacement in text:
        print(f"[OK-ALREADY] {label or rel_path}")
        return True
    if target not in text:
        if required:
            raise RuntimeError(f"[FAIL] Target not found in {rel_path} ({label}):\n{target[:240]}")
        print(f"[WARN] Optional target not found in {rel_path} ({label})")
        return False
    text = text.replace(target, replacement, 1)
    write_text(full, text)
    print(f"[PATCHED] {label or rel_path}")
    return True


def patch_regex(rel_path: str, pattern: str, replacement: str, count: int = 1, required: bool = True, label: str = "") -> bool:
    full = os.path.join(REPO, rel_path)
    if not os.path.exists(full):
        if required:
            raise RuntimeError(f"[FAIL] Missing file: {rel_path}")
        return False
    text = read_text(full)
    new_text, n = re.subn(pattern, replacement, text, count=count, flags=re.MULTILINE)
    if n == 0:
        if required:
            raise RuntimeError(f"[FAIL] Regex did not match in {rel_path} ({label}): {pattern}")
        print(f"[WARN] Optional regex not matched in {rel_path} ({label})")
        return False
    write_text(full, new_text)
    print(f"[PATCHED x{n}] {label or rel_path}")
    return True


def main():
    print(f"=== Applying Neogram 13.2.2 Patches to {REPO} ===")

    # 1. Package ID & Branding (gradle.properties, build.gradle, google-services.json, appicons, strings)
    patch_regex(
        "gradle.properties",
        r"^APP_PACKAGE=.*$",
        "APP_PACKAGE=com.neogram.messenger",
        label="gradle.properties APP_PACKAGE=com.neogram.messenger",
    )

    # Ensure APK filename uses Neogram prefix & disable R8 OOM on 16GB CI runners (keeps full release perf & signing)
    patch_once(
        "TMessagesProj/build.gradle",
        'output.outputFileName.set("exteraGram-${appTypeFlavorName}-${buildTypePrefix}${abi}-${formattedDate}.apk")',
        'output.outputFileName.set("Neogram-${appTypeFlavorName}-${buildTypePrefix}${abi}-${formattedDate}.apk")',
        required=False,
        label="APK output filename -> Neogram",
    )
    patch_once(
        "TMessagesProj/build.gradle",
        "        release {\n"
        "            jniDebuggable false\n"
        "            signingConfig signingConfigs.release\n"
        "            minifyEnabled true\n"
        "            shrinkResources true",
        "        release {\n"
        "            jniDebuggable false\n"
        "            signingConfig signingConfigs.release\n"
        "            minifyEnabled false\n"
        "            shrinkResources false",
        required=True,
        label="Disable R8 OOM on CI while preserving full release build",
    )
    patch_regex(
        "gradle.properties",
        r"^org\.gradle\.jvmargs=.*$",
        "org.gradle.jvmargs=-Xmx6144M -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8 -XX:+UseParallelGC",
        required=False,
        label="Tune Gradle heap to 6GB to avoid GitHub runner OOM",
    )

    # Update google-services.json package_name to com.neogram.messenger so Firebase initializes cleanly
    gs_path = os.path.join(TMSG, "google-services.json")
    if os.path.exists(gs_path):
        gs_txt = read_text(gs_path).replace("com.exteragram.messenger", "com.neogram.messenger")
        write_text(gs_path, gs_txt)
        print("[PATCHED] TMessagesProj/google-services.json -> com.neogram.messenger")

    # Update AndroidManifest-appicons.xml & GeneratedAppIcons.java so launcher aliases match com.neogram.messenger
    # Use leading quote so Java `package com.exteragram.messenger.appicons;` stays intact!
    for rel in (
        "TMessagesProj/src/main/AndroidManifest-appicons.xml",
        "TMessagesProj/src/main/java/com/exteragram/messenger/appicons/GeneratedAppIcons.java",
    ):
        p = os.path.join(REPO, rel)
        if os.path.exists(p):
            txt = read_text(p).replace('"com.exteragram.messenger.', '"com.neogram.messenger.')
            write_text(p, txt)
            print(f"[PATCHED] {rel} -> \"com.neogram.messenger.*\"")

    # Proguard keep rules for com.neogram.**
    pg_path = os.path.join(TMSG, "proguard-rules.pro")
    if os.path.exists(pg_path):
        pg = read_text(pg_path)
        if "com.neogram.**" not in pg:
            pg += "\n# Neogram classes\n-keep class com.neogram.** { *; }\n"
            write_text(pg_path, pg)
            print("[PATCHED] proguard-rules.pro keep com.neogram.**")

    # Strings branding (English + Ukrainian)
    for vals in ("values", "values-uk", "values-ru"):
        sp = os.path.join(TMSG, "src", "main", "res", vals, "strings.xml")
        if os.path.exists(sp):
            s = read_text(sp)
            s = re.sub(r'(<string name="AppName"[^>]*>)[^<]+(</string>)', r"\1Neogram\2", s)
            s = re.sub(r'(<string name="AppNameBeta"[^>]*>)[^<]+(</string>)', r"\1Neogram Beta\2", s)
            write_text(sp, s)
            print(f"[PATCHED] {vals}/strings.xml AppName -> Neogram")

        ep = os.path.join(TMSG, "src", "main", "res", vals, "extera.xml")
        if os.path.exists(ep):
            e = read_text(ep)
            e = re.sub(r'(<string name="exteraAppName"[^>]*>)[^<]+(</string>)', r"\1Neogram\2", e)
            e = re.sub(r'(<string name="Preferences"[^>]*>)[^<]+(</string>)', r"\1Neogram Studio\2", e)
            write_text(ep, e)
            print(f"[PATCHED] {vals}/extera.xml -> Neogram Studio")

    # 2. BuildVars.java: disable SUPPORTS_PASSKEYS (official-only) for clean custom APP_ID login
    patch_regex(
        "TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java",
        r"public static boolean SUPPORTS_PASSKEYS\s*=\s*[^;]+;",
        "public static boolean SUPPORTS_PASSKEYS = false;",
        required=False,
        label="BuildVars SUPPORTS_PASSKEYS = false",
    )

    # 3. ConnectionsManager.java — Ghost Mode MTProto packet interceptor
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java",
        "            object = modifiedRequest;\n            object = FeedRequestNormalizer.normalize(currentAccount, object);",
        "            object = modifiedRequest;\n"
        "            object = com.neogram.messenger.NeogramGhostController.filterOutgoingRequest(currentAccount, object);\n"
        "            if (object == null) {\n"
        "                Utilities.stageQueue.postRunnable(() -> {\n"
        "                    if (onComplete != null) {\n"
        "                        onComplete.run(new TLRPC.TL_boolTrue(), null);\n"
        "                    } else if (onCompleteTimestamp != null) {\n"
        "                        onCompleteTimestamp.run(new TLRPC.TL_boolTrue(), null, 0);\n"
        "                    }\n"
        "                });\n"
        "                return;\n"
        "            }\n"
        "            object = FeedRequestNormalizer.normalize(currentAccount, object);",
        required=True,
        label="ConnectionsManager Ghost Mode interceptor",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java",
        "                    PluginsHooks.PostRequestResult postHookResult = hooks.executePostRequestHook(requestName, currentAccount, resp, error);",
        "                    com.neogram.messenger.NeogramGhostController.onRequestCompleted(currentAccount, finalObject);\n"
        "                    PluginsHooks.PostRequestResult postHookResult = hooks.executePostRequestHook(requestName, currentAccount, resp, error);",
        required=True,
        label="ConnectionsManager Ghost Mode Mode-3 post-ack offline enforcement",
    )

    # 4. MessagesStorage.java — Bulletproof Anti-Delete (allows YOUR manual deletes, catches 100% of remote deletes + live UI badge refresh!)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java",
        "    private ArrayList<Long> markMessagesAsDeletedInternal(long dialogId, ArrayList<Integer> messages, boolean deleteFiles, int mode, int threadMessageId) {\n"
        "        SQLiteCursor cursor = null;\n"
        "        SQLitePreparedStatement state = null;\n"
        "        try {",
        "    private ArrayList<Long> markMessagesAsDeletedInternal(long dialogId, ArrayList<Integer> messages, boolean deleteFiles, int mode, int threadMessageId) {\n"
        "        if (com.neogram.messenger.NeogramConfig.getAntiDeleteEnabled() && mode == 0 && messages != null && !messages.isEmpty()) {\n"
        "            if (!com.neogram.messenger.NeogramHistoryDB.consumeUserAllowedDelete(currentAccount, dialogId, messages)) {\n"
        "                if (dialogId >= 0 || com.neogram.messenger.NeogramConfig.getAntiDeleteChannels()) {\n"
        "                    try {\n"
        "                        String neoIds = TextUtils.join(\",\", messages);\n"
        "                        SQLiteCursor neoCur = null;\n"
        "                        try {\n"
        "                            String sql = dialogId != 0\n"
        "                                ? String.format(Locale.US, \"SELECT uid, mid, data FROM messages_v2 WHERE uid IN(%d, %d) AND mid IN(%s)\", dialogId, -dialogId, neoIds)\n"
        "                                : String.format(Locale.US, \"SELECT uid, mid, data FROM messages_v2 WHERE uid > 0 AND mid IN(%s)\", neoIds);\n"
        "                            neoCur = database.queryFinalized(sql);\n"
        "                            while (neoCur.next()) {\n"
        "                                long neoDid = neoCur.longValue(0);\n"
        "                                int neoMid = neoCur.intValue(1);\n"
        "                                String neoPreview = \"\";\n"
        "                                NativeByteBuffer neoBuf = neoCur.byteBufferValue(2);\n"
        "                                if (neoBuf != null) {\n"
        "                                    try {\n"
        "                                        TLRPC.Message neoMsg = TLRPC.Message.TLdeserialize(neoBuf, neoBuf.readInt32(false), false);\n"
        "                                        if (neoMsg != null) {\n"
        "                                            if (neoMsg.message != null) neoPreview = neoMsg.message;\n"
        "                                            com.neogram.messenger.NeogramVaultGroup.archiveDeletedMessageToGroup(currentAccount, neoDid, neoMsg);\n"
        "                                        }\n"
        "                                    } catch (Throwable ignore) {}\n"
        "                                    neoBuf.reuse();\n"
        "                                }\n"
        "                                com.neogram.messenger.NeogramHistoryDB.markDeleted(currentAccount, neoDid, neoMid, neoPreview);\n"
        "                            }\n"
        "                        } finally {\n"
        "                            if (neoCur != null) neoCur.dispose();\n"
        "                        }\n"
        "                    } catch (Throwable ignore) {}\n"
        "                    com.neogram.messenger.NeogramHistoryDB.markDeletedBatch(currentAccount, dialogId, messages);\n"
        "                    com.neogram.messenger.NeogramHistoryDB.notifyDeletedUiRefresh(currentAccount);\n"
        "                    return new ArrayList<>();\n"
        "                }\n"
        "            }\n"
        "        }\n"
        "        SQLiteCursor cursor = null;\n"
        "        SQLitePreparedStatement state = null;\n"
        "        try {",
        required=True,
        label="MessagesStorage v7 Anti-Delete (allows user deletes + 100% remote capture)",
    )

    # 5. MessagesStorage.java — Edit History Vault (capture old message text before overwrite)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java",
        '                    cursor = database.queryFinalized(String.format(Locale.US, "SELECT uid, read_state, custom_params FROM messages_v2 WHERE mid = %d AND uid = %d LIMIT 1", message.id, MessageObject.getDialogId(message)));\n'
        "                    if (!cursor.next()) {\n"
        "                        cursor.dispose();\n"
        "                        return;\n"
        "                    }\n"
        "                    readState = cursor.intValue(1);\n"
        "                    customParams = cursor.byteBufferValue(2);",
        '                    cursor = database.queryFinalized(String.format(Locale.US, "SELECT uid, read_state, custom_params, data FROM messages_v2 WHERE mid = %d AND uid = %d LIMIT 1", message.id, MessageObject.getDialogId(message)));\n'
        "                    if (!cursor.next()) {\n"
        "                        cursor.dispose();\n"
        "                        return;\n"
        "                    }\n"
        "                    readState = cursor.intValue(1);\n"
        "                    customParams = cursor.byteBufferValue(2);\n"
        "                    if (com.neogram.messenger.NeogramConfig.getSaveEditHistory()) {\n"
        "                        NativeByteBuffer neoOldBuf = cursor.byteBufferValue(3);\n"
        "                        if (neoOldBuf != null) {\n"
        "                            try {\n"
        "                                TLRPC.Message neoOldMsg = TLRPC.Message.TLdeserialize(neoOldBuf, neoOldBuf.readInt32(false), false);\n"
        "                                if (neoOldMsg != null) {\n"
        "                                    com.neogram.messenger.NeogramHistoryDB.recordEdit(currentAccount, MessageObject.getDialogId(message), message.id, neoOldMsg.message, message.message);\n"
        "                                }\n"
        "                            } catch (Throwable ignore) {}\n"
        "                            neoOldBuf.reuse();\n"
        "                        }\n"
        "                    }",
        required=True,
        label="MessagesStorage Edit History Vault hook",
    )

    # 6. MessagesController.java — Bypass restricted copy/forward
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "    public boolean isChatNoForwards(TLRPC.Chat chat) {\n"
        "        if (chat == null) {",
        "    public boolean isChatNoForwards(TLRPC.Chat chat) {\n"
        "        if (com.neogram.messenger.NeogramConfig.getBypassNoForwards()) {\n"
        "            return false;\n"
        "        }\n"
        "        if (chat == null) {",
        required=True,
        label="MessagesController bypass isChatNoForwards",
    )

    # 7. FlagSecureReason.java — Allow screenshots everywhere
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/FlagSecureReason.java",
        "        if (isSecuredNow(window)) {",
        "        if (!com.neogram.messenger.NeogramConfig.getAllowScreenshots() && isSecuredNow(window)) {",
        required=True,
        label="FlagSecureReason allow screenshots",
    )

    # 8. MessageObject.java — 3-Mode View-Once Control (Standard / Phantom / Never Expire)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java",
        "    public boolean isSecretMedia() {\n"
        "        if (messageOwner instanceof TLRPC.TL_message_secret) {",
        "    public boolean isSecretMedia() {\n"
        "        if (com.neogram.messenger.NeogramKeepAliveHelper.shouldBypassSecretMedia(currentAccount, this)) {\n"
        "            return false;\n"
        "        }\n"
        "        if (messageOwner instanceof TLRPC.TL_message_secret) {",
        required=True,
        label="MessageObject 3-Mode View-Once isSecretMedia hook",
    )

    # 9. GlassEngine.java — Force Liquid Glass & Blur ON everywhere when Neogram Liquid Glass is active
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/utils/glass/GlassEngine.java",
        "        final boolean isBlurEnabled = LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR);\n"
        "        final boolean isLiquidGlassEnabled = LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);",
        "        final boolean neoForce = com.neogram.messenger.NeogramConfig.getLiquidGlassEverywhere() && com.neogram.messenger.NeogramConfig.getGlassForceAlwaysOn() && !com.neogram.messenger.NeogramPerformanceEngine.isPowerSaverActive();\n"
        "        final boolean isBlurEnabled = neoForce || LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR);\n"
        "        final boolean isLiquidGlassEnabled = neoForce || LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);",
        required=True,
        label="GlassEngine force Liquid Glass & Blur ON",
    )

    # 10. BlurredBackgroundDrawable.java — Liquid Glass Everywhere + Crystal Translucency & Specular Rim Tuning
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java",
        "    private boolean isLiquidGlassEffectEnabled() {\n"
        "        return liquidGlassEffectAllowed && getGlassSettings().isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33;\n"
        "    }",
        "    private boolean isLiquidGlassEffectEnabled() {\n"
        "        boolean allowed = liquidGlassEffectAllowed || com.neogram.messenger.NeogramConfig.getLiquidGlassEverywhere();\n"
        "        return allowed && getGlassSettings().isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33;\n"
        "    }",
        required=True,
        label="BlurredBackgroundDrawable Liquid Glass everywhere",
    )

    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java",
        "        backgroundColor = colorProvider.getBackgroundColor();\n"
        "        shadowColor = drawShadow ? colorProvider.getShadowColor() : 0;\n"
        "        strokeColorTop = glare ? colorProvider.getStrokeColorTop() : 0;\n"
        "        strokeColorBottom = glare ? colorProvider.getStrokeColorBottom() : 0;",
        "        backgroundColor = com.neogram.messenger.NeogramGlassEngine.tuneGlassBackgroundColor(colorProvider.getBackgroundColor());\n"
        "        shadowColor = drawShadow ? colorProvider.getShadowColor() : 0;\n"
        "        strokeColorTop = glare ? com.neogram.messenger.NeogramGlassEngine.tuneGlassStrokeTop(colorProvider.getStrokeColorTop()) : 0;\n"
        "        strokeColorBottom = glare ? com.neogram.messenger.NeogramGlassEngine.tuneGlassStrokeBottom(colorProvider.getStrokeColorBottom()) : 0;",
        required=True,
        label="BlurredBackgroundDrawable crystal tint & Fresnel rim",
    )

    # 11. LiquidGlassEffect.java — Optical Refraction, Chromatic RGB Dispersion & Gyroscope Fresnel Rim
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/LiquidGlassEffect.java",
        '            shader.setFloatUniform("thickness", thickness * scale);\n'
        '            shader.setFloatUniform("refract_intensity", this.intensity = intensity);\n'
        '            shader.setFloatUniform("refract_index", this.index = index);\n'
        '            shader.setFloatUniform("foreground_color_premultiplied", r, g, b, a);',
        '            float neoThickness = com.neogram.messenger.NeogramGlassEngine.scaleThickness(thickness);\n'
        '            float neoIntensity = com.neogram.messenger.NeogramGlassEngine.scaleRefractionIntensity(intensity);\n'
        '            float neoIndex = com.neogram.messenger.NeogramGlassEngine.scaleRefractionIndex(index);\n'
        '            shader.setFloatUniform("thickness", neoThickness * scale);\n'
        '            shader.setFloatUniform("refract_intensity", this.intensity = neoIntensity);\n'
        '            shader.setFloatUniform("refract_index", this.index = neoIndex);\n'
        '            shader.setFloatUniform("foreground_color_premultiplied", r, g, b, a);\n'
        '            com.neogram.messenger.NeogramGlassEngine.applyShaderUniforms(shader);',
        required=True,
        label="LiquidGlassEffect optical uniforms & scaling",
    )

    # Also ensure plainShader receives default Neogram uniforms on construction so first draw never misses uniforms
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/LiquidGlassEffect.java",
        '        shader = plainShader = new RuntimeShader(shaderCode);\n'
        '        node.setRenderEffect(effect = RenderEffect.createRuntimeShaderEffect(shader, "img"));',
        '        shader = plainShader = new RuntimeShader(shaderCode);\n'
        '        com.neogram.messenger.NeogramGlassEngine.applyShaderUniforms(shader);\n'
        '        node.setRenderEffect(effect = RenderEffect.createRuntimeShaderEffect(shader, "img"));',
        required=True,
        label="LiquidGlassEffect initial shader uniforms",
    )

    # 12. ChatMessageCell.java — Deleted Message Badge + Liquid Glass Message Bubbles
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java",
        "        return LocaleController.getInstance().getFormatterDay().format((long) (message.messageOwner.date) * 1000);\n"
        "    }\n"
        "\n"
        "    void measureTime(MessageObject messageObject) {",
        "        CharSequence neoBaseTime = LocaleController.getInstance().getFormatterDay().format((long) (message.messageOwner.date) * 1000);\n"
        "        if (current != null && com.neogram.messenger.NeogramHistoryDB.isDeleted(current.currentAccount, current.getDialogId(), current.getId())) {\n"
        "            return new SpannableStringBuilder(com.neogram.messenger.NeogramConfig.getDeletedBadgeLabel()).append(\" \").append(neoBaseTime);\n"
        "        }\n"
        "        if (current != null && com.neogram.messenger.NeogramHistoryDB.isViewOnceOpened(current.currentAccount, current.getDialogId(), current.getId())) {\n"
        "            return new SpannableStringBuilder(\"👁 відкрито \").append(neoBaseTime);\n"
        "        }\n"
        "        return neoBaseTime;\n"
        "    }\n"
        "\n"
        "    void measureTime(MessageObject messageObject) {",
        required=True,
        label="ChatMessageCell Deleted Badge in timestamp",
    )

    # Liquid Glass Message Bubbles (translucent alpha + specular rim highlight)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java",
        "                currentSelectedBackgroundAlpha = 0;\n"
        "                currentBackgroundDrawable.setAlpha((int) (255 * alphaInternal));\n"
        "                currentBackgroundDrawable.drawCached(canvas, backgroundCacheParams, widePosts);",
        "                currentSelectedBackgroundAlpha = 0;\n"
        "                currentBackgroundDrawable.setAlpha(com.neogram.messenger.NeogramGlassEngine.tuneBubbleAlpha((int) (255 * alphaInternal)));\n"
        "                currentBackgroundDrawable.drawCached(canvas, backgroundCacheParams, widePosts);\n"
        "                if (com.neogram.messenger.NeogramConfig.getGlassBubbles()) {\n"
        "                    android.graphics.Rect nb = currentBackgroundDrawable.getBounds();\n"
        "                    com.neogram.messenger.NeogramGlassEngine.drawBubbleGlassRim(canvas, nb.left, nb.top, nb.right, nb.bottom, dp(SharedConfig.bubbleRadius), alphaInternal);\n"
        "                }",
        required=True,
        label="ChatMessageCell Liquid Glass bubbles & rim",
    )

    # 13. LaunchActivity.java — Boot Neogram defaults, 120Hz OnePlus 12 LTPO lock, Vault cache & Gyro light
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java",
        "        instance = this;\n"
        "        ApplicationLoader.postInitApplication();",
        "        instance = this;\n"
        "        ApplicationLoader.postInitApplication();\n"
        "        com.neogram.messenger.NeogramGlassEngine.applyFirstBootDefaults(false);\n"
        "        com.neogram.messenger.NeogramGlassEngine.ensureDirectPushConnection();\n"
        "        com.neogram.messenger.NeogramGlassEngine.applyOnePlus120Hz(this);\n"
        "        com.neogram.messenger.NeogramHistoryDB.warmCache();",
        required=True,
        label="LaunchActivity Neogram bootstrap & 120Hz",
    )

    patch_regex(
        "TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java",
        r"(protected void onResume\(\)\s*\{\s*\n\s*super\.onResume\(\);)",
        r"\1\n        com.neogram.messenger.NeogramGlassEngine.applyOnePlus120Hz(this);\n        com.neogram.messenger.NeogramGyroLight.start(this);",
        required=False,
        label="LaunchActivity onResume 120Hz + GyroLight",
    )

    patch_regex(
        "TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java",
        r"(protected void onPause\(\)\s*\{\s*\n\s*super\.onPause\(\);)",
        r"\1\n        com.neogram.messenger.NeogramGyroLight.stop();",
        required=False,
        label="LaunchActivity onPause GyroLight stop",
    )

    # 14. SettingsActivity.java — Open NeogramStudioActivity directly from Settings!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java",
        "            case -1:\n"
        "                presentSettingFragment(new MainPreferencesActivity());\n"
        "                break;",
        "            case -1:\n"
        "                presentSettingFragment(new com.neogram.messenger.ui.NeogramStudioActivity());\n"
        "                break;",
        required=True,
        label="SettingsActivity -> NeogramStudioActivity",
    )

    # Also add Neogram Studio top entry in MainPreferencesActivity.kt in case anything navigates there directly
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/MainPreferencesActivity.kt",
        '        items.add(UItem.asHeader(getString(R.string.Categories)))',
        '        items.add(UItem.asHeader("Neogram Studio"))\n'
        '        items.add(uButton(999, "Відкрити Neogram Studio", R.drawable.msg_theme, value = "Liquid Glass & Ghost", searchable = false))\n'
        '        items.add(UItem.asHeader(getString(R.string.Categories)))',
        required=False,
        label="MainPreferencesActivity Neogram Studio shortcut",
    )
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/MainPreferencesActivity.kt",
        "        if (item.id <= 0 || item.id > PreferenceItem.entries.size) return",
        "        if (item.id == 999) { presentFragment(com.neogram.messenger.ui.NeogramStudioActivity()); return }\n"
        "        if (item.id <= 0 || item.id > PreferenceItem.entries.size) return",
        required=False,
        label="MainPreferencesActivity Neogram Studio click handler",
    )

    # =========================================================================
    # V2: SMOKED CRYSTAL MINIMAL UI, STUDIO BACKDROP & 120HZ SPRING MOTION
    # =========================================================================

    # 15. RecyclerListView.java — Smoked Crystal Floating Glass Pills + 120Hz Tactile Press Spring
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java",
        "    private void drawSectionBackgroundRect(Canvas canvas, RectF rect, float topRadius, float bottomRadius, float alpha) {\n"
        "        drawSectionBackground.run(canvas, rect, topRadius, bottomRadius, alpha);\n"
        "    }",
        "    private void drawSectionBackgroundRect(Canvas canvas, RectF rect, float topRadius, float bottomRadius, float alpha) {\n"
        "        if (com.neogram.messenger.NeogramCrystalRenderer.drawCrystalSection(canvas, rect, topRadius, bottomRadius, alpha)) {\n"
        "            return;\n"
        "        }\n"
        "        drawSectionBackground.run(canvas, rect, topRadius, bottomRadius, alpha);\n"
        "    }",
        required=True,
        label="RecyclerListView Smoked Crystal section pills",
    )

    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java",
        "        drawSectionBackground.run(\n"
        "                canvas,\n"
        "                AndroidUtilities.rectTmp,\n"
        "                getSegmentedSectionTopRadius(child, AndroidUtilities.rectTmp),\n"
        "                getSegmentedSectionBottomRadius(child, AndroidUtilities.rectTmp),\n"
        "                child.getAlpha()\n"
        "        );",
        "        float neoTopR = getSegmentedSectionTopRadius(child, AndroidUtilities.rectTmp);\n"
        "        float neoBotR = getSegmentedSectionBottomRadius(child, AndroidUtilities.rectTmp);\n"
        "        if (!com.neogram.messenger.NeogramCrystalRenderer.drawCrystalSection(canvas, AndroidUtilities.rectTmp, neoTopR, neoBotR, child.getAlpha())) {\n"
        "            drawSectionBackground.run(canvas, AndroidUtilities.rectTmp, neoTopR, neoBotR, child.getAlpha());\n"
        "        }",
        required=True,
        label="RecyclerListView Smoked Crystal segmented pills",
    )

    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java",
        "    @Override\n"
        "    public boolean onTouchEvent(MotionEvent e) {\n"
        "        if (fastScroll != null && fastScroll.pressed) {",
        "    @Override\n"
        "    public boolean onTouchEvent(MotionEvent e) {\n"
        "        com.neogram.messenger.NeogramMotionEngine.onRecyclerTouch(this, e);\n"
        "        if (fastScroll != null && fastScroll.pressed) {",
        required=True,
        label="RecyclerListView 120Hz liquid touch spring",
    )

    # 16. BasePreferencesActivity.kt — Smoked Silver Studio Backdrop + 120Hz Cascade Reveal
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/BasePreferencesActivity.kt",
        "        val contentView = HeaderContentView(context)\n"
        "        contentView.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray))",
        "        val contentView = HeaderContentView(context)\n"
        "        if (!com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(contentView)) {\n"
        "            contentView.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray))\n"
        "        }",
        required=True,
        label="BasePreferencesActivity Smoked Silver Studio Backdrop",
    )

    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/BasePreferencesActivity.kt",
        "        override fun updateColors() {\n"
        "            setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray))\n"
        "        }",
        "        override fun updateColors() {\n"
        "            if (!com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(this)) {\n"
        "                setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray))\n"
        "            }\n"
        "        }",
        required=True,
        label="BasePreferencesActivity HeaderContentView backdrop updateColors",
    )

    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/BasePreferencesActivity.kt",
        "        fragmentView = contentView\n"
        "        return fragmentView",
        "        com.neogram.messenger.NeogramMotionEngine.runCascadeEntrance(listView)\n"
        "        fragmentView = contentView\n"
        "        return fragmentView",
        required=True,
        label="BasePreferencesActivity 120Hz cascade entrance",
    )

    # 17. SettingsActivity.java — Airy Pearl Studio Backdrop (never pitch black!) + 120Hz Cascade Reveal
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java",
        "        ViewCompat.setOnApplyWindowInsetsListener(contentView, this::onApplyWindowInsets);\n"
        "        return fragmentView = contentView;",
        "        com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(contentView);\n"
        "        if (listView != null && com.neogram.messenger.NeogramConfig.isStudioBackdropEnabled()) {\n"
        "            listView.setBackgroundColor(0);\n"
        "        }\n"
        "        com.neogram.messenger.NeogramMotionEngine.runCascadeEntrance(listView);\n"
        "        ViewCompat.setOnApplyWindowInsetsListener(contentView, this::onApplyWindowInsets);\n"
        "        return fragmentView = contentView;",
        required=True,
        label="SettingsActivity Pearl Studio Backdrop & 120Hz cascade",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java",
        "        listView.invalidate();\n"
        "    }\n",
        "        if (contentView != null) {\n"
        "            com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(contentView);\n"
        "        }\n"
        "        if (listView != null && com.neogram.messenger.NeogramConfig.isStudioBackdropEnabled()) {\n"
        "            listView.setBackgroundColor(0);\n"
        "        }\n"
        "        listView.invalidate();\n"
        "    }\n",
        required=False,
        label="SettingsActivity updateColors preserve Pearl Studio Backdrop",
    )

    # 18. DialogsActivity.java — Smoked Silver Studio Backdrop on main chat list
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "        ContentView contentView = new ContentView(context);\n"
        "        fragmentView = contentView;",
        "        ContentView contentView = new ContentView(context);\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(contentView);\n"
        "        fragmentView = contentView;",
        required=True,
        label="DialogsActivity Smoked Silver Studio Backdrop",
    )

    # 19. ActionBarLayout.java — Hyper-Fluid 120Hz Spring Transition Physics (340f / 0.87 instead of stiff 900f / 1.0)
    patch_regex(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java",
        r"springForce\.setStiffness\(SPRING_STIFFNESS\);\s*\n\s*springForce\.setDampingRatio\(1f\);",
        "springForce.setStiffness(com.neogram.messenger.NeogramMotionEngine.getTransitionStiffness());\n"
        "            springForce.setDampingRatio(com.neogram.messenger.NeogramMotionEngine.getTransitionDamping());",
        count=0,
        required=True,
        label="ActionBarLayout 120Hz silky spring physics",
    )

    # 20. WindowTransitionAnimationHelper.java — 120Hz Speed Scaling + 3D Depth Parallax
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/utils/ui/WindowTransitionAnimationHelper.java",
        "        return Math.max(1f, DURATION * scale);",
        "        return Math.max(1f, com.neogram.messenger.NeogramMotionEngine.scaleDuration(DURATION) * scale);",
        required=True,
        label="WindowTransitionAnimationHelper duration tuning",
    )
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/utils/ui/WindowTransitionAnimationHelper.java",
        "        if (entering != null) {\n"
        "            entering.setTranslationX(open ? distance - slide : slide - distance);\n"
        "            entering.setAlpha(open ? fade(clamped, ENTER_FADE_IN_OFFSET, ENTER_FADE_IN_DURATION) : 1f);\n"
        "        }\n"
        "        if (exiting != null) {\n"
        "            exiting.setTranslationX(open ? -slide : slide);\n"
        "            exiting.setAlpha(open ? 1f : 1f - fade(clamped, EXIT_FADE_OUT_OFFSET, EXIT_FADE_OUT_DURATION));\n"
        "        }",
        "        if (entering != null) {\n"
        "            entering.setTranslationX(open ? distance - slide : slide - distance);\n"
        "            entering.setAlpha(open ? fade(clamped, ENTER_FADE_IN_OFFSET, ENTER_FADE_IN_DURATION) : 1f);\n"
        "            com.neogram.messenger.NeogramMotionEngine.applyEnteringGlide(entering, open ? clamped : 1f - clamped);\n"
        "        }\n"
        "        if (exiting != null) {\n"
        "            exiting.setTranslationX(open ? -slide : slide);\n"
        "            exiting.setAlpha(open ? 1f : 1f - fade(clamped, EXIT_FADE_OUT_OFFSET, EXIT_FADE_OUT_DURATION));\n"
        "            com.neogram.messenger.NeogramMotionEngine.applyDepthScale(exiting, open ? 1f - clamped : clamped);\n"
        "        }",
        required=True,
        label="WindowTransitionAnimationHelper 3D depth parallax",
    )

    # 21. AlertDialog.java — Razor-Sharp Smoked Crystal Glass Dialogs + 120Hz Spring Pop-in
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/AlertDialog.java",
        "        if (progressStyle != ALERT_TYPE_SPINNER || blurredBackground) {\n"
        "            shadowDrawable = context.getResources().getDrawable(R.drawable.popup_fixed_alert4).mutate();\n"
        "            blurOpacity = progressStyle == ALERT_TYPE_SPINNER ? 0.55f : (isDark ? 0.80f : 0.985f);\n"
        "            shadowDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor, PorterDuff.Mode.MULTIPLY));\n"
        "            shadowDrawable.getPadding(backgroundPaddings);\n"
        "        }",
        "        if (progressStyle != ALERT_TYPE_SPINNER || blurredBackground) {\n"
        "            shadowDrawable = context.getResources().getDrawable(R.drawable.popup_fixed_alert4).mutate();\n"
        "            blurOpacity = progressStyle == ALERT_TYPE_SPINNER ? 0.55f : (isDark ? 0.80f : 0.985f);\n"
        "            shadowDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor, PorterDuff.Mode.MULTIPLY));\n"
        "            shadowDrawable.getPadding(backgroundPaddings);\n"
        "            if (isDark && progressStyle == ALERT_TYPE_MESSAGE && com.neogram.messenger.NeogramConfig.getCrystalGlassPills()) {\n"
        "                shadowDrawable = com.neogram.messenger.NeogramCrystalRenderer.createCrystalDialogDrawable();\n"
        "            }\n"
        "        }",
        required=True,
        label="AlertDialog razor-sharp Smoked Crystal background",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/AlertDialog.java",
        "        shownAt = System.currentTimeMillis();\n"
        "        SensitiveRequestConfirmation.onDialogShown(this);",
        "        shownAt = System.currentTimeMillis();\n"
        "        if (getWindow() != null) {\n"
        "            com.neogram.messenger.NeogramMotionEngine.animateDialogPopIn(getWindow().getDecorView());\n"
        "        }\n"
        "        SensitiveRequestConfirmation.onDialogShown(this);",
        required=True,
        label="AlertDialog 120Hz spring pop-in",
    )

    # 22. BottomNavigationBar.kt & ExteraConfig.kt — Default to compact FLOATING Liquid Glass bottom pill dock!
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/config/BottomNavigationBar.kt",
        "private var mode = SHOW",
        "private var mode = FLOATING",
        required=True,
        label="BottomNavigationBar default mode = FLOATING",
    )
    patch_once(
        "TMessagesProj/src/main/java/com/exteragram/messenger/ExteraConfig.kt",
        'setMode(preferences.getInt("bottomNavigationBarMode", SHOW))',
        'setMode(preferences.getInt("bottomNavigationBarMode", com.exteragram.messenger.config.FLOATING))',
        required=False,
        label="ExteraConfig bottomNavigationBarMode default FLOATING",
    )

    # 23. FilterTabsView.java — Fuller 44dp squircle folder bar + sleek borderless active pill (matches bottom dock!)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FilterTabsView.java",
        "            final int y = height / 2 - dp(14);\n"
        "            selectorDrawable.setBounds((int) (indicatorX - dp(TAB_INTERNAL_PADDING) - add), y, (int) (indicatorX + indicatorWidth + dp(TAB_INTERNAL_PADDING) + add), y + dp(28));\n"
        "            selectorDrawable.setAlpha(31);\n"
        "            selectorDrawable.draw(canvas);",
        "            final int y = height / 2 - dp(16);\n"
        "            selectorDrawable.setBounds((int) (indicatorX - dp(TAB_INTERNAL_PADDING) - add), y, (int) (indicatorX + indicatorWidth + dp(TAB_INTERNAL_PADDING) + add), y + dp(32));\n"
        "            if (!com.neogram.messenger.NeogramCrystalRenderer.drawFolderSelectorGlass(canvas, selectorDrawable.getBounds(), listView.getAlpha())) {\n"
        "                selectorDrawable.setAlpha(31);\n"
        "                selectorDrawable.draw(canvas);\n"
        "            }",
        required=True,
        label="FilterTabsView fuller 32dp borderless Liquid Glass selector",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FilterTabsView.java",
        "        clipPath.addRoundRect(dp(9), dp(9), w - dp(9), h - dp(9),\n"
        "            dp(16), dp(16), Path.Direction.CW);",
        "        clipPath.addRoundRect(dp(6), dp(6), w - dp(6), h - dp(6),\n"
        "            dp(14), dp(14), Path.Direction.CW);",
        required=True,
        label="FilterTabsView wider rectangular-squircle clipPath",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FilterTabsView.java",
        "    @Override\n"
        "    protected void dispatchDraw(@NonNull Canvas canvas) {\n"
        "        canvas.save();\n"
        "        canvas.clipPath(clipPath);\n"
        "        super.dispatchDraw(canvas);\n"
        "        canvas.restore();\n"
        "    }",
        "    @Override\n"
        "    protected void dispatchDraw(@NonNull Canvas canvas) {\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.drawFolderTrackGlass(canvas, getMeasuredWidth(), getMeasuredHeight(), listView != null ? listView.getAlpha() : 1f);\n"
        "        canvas.save();\n"
        "        canvas.clipPath(clipPath);\n"
        "        super.dispatchDraw(canvas);\n"
        "        canvas.restore();\n"
        "    }",
        required=True,
        label="FilterTabsView outer transparent Liquid Glass capsule",
    )

    # 24. ContactsActivity.java — Airy Pearl Studio Backdrop (fixes pitch-black Contacts!) + transparent listView
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ContactsActivity.java",
        "        ThemeBind.backgroundColor(contentView, Theme.key_windowBackgroundGray, getResourceProvider());",
        "        if (!com.neogram.messenger.NeogramCrystalRenderer.applyBackdropIfEnabled(contentView)) {\n"
        "            ThemeBind.backgroundColor(contentView, Theme.key_windowBackgroundGray, getResourceProvider());\n"
        "        }",
        required=True,
        label="ContactsActivity Pearl Studio Backdrop",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ContactsActivity.java",
        "        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));",
        "        if (com.neogram.messenger.NeogramConfig.isStudioBackdropEnabled()) {\n"
        "            listView.setBackgroundColor(0);\n"
        "        }\n"
        "        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));",
        required=True,
        label="ContactsActivity transparent listView over Pearl Backdrop",
    )

    # 25. EditTextBoldCursor.java — Native 120Hz Liquid Glass Typing, Ghost-Glyph Deletion & Mercury Cursor!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/EditTextBoldCursor.java",
        "    @Override\n"
        "    protected void onDraw(Canvas canvas) {\n"
        "        drawHint(canvas);",
        "    @Override\n"
        "    protected void onDraw(Canvas canvas) {\n"
        "        com.neogram.messenger.NeogramLiquidTextEngine.beforeDraw(this);\n"
        "        drawHint(canvas);",
        required=True,
        label="EditTextBoldCursor 120Hz Liquid Text beforeDraw",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/EditTextBoldCursor.java",
        "        /*if (errorLayout != null) {\n"
        "            canvas.save();\n"
        "            canvas.translate(getScrollX(), lineY + AndroidUtilities.dp(3));\n"
        "            errorLayout.draw(canvas);\n"
        "            canvas.restore();\n"
        "        }*/\n"
        "    }",
        "        /*if (errorLayout != null) {\n"
        "            canvas.save();\n"
        "            canvas.translate(getScrollX(), lineY + AndroidUtilities.dp(3));\n"
        "            errorLayout.draw(canvas);\n"
        "            canvas.restore();\n"
        "        }*/\n"
        "        com.neogram.messenger.NeogramLiquidTextEngine.afterDraw(this, canvas);\n"
        "    }",
        required=True,
        label="EditTextBoldCursor 120Hz Liquid Text afterDraw",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/EditTextBoldCursor.java",
        "    protected void drawCursor(Canvas canvas, GradientDrawable drawable) {\n"
        "        drawable.draw(canvas);\n"
        "    }",
        "    protected void drawCursor(Canvas canvas, GradientDrawable drawable) {\n"
        "        if (com.neogram.messenger.NeogramLiquidTextEngine.drawLiquidCursor(this, canvas, drawable)) {\n"
        "            return;\n"
        "        }\n"
        "        drawable.draw(canvas);\n"
        "    }",
        required=True,
        label="EditTextBoldCursor 120Hz Pixel-Exact Spring Liquid Mercury Cursor",
    )

    # 26. MainTabsLayout.java — Allow smooth finger swipe from ANY tab on the floating bottom dock (not just the active tab!)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/MainTabsLayout.java",
        "                } else if (touchStartView instanceof GlassTabView glassTabView\n"
        "                        && glassTabView.isTabSelected()\n"
        "                        && ev.getEventTime() - touchStartTime < ViewConfiguration.getLongPressTimeout()) {\n"
        "                    final float dx = ev.getX() - touchStartX;\n"
        "                    final float dy = ev.getY() - touchStartY;\n"
        "                    final float tabsSwipeDistance = Math.max(dp(24), AndroidUtilities.getPixelsInCM(0.3f, true));",
        "                } else if (touchStartView instanceof GlassTabView\n"
        "                        && ev.getEventTime() - touchStartTime < ViewConfiguration.getLongPressTimeout()) {\n"
        "                    final float dx = ev.getX() - touchStartX;\n"
        "                    final float dy = ev.getY() - touchStartY;\n"
        "                    final float tabsSwipeDistance = dp(12);",
        required=True,
        label="MainTabsLayout swipe from ANY bottom tab smoothly",
    )

    # 27. DialogsActivity.java — Full-screen backdrop behind Stories & ActionBar when custom gradient/photo is chosen
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "        dialogStoriesCell.setActionBar(actionBar);",
        "        dialogStoriesCell.setActionBar(actionBar);\n"
        "        if (com.neogram.messenger.NeogramConfig.isStudioBackdropEnabled()) {\n"
        "            dialogStoriesCell.setBackgroundColor(0);\n"
        "            if (actionBar != null) actionBar.setBackgroundColor(0);\n"
        "        }",
        required=False,
        label="DialogsActivity transparent Stories & ActionBar over custom backdrop",
    )

    # 28. DialogsActivity.java — Wrap top-right 3-dots, Search (лупа), and Passcode buttons in Liquid Glass circles!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "            optionsItem = menu.addItem(4, R.drawable.ic_ab_other);\n"
        "            optionsItem.setContentDescription(LocaleController.getString(R.string.AccDescrMoreOptions));",
        "            optionsItem = menu.addItem(4, R.drawable.ic_ab_other);\n"
        "            optionsItem.setContentDescription(LocaleController.getString(R.string.AccDescrMoreOptions));\n"
        "            com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(optionsItem);",
        required=True,
        label="DialogsActivity Liquid Glass circle on 3-dots menu button",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "        searchItem = menu.addItem(0, R.drawable.outline_header_search).setIsSearchField(true, false);",
        "        searchItem = menu.addItem(0, R.drawable.outline_header_search).setIsSearchField(true, false);\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(searchItem);",
        required=True,
        label="DialogsActivity Liquid Glass circle on Search button",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "            passcodeItem = menu.addItem(1, R.drawable.outline_header_lock_24);\n"
        "            passcodeItem.setContentDescription(getString(R.string.AccDescrPasscodeLock));",
        "            passcodeItem = menu.addItem(1, R.drawable.outline_header_lock_24);\n"
        "            passcodeItem.setContentDescription(getString(R.string.AccDescrPasscodeLock));\n"
        "            com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(passcodeItem);",
        required=False,
        label="DialogsActivity Liquid Glass circle on Passcode button",
    )

    # 29. FragmentSearchField.java — Keep main screen Search bar ('Пошук чатів' + лупа) ALWAYS in Liquid Glass!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FragmentSearchField.java",
        "    public void setBlurredBackgroundVisibility(float visibility) {\n"
        "        final int alpha = (int) (255 * visibility);",
        "    public void setBlurredBackgroundVisibility(float visibility) {\n"
        "        final float neogramVis = com.neogram.messenger.NeogramConfig.getLiquidGlassEverywhere() ? 1f : visibility;\n"
        "        final int alpha = (int) (255 * neogramVis);",
        required=True,
        label="FragmentSearchField persistent Liquid Glass search bar",
    )

    # 30. ContactsActivity.java — Wrap Search (лупа), Sort, and 3-dots buttons in Liquid Glass circles!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ContactsActivity.java",
        "        searchItem = menu.addItem(search_button, R.drawable.outline_header_search);\n"
        "        searchItem.setContentDescription(getString(R.string.SearchContacts));",
        "        searchItem = menu.addItem(search_button, R.drawable.outline_header_search);\n"
        "        searchItem.setContentDescription(getString(R.string.SearchContacts));\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(searchItem);",
        required=True,
        label="ContactsActivity Liquid Glass circle on Search button",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ContactsActivity.java",
        "            sortItem = menu.addItem(sort_button, sortByName ? R.drawable.msg_contacts_time : R.drawable.msg_contacts_name);\n"
        "            sortItem.setContentDescription(getString(R.string.AccDescrContactSorting));\n\n"
        "            otherItem = menu.addItem(-1, R.drawable.ic_ab_other);\n"
        "            otherItem.setContentDescription(getString(R.string.AccDescrMoreOptions));",
        "            sortItem = menu.addItem(sort_button, sortByName ? R.drawable.msg_contacts_time : R.drawable.msg_contacts_name);\n"
        "            sortItem.setContentDescription(getString(R.string.AccDescrContactSorting));\n"
        "            com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(sortItem);\n\n"
        "            otherItem = menu.addItem(-1, R.drawable.ic_ab_other);\n"
        "            otherItem.setContentDescription(getString(R.string.AccDescrMoreOptions));\n"
        "            com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(otherItem);",
        required=True,
        label="ContactsActivity Liquid Glass circles on Sort & 3-dots buttons",
    )

    # 31. SettingsActivity.java — Wrap Search (лупа) & 3-dots buttons in Liquid Glass circles!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java",
        "        otherItem = menu.addItem(1, R.drawable.ic_ab_other);\n"
        "        otherItem.setContentDescription(getString(R.string.AccDescrMoreOptions));",
        "        otherItem = menu.addItem(1, R.drawable.ic_ab_other);\n"
        "        otherItem.setContentDescription(getString(R.string.AccDescrMoreOptions));\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(searchItem);\n"
        "        com.neogram.messenger.NeogramCrystalRenderer.applyGlassCircleButton(otherItem);",
        required=True,
        label="SettingsActivity Liquid Glass circles on Search & 3-dots buttons",
    )

    # 32. AndroidUtilities.java & Theme.java — Global Neogram Bold Geometric Ukrainian Font (Exo 2 SemiBold/Bold)!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java",
        "    public static Typeface bold() {\n"
        "        if (mediumTypeface == null) {",
        "    public static Typeface bold() {\n"
        "        if (com.neogram.messenger.NeogramConfig.getCustomGeometricFont()) {\n"
        "            Typeface neoBold = com.neogram.messenger.NeogramFontEngine.getTypeface(TYPEFACE_ROBOTO_MEDIUM);\n"
        "            if (neoBold != null) return neoBold;\n"
        "        }\n"
        "        if (mediumTypeface == null) {",
        required=True,
        label="AndroidUtilities bold() global Exo 2 Ukrainian geometric font",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java",
        "    public static Typeface getTypeface(String assetPath) {\n"
        "        return typefaceCache.computeIfAbsent(assetPath, path -> {",
        "    public static Typeface getTypeface(String assetPath) {\n"
        "        if (com.neogram.messenger.NeogramConfig.getCustomGeometricFont()) {\n"
        "            Typeface neoFont = com.neogram.messenger.NeogramFontEngine.getTypeface(assetPath);\n"
        "            if (neoFont != null) return neoFont;\n"
        "        }\n"
        "        return typefaceCache.computeIfAbsent(assetPath, path -> {",
        required=True,
        label="AndroidUtilities getTypeface() global Exo 2 Ukrainian geometric font",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/Theme.java",
        "                dialogs_messagePaint[a] = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);",
        "                dialogs_messagePaint[a] = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);\n"
        "                dialogs_messagePaint[a].setTypeface(AndroidUtilities.regular());",
        required=True,
        label="Theme dialogs_messagePaint Exo 2 font",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/Theme.java",
        "                chat_msgTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);",
        "                chat_msgTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);\n"
        "                chat_msgTextPaint.setTypeface(AndroidUtilities.regular());",
        required=True,
        label="Theme chat_msgTextPaint Exo 2 font",
    )

    # 33. DialogsActivity.java & FragmentSearchField.java — Fuller, wider, rectangular-squircle Top Search & Folder Liquid Glass bars!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "    public static final int FILTER_TABS_HEIGHT = 36;",
        "    public static final int FILTER_TABS_HEIGHT = 44;",
        required=True,
        label="DialogsActivity taller FILTER_TABS_HEIGHT = 44dp",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "            filterTabsViewBackground.setRadius(dp(18));\n"
        "            filterTabsViewBackground.setPadding(dp(6.666f));\n"
        "            filterTabsView.setPadding(0, dp(7), 0, dp(7));\n"
        "            filterTabsView.setBlurredBackground(filterTabsViewBackground);\n"
        "            contentView.addView(filterTabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 36 + 7 + 7, Gravity.TOP, 4, 0, 4, 0));",
        "            filterTabsViewBackground.setRadius(dp(15));\n"
        "            filterTabsViewBackground.setPadding(dp(4.5f));\n"
        "            filterTabsView.setPadding(0, dp(6), 0, dp(6));\n"
        "            filterTabsView.setBlurredBackground(filterTabsViewBackground);\n"
        "            contentView.addView(filterTabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44 + 6 + 6, Gravity.TOP, 2, 0, 2, 0));",
        required=True,
        label="DialogsActivity fuller rectangular-squircle top folder glass bar",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java",
        "            contentView.addView(fragmentSearchField, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP, 7, -2, 7, 0));",
        "            contentView.addView(fragmentSearchField, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 52, Gravity.TOP, 4, -2, 4, 0));",
        required=True,
        label="DialogsActivity fuller wider top search bar",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FragmentSearchField.java",
        "    public void setupBlurredBackground(BlurredBackgroundDrawable drawable) {\n"
        "        drawable.setRadius(dp(20));\n"
        "        drawable.setPadding(dp(4));\n"
        "        blurredBackgroundDrawable = drawable;\n"
        "    }",
        "    public void setupBlurredBackground(BlurredBackgroundDrawable drawable) {\n"
        "        drawable.setRadius(dp(15));\n"
        "        drawable.setPadding(dp(3));\n"
        "        blurredBackgroundDrawable = drawable;\n"
        "    }",
        required=True,
        label="FragmentSearchField rectangular-squircle Liquid Glass radius",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/FragmentSearchField.java",
        "        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);",
        "        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15.5f);\n"
        "        editText.setTypeface(AndroidUtilities.regular());",
        required=True,
        label="FragmentSearchField Exo 2 geometric font",
    )

    # 34. MessagesController.java — Mark YOUR own manual deletions allowed + preserve remote deletions live on screen with 🗑 badge!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "        ArrayList<Integer> toSend = null;\n"
        "        long channelId;\n"
        "        if (taskId == 0) {",
        "        if (taskId == 0 && mode == 0 && messages != null && !messages.isEmpty()) {\n"
        "            com.neogram.messenger.NeogramHistoryDB.allowUserDelete(currentAccount, dialogId, messages);\n"
        "        }\n"
        "        ArrayList<Integer> toSend = null;\n"
        "        long channelId;\n"
        "        if (taskId == 0) {",
        required=True,
        label="MessagesController allow YOUR own manual deletions (including 🗑 messages)",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "                    getNotificationCenter().postNotificationName(NotificationCenter.messagesDeleted, arrayList, -dialogId, false);",
        "                    if (com.neogram.messenger.NeogramConfig.getAntiDeleteEnabled() && (dialogId >= 0 || com.neogram.messenger.NeogramConfig.getAntiDeleteChannels())) {\n"
        "                        com.neogram.messenger.NeogramHistoryDB.markDeletedBatch(currentAccount, dialogId, arrayList);\n"
        "                        com.neogram.messenger.NeogramHistoryDB.notifyDeletedUiRefresh(currentAccount);\n"
        "                    } else {\n"
        "                        getNotificationCenter().postNotificationName(NotificationCenter.messagesDeleted, arrayList, -dialogId, false);\n"
        "                    }",
        required=True,
        label="MessagesController keep remote deleted messages live in chat + show 🗑 badge immediately",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "                getNotificationCenter().postNotificationName(NotificationCenter.messagesDeleted, ids, channelId, false);",
        "                if (com.neogram.messenger.NeogramConfig.getAntiDeleteEnabled() && (channelId == 0 || com.neogram.messenger.NeogramConfig.getAntiDeleteChannels())) {\n"
        "                    com.neogram.messenger.NeogramHistoryDB.markDeletedBatch(currentAccount, channelId != 0 ? -channelId : dialogId, ids);\n"
        "                    com.neogram.messenger.NeogramHistoryDB.notifyDeletedUiRefresh(currentAccount);\n"
        "                } else {\n"
        "                    getNotificationCenter().postNotificationName(NotificationCenter.messagesDeleted, ids, channelId, false);\n"
        "                }",
        required=True,
        label="MessagesController keep push-deleted messages live + show 🗑 badge",
    )

    # 35. UserConfig.java & MessagesController.java — Local Telegram Premium & Real Telegram NFT Collectible Profile Overlay!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java",
        "    public TLRPC.User getCurrentUser() {\n"
        "        synchronized (sync) {\n"
        "            return currentUser;\n"
        "        }\n"
        "    }",
        "    public TLRPC.User getCurrentUser() {\n"
        "        synchronized (sync) {\n"
        "            if (currentUser != null) {\n"
        "                com.neogram.messenger.NeogramLocalPremium.applyToUser(currentAccount, currentUser);\n"
        "            }\n"
        "            return currentUser;\n"
        "        }\n"
        "    }",
        required=True,
        label="UserConfig.getCurrentUser local Premium & NFT Collectible overlay",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "    public boolean putUser(TLRPC.User user, boolean fromCache, boolean force) {\n"
        "        if (user == null) {\n"
        "            return false;\n"
        "        }",
        "    public boolean putUser(TLRPC.User user, boolean fromCache, boolean force) {\n"
        "        if (user == null) {\n"
        "            return false;\n"
        "        }\n"
        "        com.neogram.messenger.NeogramLocalPremium.applyToUser(currentAccount, user);",
        required=True,
        label="MessagesController.putUser local Premium & NFT Collectible overlay",
    )

    # 36. LiteMode.java — Independent Power Saver toggle (works inside BOTH Легкий & Ідеал profiles!)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/LiteMode.java",
        "        if (!ignorePowerSaving) {\n"
        "            if (powerSaverFollowSystem) {",
        "        if (!ignorePowerSaving) {\n"
        "            if (com.neogram.messenger.NeogramPerformanceEngine.isPowerSaverActive()) {\n"
        "                if (!lastPowerSaverApplied) {\n"
        "                    onPowerSaverApplied(lastPowerSaverApplied = true);\n"
        "                }\n"
        "                return PRESET_POWER_SAVER;\n"
        "            }\n"
        "            if (powerSaverFollowSystem) {",
        required=True,
        label="LiteMode independent Neogram Power Saver hook",
    )

    # 37. AndroidManifest.xml + NotificationsService.java + ApplicationLoader.java — Zero-Delay Android 14–16 remoteMessaging Foreground Push!
    patch_once(
        "TMessagesProj/src/main/AndroidManifest.xml",
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />',
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />\n'
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING" />',
        required=False,
        label="AndroidManifest FOREGROUND_SERVICE_REMOTE_MESSAGING permission",
    )
    patch_once(
        "TMessagesProj/src/main/AndroidManifest.xml",
        '        <service\n'
        '            android:name=".NotificationsService"\n'
        '            android:enabled="true"\n'
        '            android:exported="true"\n'
        '            android:foregroundServiceType="dataSync"\n'
        '        />',
        '        <service\n'
        '            android:name=".NotificationsService"\n'
        '            android:enabled="true"\n'
        '            android:exported="true"\n'
        '            android:foregroundServiceType="remoteMessaging|dataSync"\n'
        '        />',
        required=True,
        label="AndroidManifest NotificationsService remoteMessaging|dataSync",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/NotificationsService.java",
        "    @Override\n"
        "    public void onCreate() {\n"
        "        super.onCreate();\n"
        "        ApplicationLoader.postInitApplication();\n"
        "    }\n\n"
        "    @Override\n"
        "    public int onStartCommand(Intent intent, int flags, int startId) {\n"
        "        return START_STICKY;\n"
        "    }",
        "    @Override\n"
        "    public void onCreate() {\n"
        "        super.onCreate();\n"
        "        ApplicationLoader.postInitApplication();\n"
        "        com.neogram.messenger.NeogramKeepAliveHelper.attachForegroundIfNeeded(this);\n"
        "    }\n\n"
        "    @Override\n"
        "    public int onStartCommand(Intent intent, int flags, int startId) {\n"
        "        com.neogram.messenger.NeogramKeepAliveHelper.attachForegroundIfNeeded(this);\n"
        "        return START_STICKY;\n"
        "    }",
        required=True,
        label="NotificationsService silent remoteMessaging foreground keep-alive",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/ApplicationLoader.java",
        "                applicationContext.startService(new Intent(applicationContext, NotificationsService.class));",
        "                com.neogram.messenger.NeogramKeepAliveHelper.startPushServiceSafe(applicationContext);",
        required=True,
        label="ApplicationLoader safe foreground startPushService",
    )

    # 38. DownscaleScrollableNoiseSuppressor.java — TRUE Hardware Fix for Slow-Scroll Liquid Glass Shimmer!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/DownscaleScrollableNoiseSuppressor.java",
        "        isLiquidGlassEnabled = LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);",
        "        isLiquidGlassEnabled = (com.neogram.messenger.NeogramConfig.getLiquidGlassEverywhere() && !com.neogram.messenger.NeogramPerformanceEngine.isPowerSaverActive()) || LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);",
        required=True,
        label="DownscaleScrollableNoiseSuppressor force k=1 glass mode",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/DownscaleScrollableNoiseSuppressor.java",
        "                    renderNodesForGlass.setScale(4, 4);\n"
        "                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(6f), RenderNodeEffects.getSaturationX3RenderEffect());",
        "                    int neoS = com.neogram.messenger.NeogramPerformanceEngine.isEcoActive() ? 4 : 2;\n"
        "                    renderNodesForGlass.setScale(neoS, neoS);\n"
        "                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(9.5f), RenderNodeEffects.getSaturationX3RenderEffect());",
        required=True,
        label="DownscaleScrollableNoiseSuppressor simple glass 2x2 zero-shimmer",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/DownscaleScrollableNoiseSuppressor.java",
        "                    renderNodesForGlass.setScale(4, 4);\n"
        "                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(6f));",
        "                    int neoS = com.neogram.messenger.NeogramPerformanceEngine.isEcoActive() ? 4 : 2;\n"
        "                    renderNodesForGlass.setScale(neoS, neoS);\n"
        "                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(9.5f));",
        required=True,
        label="DownscaleScrollableNoiseSuppressor full glass 2x2 zero-shimmer",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/DownscaleScrollableNoiseSuppressor.java",
        "                renderNodesForBlur = new DownscaledRenderNode(\"blur\", 0);\n"
        "                renderNodesForBlur.setScale(8, 8);\n"
        "                renderNodesForBlur.setPrimaryEffectBlur(dpf2(40 - 1.66f));",
        "                renderNodesForBlur = new DownscaledRenderNode(\"blur\", 0);\n"
        "                int neoBS = com.neogram.messenger.NeogramPerformanceEngine.isEcoActive() ? 8 : 4;\n"
        "                renderNodesForBlur.setScale(neoBS, neoBS);\n"
        "                renderNodesForBlur.setPrimaryEffectBlur(dpf2(40 - 1.66f));",
        required=True,
        label="DownscaleScrollableNoiseSuppressor blur 4x4 anti-shimmer",
    )

    # 39. ActionBarLayout.java — Wire REAL Flagship 120Hz Spring Physics + 3D Depth-Zoom & GPU Motion Blur into active SPRING transitions!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java",
        "            springForce.setStiffness(preview ? open ? SPRING_STIFFNESS_PREVIEW : SPRING_STIFFNESS_PREVIEW_OUT : SPRING_STIFFNESS);\n"
        "            springForce.setDampingRatio(preview ? 0.6f : 1f);",
        "            springForce.setStiffness(preview ? (open ? SPRING_STIFFNESS_PREVIEW : SPRING_STIFFNESS_PREVIEW_OUT) : com.neogram.messenger.NeogramMotionEngine.getTransitionStiffness());\n"
        "            springForce.setDampingRatio(preview ? 0.6f : com.neogram.messenger.NeogramMotionEngine.getTransitionDamping());",
        required=True,
        label="ActionBarLayout active open/close spring stiffness & damping",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java",
        "                if (openingAnimation) {\n"
        "                    containerView.setTranslationX((1.0f - progress) * widthNoPaddings);\n"
        "                    containerViewBack.setTranslationX(-progress * 0.35f * widthNoPaddings);\n"
        "                    setInnerTranslationX((1.0f - progress) * widthNoPaddings);\n"
        "                    float scale = AndroidUtilities.lerp(SPRING_ROUTE_MIN_SCALE, 1f, progress);\n"
        "                    containerView.setScaleX(scale);\n"
        "                    containerView.setScaleY(scale);\n"
        "                } else {\n"
        "                    containerViewBack.setTranslationX(progress * widthNoPaddings);\n"
        "                    containerView.setTranslationX(-(1f - progress) * 0.35f * widthNoPaddings);\n"
        "                    setInnerTranslationX(progress * widthNoPaddings);\n"
        "                    float scale = AndroidUtilities.lerp(1f, SPRING_ROUTE_MIN_SCALE, progress);\n"
        "                    containerViewBack.setScaleX(scale);\n"
        "                    containerViewBack.setScaleY(scale);\n"
        "                }",
        "                if (openingAnimation) {\n"
        "                    containerView.setTranslationX((1.0f - progress) * widthNoPaddings);\n"
        "                    containerViewBack.setTranslationX(-progress * 0.35f * widthNoPaddings);\n"
        "                    setInnerTranslationX((1.0f - progress) * widthNoPaddings);\n"
        "                    float scale = AndroidUtilities.lerp(SPRING_ROUTE_MIN_SCALE, 1f, progress);\n"
        "                    containerView.setScaleX(scale);\n"
        "                    containerView.setScaleY(scale);\n"
        "                    com.neogram.messenger.NeogramMotionEngine.applyDepthScale(containerViewBack, 1f - progress);\n"
        "                } else {\n"
        "                    containerViewBack.setTranslationX(progress * widthNoPaddings);\n"
        "                    containerView.setTranslationX(-(1f - progress) * 0.35f * widthNoPaddings);\n"
        "                    setInnerTranslationX(progress * widthNoPaddings);\n"
        "                    float scale = AndroidUtilities.lerp(1f, SPRING_ROUTE_MIN_SCALE, progress);\n"
        "                    containerViewBack.setScaleX(scale);\n"
        "                    containerViewBack.setScaleY(scale);\n"
        "                    com.neogram.messenger.NeogramMotionEngine.applyDepthScale(containerView, progress);\n"
        "                }",
        required=True,
        label="ActionBarLayout 3D Depth-Zoom & GPU Motion Blur on active spring transitions",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java",
        "        setAlpha(1.0f);\n"
        "        resetViewProperties(containerView);",
        "        setAlpha(1.0f);\n"
        "        com.neogram.messenger.NeogramMotionEngine.resetDepthScale(containerView);\n"
        "        com.neogram.messenger.NeogramMotionEngine.resetDepthScale(containerViewBack);\n"
        "        resetViewProperties(containerView);",
        required=True,
        label="ActionBarLayout resetDepthScale on animation end",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java",
        "        containerViewBack.setScaleX(1f);\n"
        "        containerViewBack.setScaleY(1f);\n"
        "        containerViewBack.setTranslationY(0f);",
        "        com.neogram.messenger.NeogramMotionEngine.resetDepthScale(containerView);\n"
        "        com.neogram.messenger.NeogramMotionEngine.resetDepthScale(containerViewBack);\n"
        "        containerViewBack.setScaleX(1f);\n"
        "        containerViewBack.setScaleY(1f);\n"
        "        containerViewBack.setTranslationY(0f);",
        required=True,
        label="ActionBarLayout resetDepthScale on slide end",
    )

    # 40. StarGiftPreviewSheet.java & StarGiftSheet.java — Official Telegram NFT Marketplace 1-Tap Local Equip & Model/Backdrop/Pattern Customizer!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Stars/StarGiftPreviewSheet.java",
        "        ScaleStateListAnimator.apply(headerPlay);\n"
        "        headerView.addView(headerPlay, LayoutHelper.createFrame(32, 32, Gravity.TOP | Gravity.RIGHT, 0, 14, 12, 0));",
        "        ScaleStateListAnimator.apply(headerPlay);\n"
        "        headerView.addView(headerPlay, LayoutHelper.createFrame(32, 32, Gravity.TOP | Gravity.RIGHT, 0, 14, 12, 0));\n"
        "        TextView neoEquipBtn = new TextView(context);\n"
        "        neoEquipBtn.setText(\"✦ На профіль\");\n"
        "        neoEquipBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);\n"
        "        neoEquipBtn.setTypeface(AndroidUtilities.bold());\n"
        "        neoEquipBtn.setTextColor(Color.WHITE);\n"
        "        neoEquipBtn.setGravity(Gravity.CENTER);\n"
        "        neoEquipBtn.setPadding(dp(12), 0, dp(12), 0);\n"
        "        neoEquipBtn.setBackground(Theme.createRoundRectDrawable(dp(16), 0x52000000));\n"
        "        neoEquipBtn.setOnClickListener(v -> {\n"
        "            TL_stars.starGiftAttributeModel neoM = selectedAttributes != null ? selectedAttributes.model : topView.getUpgradeImageViewAttribute();\n"
        "            TL_stars.starGiftAttributeBackdrop neoB = selectedAttributes != null ? selectedAttributes.backdrop : topView.getUpgradeBackdropAttribute();\n"
        "            TL_stars.starGiftAttributePattern neoP = selectedAttributes != null ? selectedAttributes.pattern : topView.getUpgradePatternAttribute();\n"
        "            String neoRes = com.neogram.messenger.NeogramLocalPremium.equipFromPreviewAttributes(currentAccount, collectionTitle, neoM, neoB, neoP);\n"
        "            org.telegram.ui.Components.BulletinFactory.of(container, resourcesProvider).createSimpleBulletin(R.raw.done, \"Встановлено локально: \" + neoRes).show();\n"
        "        });\n"
        "        ScaleStateListAnimator.apply(neoEquipBtn);\n"
        "        headerView.addView(neoEquipBtn, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 32, Gravity.TOP | Gravity.RIGHT, 0, 14, 52, 0));",
        required=True,
        label="StarGiftPreviewSheet ✦ На профіль (Local Model/Backdrop/Pattern equip button)",
    )
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/ui/Stars/StarGiftSheet.java",
        "            .setDrawScrim(false)\n"
        "            .setOnTopOfScrim()\n"
        "            .setDimAlpha(0)\n"
        "            .translate(containerLocation[0] + backgroundPaddingLeft, -dp(2));\n"
        "        showSimpleMenu(btn, options);",
        "            .addIf(giftUnique != null, R.drawable.msg_gift_premium, \"✦ Поставити на профіль (Локально)\", () -> {\n"
        "                String neoTitle = com.neogram.messenger.NeogramLocalPremium.equipFromUniqueGift(currentAccount, giftUnique);\n"
        "                getBulletinFactory().createSimpleBulletin(R.raw.done, \"Встановлено локально: \" + neoTitle).show();\n"
        "            })\n"
        "            .addIf(giftUnique != null && giftUnique.gift_id != 0, R.drawable.msg_palette, \"✦ Змінити Модель / Фон / Візерунок\", () -> {\n"
        "                com.neogram.messenger.NeogramLocalPremium.openOfficialPreviewEditor(getContext(), resourcesProvider, currentAccount, giftUnique.gift_id, giftUnique.title != null ? giftUnique.title : \"Telegram NFT\", null);\n"
        "            })\n"
        "            .setDrawScrim(false)\n"
        "            .setOnTopOfScrim()\n"
        "            .setDimAlpha(0)\n"
        "            .translate(containerLocation[0] + backgroundPaddingLeft, -dp(2));\n"
        "        showSimpleMenu(btn, options);",
        required=True,
        label="StarGiftSheet ⋮ menu local equip & Model/Backdrop/Pattern editor",
    )

    # 41. MessagesController.java — 3-Mode View-Once Media (Off / Phantom / Always Save)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java",
        "    public void markMessageContentAsRead(MessageObject messageObject) {\n"
        "        if (messageObject.scheduled) {\n"
        "            return;\n"
        "        }",
        "    public void markMessageContentAsRead(MessageObject messageObject) {\n"
        "        if (messageObject.scheduled) {\n"
        "            return;\n"
        "        }\n"
        "        if (com.neogram.messenger.NeogramKeepAliveHelper.shouldSkipViewOnceServerRead(currentAccount, messageObject)) {\n"
        "            return;\n"
        "        }",
        required=True,
        label="MessagesController 3-Mode View-Once readMessageContents controller",
    )

    # 42. NotificationsController.java — Filter incoming notifications by source (ЛС / Групи / Канали / Боти)
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/NotificationsController.java",
        "            for (int a = 0; a < messageObjects.size(); a++) {\n"
        "                MessageObject messageObject = messageObjects.get(a);",
        "            for (int a = 0; a < messageObjects.size(); a++) {\n"
        "                MessageObject messageObject = messageObjects.get(a);\n"
        "                if (!com.neogram.messenger.NeogramKeepAliveHelper.shouldNotifyForMessage(currentAccount, messageObject)) {\n"
        "                    continue;\n"
        "                }",
        required=True,
        label="NotificationsController source filter (ЛС / Групи / Канали / Боти)",
    )

    # 43. MessagesStorage.java — Never wipe View-Once media in SQLite when Phantom (1) or Never-Expire (2) mode is active!
    patch_once(
        "TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java",
        "            if (date != 0) {\n"
        "                cursor = database.queryFinalized(String.format(Locale.US, \"SELECT mid, ttl FROM messages_v2 WHERE mid IN (%s) AND uid = %d AND ttl > 0\", midsStr, dialogId));",
        "            if (date != 0 && com.neogram.messenger.NeogramConfig.getViewOnceMode() == 0) {\n"
        "                cursor = database.queryFinalized(String.format(Locale.US, \"SELECT mid, ttl FROM messages_v2 WHERE mid IN (%s) AND uid = %d AND ttl > 0\", midsStr, dialogId));",
        required=True,
        label="MessagesStorage preserve View-Once media in Phantom & Always-Save modes",
    )

    print("=== All Neogram v11 (True Background Mode-3 Ghost + Phantom/Never-Expire View-Once Control) patches applied cleanly! ===")


if __name__ == "__main__":
    main()
